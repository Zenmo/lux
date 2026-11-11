package energy.lux.service

import energy.lux.dto.Direction
import energy.lux.dto.EnergyCarrier
import energy.lux.dto.LiveDataEvent
import energy.lux.dto.LiveDataRequest
import energy.lux.dto.SplitOrSum
import energy.lux.dto.LiveDataScope
import energy.lux.dto.TimeSeriesMeta
import energy.lux.engine.EnergyModel
import energy.lux.engine.actors.EnergyCoop
import energy.lux.engine.dataclasses.J_LiveData
import energy.lux.engine.dataclasses.J_TimeVariables
import energy.lux.engine.datastructures.J_FlowsMap
import energy.lux.engine.datastructures.J_ValueMap
import energy.lux.engine.gridconnections.GCUtility
import energy.lux.engine.gridconnections.GridConnection
import energy.lux.engine.optionlists.OL_AssetFlowCategories
import energy.lux.engine.optionlists.OL_EnergyCarriers
import java.util.Collections
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Duration.Companion.days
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

    /** Electricity used by a group the session holds, as one total or connection by connection. */
    private fun coopRequest(coopId: String, perConnection: Boolean = false) = LiveDataRequest(
        scope = LiveDataScope.CoopScope(coopId),
        carrierSeries = LiveDataRequest.CarrierSeries(
            directions = setOf(Direction.CONSUMPTION),
            energyCarriers = setOf(EnergyCarrier.ELECTRICITY),
            perGridConnection = perConnection,
        ),
    )

    @Test
    fun aGroupMadeAMomentAgoStreamsItsConnectionsPastWeekAtOnce() {
        val model = preparedLiveModel()
        val session = FakeLiveSession(energyModel = model).also(sessions::add)
        // Made after the session, because making it stores the model as it is then.
        val bakery = connection(model, "bakery")
        val garage = connection(model, "garage")
        listOf(10.0, 12.0, 8.0, 9.0).zip(listOf(3.0, 0.0, 0.0, 0.0)).forEachIndexed { step, (bakery_kW, garage_kW) ->
            moveClockTo(model, step)
            log(model, bakery.v_liveData, bakery_kW)
            log(model, garage.v_liveData, garage_kW)
        }

        val coop = group(model, bakery, garage)
        val total = firstEvent(session, coopRequest(coop.p_uid))

        // The whole past week at once, read from the group's own live data.
        assertEquals(janFirst, total.timeStamp)
        assertEquals(listOf(13.0, 12.0, 8.0, 9.0), total.timeSeries.single().values_kW)
    }

    @Test
    fun connectionByConnectionAGroupListsOnlyItsSwitchedOnConnections() {
        val model = preparedLiveModel()
        val session = FakeLiveSession(energyModel = model).also(sessions::add)
        val bakery = connection(model, "bakery")
        // Like an energy hub's own battery while its slider stands at zero: in the group, but switched off.
        val battery = connection(model, "battery")
        switchOff(model, battery)
        moveClockTo(model, 0)
        log(model, bakery.v_liveData, 10.0)

        val coop = group(model, bakery, battery)
        val perConnection = firstEvent(session, coopRequest(coop.p_uid, perConnection = true))

        assertEquals(
            listOf("bakery"),
            perConnection.timeSeries.map { (it.meta as TimeSeriesMeta.GridConnectionMeta).gridConnectionId },
        )
    }

    @Test
    fun aGroupKeepsStreamingWhenOneOfItsConnectionsIsSwitchedOff() {
        val model = preparedLiveModel()
        val session = FakeLiveSession(energyModel = model).also(sessions::add)
        val bakery = connection(model, "bakery")
        val battery = connection(model, "battery")
        moveClockTo(model, 0)
        log(model, bakery.v_liveData, 10.0)
        log(model, battery.v_liveData, 2.0)
        val coop = group(model, bakery, battery)
        val events = Collections.synchronizedList(ArrayList<LiveDataEvent>())
        val collecting = background.launch { session.liveData(coopRequest(coop.p_uid)).collect { events.add(it) } }
        awaitUntil { events.size == 1 }

        // The battery's slider goes back to zero, and the group writes down its next moment without it.
        switchOff(model, battery)
        moveClockTo(model, 1)
        log(model, coop.v_liveData, 11.0)
        session.liveSimulation.tickOnce()

        awaitUntil { events.size == 2 }
        assertEquals(listOf(12.0), events[0].timeSeries.single().values_kW)
        assertEquals(listOf(11.0), events[1].timeSeries.single().values_kW)
        runBlocking { collecting.cancelAndJoin() }
    }

    @Test
    fun anUnknownGroupIsNotFound() {
        val session = FakeLiveSession(energyModel = preparedLiveModel()).also(sessions::add)

        assertThrows(LiveScopeNotFoundException::class.java) {
            session.liveData(coopRequest("nope"))
        }
    }

    /** Electricity used by connections the session holds no group for, such as the two of a contract. */
    private fun connectionsRequest(vararg gridConnectionIds: String) = LiveDataRequest(
        scope = LiveDataScope.GridConnectionsScope(gridConnectionIds.toList()),
        carrierSeries = LiveDataRequest.CarrierSeries(
            directions = setOf(Direction.CONSUMPTION),
            energyCarriers = setOf(EnergyCarrier.ELECTRICITY),
        ),
    )

    @Test
    fun connectionsWithoutAGroupStreamTheirPastWeekAddedUpAndLeaveTheModelAsItWas() {
        val model = preparedLiveModel()
        val session = FakeLiveSession(energyModel = model).also(sessions::add)
        val bakery = connection(model, "bakery")
        val garage = connection(model, "garage")
        listOf(10.0, 12.0, 8.0, 9.0).zip(listOf(3.0, 0.0, 0.0, 0.0)).forEachIndexed { step, (bakery_kW, garage_kW) ->
            moveClockTo(model, step)
            log(model, bakery.v_liveData, bakery_kW)
            log(model, garage.v_liveData, garage_kW)
        }
        val coops = model.pop_energyCoops.toList()
        val actors = model.c_actors.size

        val total = firstEvent(session, connectionsRequest("bakery", "garage"))

        assertEquals(janFirst, total.timeStamp)
        assertEquals(listOf(13.0, 12.0, 8.0, 9.0), total.timeSeries.single().values_kW)
        // Read through a coop made like any other and taken off the model again, so the model is as it was.
        assertEquals(coops, model.pop_energyCoops)
        assertEquals(actors, model.c_actors.size)
        assertEquals(emptyList<EnergyCoop>(), bakery.c_parentCoops + garage.c_parentCoops)
    }

    @Test
    fun connectionsWithoutAGroupKeepStreamingTheirNewMomentsAddedUp() {
        val model = preparedLiveModel()
        val session = FakeLiveSession(energyModel = model).also(sessions::add)
        val bakery = connection(model, "bakery")
        val garage = connection(model, "garage")
        moveClockTo(model, 0)
        log(model, bakery.v_liveData, 10.0)
        log(model, garage.v_liveData, 3.0)
        val coops = model.pop_energyCoops.toList()
        val events = Collections.synchronizedList(ArrayList<LiveDataEvent>())
        val collecting = background.launch {
            session.liveData(connectionsRequest("bakery", "garage")).collect { events.add(it) }
        }
        awaitUntil { events.size == 1 }

        // The connections write down their next moment; the model holds no coop that adds them up.
        moveClockTo(model, 1)
        log(model, bakery.v_liveData, 12.0)
        log(model, garage.v_liveData, 2.0)
        session.liveSimulation.tickOnce()

        awaitUntil { events.size == 2 }
        assertEquals(listOf(13.0), events[0].timeSeries.single().values_kW)
        assertEquals(listOf(14.0), events[1].timeSeries.single().values_kW)
        assertEquals(coops, model.pop_energyCoops)
        runBlocking { collecting.cancelAndJoin() }
    }

    private fun firstEvent(session: SimulationSession, request: LiveDataRequest): LiveDataEvent =
        runBlocking { withTimeout(5.seconds) { session.liveData(request).first() } }

    /** A connection made the way the engine makes one, at the model's current moment, with its week filled up to now. */
    private fun connection(model: EnergyModel, id: String): GCUtility =
        GCUtility().apply {
            energyModel = model
            p_gridConnectionID = id
            onCreate()
            v_liveData.createNewLiveDataSets(model.p_timeParameters, model.p_timeVariables)
        }

    /** A group of [members] made the way the session makes one for an energy hub or a map filter. */
    private fun group(model: EnergyModel, vararg members: GridConnection): EnergyCoop =
        model.f_addEnergyCoop(arrayListOf(*members), model.p_timeParameters, "group")

    /** The clock as a step leaves it: the time variables describe that step, the step counter points at the next. */
    private fun moveClockTo(model: EnergyModel, step: Int) {
        model.p_timeVariables = J_TimeVariables(step, model.p_timeParameters)
        model.v_timeStepsElapsed = step + 1
    }

    /** What [liveData] writes down at the model's current moment: [demand_kW] of electricity used. */
    private fun log(model: EnergyModel, liveData: J_LiveData, demand_kW: Double) {
        val demand = J_FlowsMap().addFlow(OL_EnergyCarriers.ELECTRICITY, demand_kW)
        liveData.addTimeStep(
            model.p_timeVariables.anyLogicTime_h,
            demand,
            demand,
            J_FlowsMap(),
            J_ValueMap(OL_AssetFlowCategories::class.java),
            0.0,
            demand_kW,
            0.0,
            0.0,
            0.0,
        )
    }

    private fun switchOff(model: EnergyModel, gridConnection: GridConnection) {
        gridConnection.v_isActive = false
        model.c_gridConnections.remove(gridConnection)
        model.c_pausedGridConnections.add(gridConnection)
    }

    private fun awaitUntil(condition: () -> Boolean) {
        val deadline = TimeSource.Monotonic.markNow() + 5.seconds
        while (!condition()) {
            check(!deadline.hasPassedNow()) { "condition not met within 5 s" }
            Thread.sleep(5)
        }
    }
}
