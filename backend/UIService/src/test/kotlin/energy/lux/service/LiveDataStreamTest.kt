package energy.lux.service

import energy.lux.dto.Direction
import energy.lux.dto.EnergyCarrier
import energy.lux.dto.LiveDataEvent
import energy.lux.dto.LiveDataRequest
import energy.lux.dto.SplitOrSum
import energy.lux.dto.LiveDataScope
import java.util.Collections
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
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
            directions = setOf(Direction.DELIVERY),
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

    @Test
    fun aSeriesPerConnectionNeedsAGroup() {
        val session = FakeLiveSession().also(sessions::add)

        val refusal = assertThrows(IllegalArgumentException::class.java) {
            session.liveData(
                LiveDataRequest(LiveDataScope.Model(), gridConnectionSeries = LiveDataRequest.GridConnectionSeries())
            )
        }
        assertEquals(IllegalArgumentException::class.java, refusal.javaClass)
    }

    private fun awaitUntil(condition: () -> Boolean) {
        val deadline = TimeSource.Monotonic.markNow() + 5.seconds
        while (!condition()) {
            check(!deadline.hasPassedNow()) { "condition not met within 5 s" }
            Thread.sleep(5)
        }
    }
}
