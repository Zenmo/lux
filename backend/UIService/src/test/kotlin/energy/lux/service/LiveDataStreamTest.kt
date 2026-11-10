package energy.lux.service

import com.anylogic.engine.analysis.DataSet
import energy.lux.dto.Direction
import energy.lux.dto.EnergyCarrier
import energy.lux.dto.LiveDataEvent
import energy.lux.dto.LiveDataRequest
import energy.lux.dto.SplitOrSum
import energy.lux.dto.LiveDataScope
import energy.lux.dto.TimeSeriesMeta
import energy.lux.engine.dataclasses.J_LiveData
import energy.lux.engine.gridconnections.GCUtility
import energy.lux.engine.gridconnections.GridConnection
import energy.lux.engine.optionlists.OL_EnergyCarriers
import energy.lux.uiservices.inputs.GridConnectionFilters
import java.util.Collections
import java.util.EnumSet
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LiveDataStreamTest {
    private val janFirst = Instant.parse("2022-12-31T23:00:00Z")
    private val request = LiveDataRequest(
        scope = LiveDataScope.Model(),
        carrierSeries = LiveDataRequest.CarrierSeries(
            directions = setOf(Direction.NET_LOAD),
            energyCarriers = setOf(EnergyCarrier.ELECTRICITY),
            splitOrSum = SplitOrSum.SPLIT,
        ),
        lookBackDuration = 2.days,
    )
    private val background = CoroutineScope(Dispatchers.Default)
    private val sessions = ArrayList<FakeLiveSession>()

    @AfterEach
    fun pause() {
        sessions.forEach { it.liveSimulation.pause() }
    }

    @Test
    fun historyThenNewTicks() {
        val energyModel = preparedLiveModel()
        val appending = AppendingLiveModel(energyModel)
        repeat(2) { appending.runTimeStep() }
        val session = FakeLiveSession(appending, energyModel).also(sessions::add)
        // Slow ticks: at full speed the loop would lap the 672-point ring buffer before the test reads.
        session.liveSimulation.start()

        val events = runBlocking { session.liveData(request).take(3).toList() }

        // Batching may vary when ticks are fast, but every point arrives exactly once, in order.
        assertEquals(3, events.size)
        val values = events.flatMap { it.timeSeries[0].values_kW }
        assertTrue(values.size >= 4, "two history points plus at least two ticks: $values")
        assertEquals(values.indices.map { 5.0 + it * 0.5 }, values)
        assertEquals(janFirst, events[0].timeStamp)
        assertTrue(events.last().timeStamp > events[0].timeStamp)
    }

    @Test
    fun modelSwapResumesFromOldestRetainedPoint() {
        val energyModel = preparedLiveModel()
        val session = FakeLiveSession(AppendingLiveModel(energyModel), energyModel).also(sessions::add)
        // The loop never runs: every tick below is a synchronous tickOnce, so the interleaving is exact.
        // Manual runTimeStep calls would not wake the collector; tickOnce bumps ticks like the loop does.
        val live = session.liveSimulation
        val events = Collections.synchronizedList(ArrayList<LiveDataEvent>())
        val collecting = background.launch { session.liveData(request).collect { events.add(it) } }
        live.tickOnce()
        live.tickOnce()
        awaitUntil { events.values().size == 2 }

        // A scenario replaces the model, like updateValues does. The replacement already holds points.
        // tickOnce still ticks the old model, but its bump wakes the collector, which reads the new one.
        val replacement = preparedLiveModel()
        val replacementAppending = AppendingLiveModel(replacement)
        repeat(4) { replacementAppending.runTimeStep() }
        replacement.p_timeVariables.updateTimeVariables(4, replacement.p_timeParameters)
        session.em = replacement
        live.tickOnce()
        awaitUntil { session.liveSimulation.tickSubscriptions.value > 0 }
        awaitUntil { events.values().size == 6 }

        // The new model's points arrive in full, from the oldest one — nothing skipped, nothing replayed.
        assertEquals(listOf(5.0, 5.5, 5.0, 5.5, 6.0, 6.5), events.values())
        assertEquals(janFirst, events.last().timeStamp)
        runBlocking { collecting.cancelAndJoin() }
    }

    private fun List<LiveDataEvent>.values() = flatMap { it.timeSeries[0].values_kW }

    @Test
    fun cancellingLeavesNoSubscriberBehind() {
        val energyModel = preparedLiveModel()
        val session = FakeLiveSession(AppendingLiveModel(energyModel), energyModel).also(sessions::add)

        val collecting = background.launch { session.liveData(request).collect {} }
        awaitUntil { session.liveSimulation.tickSubscriptions.value > 0 }
        runBlocking { collecting.cancelAndJoin() }
        awaitUntil { session.liveSimulation.tickSubscriptions.value == 0 }
    }

    @Test
    fun anUnknownConnectionIsNotFound() {
        val session = FakeLiveSession().also(sessions::add)

        assertThrows(LiveScopeNotFoundException::class.java) {
            session.liveData(request.copy(scope = LiveDataScope.GridConnectionScope("nope")))
        }
    }

    /** A group as the results name it: a connection that runs, and one that is switched off. */
    private val groupRequest = LiveDataRequest(
        scope = LiveDataScope.GridConnectionsScope(listOf("A", "S")),
        carrierSeries = LiveDataRequest.CarrierSeries(
            directions = setOf(Direction.CONSUMPTION),
            energyCarriers = setOf(EnergyCarrier.ELECTRICITY),
        ),
    )

    /** The same group, each connection on its own. */
    private val perConnectionRequest =
        groupRequest.copy(carrierSeries = groupRequest.carrierSeries!!.copy(perGridConnection = true))

    @Test
    fun aGroupCountsItsSwitchedOffConnectionsButDoesNotListThem() {
        val energyModel = preparedLiveModel()
        val session = FakeLiveSession(energyModel = energyModel).also(sessions::add)
        // Like an energy hub: a company that runs, and the hub's own battery, which ran for a moment and was then
        // switched off. Added after the session is made, because making it stores the model as it is then.
        energyModel.c_gridConnections.add(connection("A", 10.0, 12.0, 8.0, 9.0))
        energyModel.c_pausedGridConnections.add(connection("S", 3.0).apply { v_isActive = false })

        val total = firstEvent(session, groupRequest)
        val perConnection = firstEvent(session, perConnectionRequest)

        // What the battery did while it ran still counts for the group.
        assertEquals(listOf(13.0, 12.0, 8.0, 9.0), total.timeSeries.single().values_kW)
        // One by one, only the connection that runs is listed, as on the weeks of the year results.
        assertEquals(
            listOf("A"),
            perConnection.timeSeries.map { (it.meta as TimeSeriesMeta.GridConnectionMeta).gridConnectionId },
        )
    }

    @Test
    fun theHubsOwnConnectionStreamsUnderItsOwnName() {
        val energyModel = preparedLiveModel()
        val session = FakeLiveSession(energyModel = energyModel).also(sessions::add)
        // The hub's battery once its slider stands above zero: switched on, and running like the company.
        val battery = GridConnectionFilters.EHUB_BATTERY_SLIDER_GC_ID
        energyModel.c_gridConnections.add(connection("A", 10.0))
        energyModel.c_gridConnections.add(connection(battery, 3.0))

        val perConnection = firstEvent(
            session,
            perConnectionRequest.copy(scope = LiveDataScope.GridConnectionsScope(listOf("A", battery))),
        )

        val metas = perConnection.timeSeries.map { it.meta as TimeSeriesMeta.GridConnectionMeta }
        assertEquals(listOf("A", battery), metas.map { it.gridConnectionId })
        assertEquals(listOf("A", "Batterij (energiehub)"), metas.map { it.name })
        assertEquals(listOf("A", "Battery (energy hub)"), metas.map { it.nameEnglish })
    }

    @Test
    fun aSwitchedOffConnectionDoesNotStickOutBeforeTheOthers() {
        val energyModel = preparedLiveModel()
        val session = FakeLiveSession(energyModel = energyModel).also(sessions::add)
        // The running company has already let go of its oldest point; the switched-off battery stopped moving on
        // and still holds it.
        energyModel.c_gridConnections.add(connection("A", 10.0, 12.0, 8.0, 9.0, fromRunHour = 0.25))
        energyModel.c_pausedGridConnections.add(connection("S", 5.0, 3.0).apply { v_isActive = false })

        val total = firstEvent(session, groupRequest)

        // The week starts where the running company's starts, not with a point that holds the battery alone.
        assertEquals(janFirst + 15.minutes, total.timeStamp)
        assertEquals(listOf(13.0, 12.0, 8.0, 9.0), total.timeSeries.single().values_kW)
    }

    @Test
    fun aGroupKeepsStreamingWhenOneOfItsConnectionsIsSwitchedOff() {
        val energyModel = preparedLiveModel()
        val session = FakeLiveSession(energyModel = energyModel).also(sessions::add)
        val running = connection("A", 10.0, 12.0)
        val battery = connection("S", 0.0)
        energyModel.c_gridConnections.addAll(listOf(running, battery))
        val events = Collections.synchronizedList(ArrayList<LiveDataEvent>())
        val collecting = background.launch { session.liveData(groupRequest).collect { events.add(it) } }
        awaitUntil { events.size == 1 }

        // The slider goes back to zero: the connection is switched off. The stream looks the group up again on
        // the next tick.
        energyModel.c_gridConnections.remove(battery)
        energyModel.c_pausedGridConnections.add(battery)
        battery.v_isActive = false
        addPoint(running, 0.5, 14.0)
        session.liveSimulation.tickOnce()

        awaitUntil { events.size == 2 }
        assertEquals(listOf(14.0), events[1].timeSeries.single().values_kW)
        runBlocking { collecting.cancelAndJoin() }
    }

    @Test
    fun aGroupWithAnUnknownConnectionIsNotFound() {
        val energyModel = preparedLiveModel()
        val session = FakeLiveSession(energyModel = energyModel).also(sessions::add)
        energyModel.c_gridConnections.add(connection("A", 10.0))

        assertThrows(LiveScopeNotFoundException::class.java) {
            session.liveData(groupRequest.copy(scope = LiveDataScope.GridConnectionsScope(listOf("A", "nope"))))
        }
    }

    private fun firstEvent(session: SimulationSession, request: LiveDataRequest): LiveDataEvent =
        runBlocking { withTimeout(5.seconds) { session.liveData(request).first() } }

    /**
     * A connection with live data the way the engine starts every connection's: electricity on both sides. One
     * point per quarter hour from [fromRunHour] on, with [demand_kW] used and nothing produced.
     */
    private fun connection(id: String, vararg demand_kW: Double, fromRunHour: Double = 0.0): GCUtility =
        GCUtility().apply {
            p_gridConnectionID = id
            v_liveData = J_LiveData().also {
                it.activeEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY)
                it.activeConsumptionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY)
                it.activeProductionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY)
                it.assetsMetaData = v_liveAssetsMetaData
                it.connectionMetaData = v_liveConnectionMetaData
                it.dsm_liveDemand_kW.put(OL_EnergyCarriers.ELECTRICITY, DataSet(672))
                it.dsm_liveSupply_kW.put(OL_EnergyCarriers.ELECTRICITY, DataSet(672))
            }
            demand_kW.forEachIndexed { i, kW -> addPoint(this, fromRunHour + i * 0.25, kW) }
        }

    private fun addPoint(gridConnection: GridConnection, runHour: Double, demand_kW: Double) {
        val liveData = gridConnection.v_liveData
        liveData.dsm_liveDemand_kW.get(OL_EnergyCarriers.ELECTRICITY).add(runHour, demand_kW)
        liveData.dsm_liveSupply_kW.get(OL_EnergyCarriers.ELECTRICITY).add(runHour, 0.0)
        liveData.data_totalDemand_kW.add(runHour, demand_kW)
        liveData.data_liveElectricityBalance_kW.add(runHour, demand_kW)
    }

    private fun awaitUntil(condition: () -> Boolean) {
        val deadline = TimeSource.Monotonic.markNow() + 5.seconds
        while (!condition()) {
            check(!deadline.hasPassedNow()) { "condition not met within 5 s" }
            Thread.sleep(5)
        }
    }
}
