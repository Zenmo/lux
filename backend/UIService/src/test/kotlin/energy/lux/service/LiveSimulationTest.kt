package energy.lux.service

import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.thread
import kotlin.concurrent.withLock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LiveSimulationTest {
    private val model = FakeLiveModel()
    private val lock = ReentrantLock()
    private val liveSimulation = LiveSimulation(model, lock)

    @AfterEach
    fun pause() {
        liveSimulation.pause()
    }

    @Test
    fun aNewLiveSimulationIsPaused() {
        Thread.sleep(100)

        assertFalse(liveSimulation.state().running)
        assertEquals(0, model.stepsTaken.get())
    }

    @Test
    fun noTickRunsAfterPauseReturns() {
        liveSimulation.speed = LiveSimulationSpeed(Duration.ZERO)
        liveSimulation.start()
        awaitUntil { model.stepsTaken.get() > 5 }

        liveSimulation.pause()
        val stepsAtPause = model.stepsTaken.get()
        Thread.sleep(100)

        assertEquals(stepsAtPause, model.stepsTaken.get())
        assertFalse(liveSimulation.state().running)
    }

    @Test
    fun startingTwiceRunsOneLoop() {
        // 1 hour steps at 10 simulated hours per real second: one tick per 100 ms
        liveSimulation.speed = LiveSimulationSpeed(10.hours)
        liveSimulation.start()
        liveSimulation.start()
        Thread.sleep(450)
        liveSimulation.pause()

        assertTrue(model.stepsTaken.get() in 1..6, "two loops would give about 10 ticks, got ${model.stepsTaken.get()}")
    }

    @Test
    fun theLoopKeepsThePace() {
        // 1 hour steps at 100 simulated hours per real second: one tick per 10 ms
        liveSimulation.speed = LiveSimulationSpeed(100.hours)
        liveSimulation.start()
        Thread.sleep(500)
        liveSimulation.pause()

        assertTrue(model.stepsTaken.get() in 30..51, "ticks: ${model.stepsTaken.get()}")
    }

    @Test
    fun exclusiveAccessNeverOverlapsATick() {
        liveSimulation.speed = LiveSimulationSpeed(Duration.ZERO)
        liveSimulation.start()

        val workers = (1..4).map {
            thread {
                repeat(200) {
                    lock.withLock {
                        model.insideExclusiveBlock.set(true)
                        Thread.sleep(0, 100_000)
                        model.insideExclusiveBlock.set(false)
                    }
                }
            }
        }
        workers.forEach { it.join() }
        liveSimulation.pause()

        assertFalse(model.overlapDetected)
        assertTrue(model.stepsTaken.get() > 0, "the loop got its turns too")
    }

    @Test
    fun aClosedLiveSimulationStaysPaused() {
        liveSimulation.speed = LiveSimulationSpeed(Duration.ZERO)
        liveSimulation.start()
        awaitUntil { model.stepsTaken.get() > 5 }

        liveSimulation.close()
        val stepsAtClose = model.stepsTaken.get()
        liveSimulation.start()
        Thread.sleep(100)

        assertFalse(liveSimulation.state().running)
        assertEquals(stepsAtClose, model.stepsTaken.get(), "the closed live simulation ticked again")
    }

    @Test
    fun aFailingTickPausesTheLiveSimulation() {
        model.failNextStep = true
        liveSimulation.start()

        awaitUntil { !liveSimulation.state().running }

        assertEquals(0, model.stepsTaken.get())
    }

    @Test
    fun ticksCountTicks() {
        liveSimulation.speed = LiveSimulationSpeed(Duration.ZERO)
        liveSimulation.start()
        awaitUntil { model.stepsTaken.get() >= 3 }
        liveSimulation.pause()

        assertEquals(model.stepsTaken.get().toLong(), liveSimulation.ticks.value)
    }

    @Test
    fun aNegativeSpeedIsRefused() {
        assertThrows(IllegalArgumentException::class.java) {
            liveSimulation.speed = LiveSimulationSpeed((-1).seconds)
        }
    }

    @Test
    fun stateDescribesTheModelAndTheSpeed() {
        val state = liveSimulation.state()

        assertFalse(state.running)
        assertEquals(model.currentTime, state.timeStamp)
        assertEquals(model.timeStep, state.timeStep)
        // Nobody set a speed yet, so it is the default for the model's time step.
        val defaultSpeed = LiveSimulationSpeed.defaultFor(model.timeStep)
        assertEquals(defaultSpeed.simulationTimePerSecond, state.simulationTimePerSecond)
    }

    private fun awaitUntil(condition: () -> Boolean) {
        val deadline = TimeSource.Monotonic.markNow() + 5.seconds
        while (!condition()) {
            check(!deadline.hasPassedNow()) { "condition not met within 5 s" }
            Thread.sleep(5)
        }
    }
}
