package energy.lux.service

import energy.lux.engine.EnergyModel
import energy.lux.engine.dataclasses.J_TimeParameters
import energy.lux.engine.dataclasses.J_TimeVariables
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class LiveSimulationTest {

    private lateinit var energyModel: EnergyModel
    private lateinit var liveSimulation: LiveSimulation

    @BeforeEach
    fun setUp() {
        energyModel = EnergyModel()
        energyModel.p_timeParameters = J_TimeParameters(0.25, 2026, 0.0, 8760.0, 27, 3)
        energyModel.p_timeVariables = J_TimeVariables()
        liveSimulation = LiveSimulation(energyModel, "businesspark")
    }

    @AfterEach
    fun tearDown() {
        liveSimulation.close()
    }

    @Test
    fun initialStateIsPausedWithDefaultSpeed() {
        assertEquals(LiveSimulationState.PAUSED, liveSimulation.state)
        assertEquals(5.0, liveSimulation.secondsPerDay)
        val stateDto = liveSimulation.getState()
        assertEquals("PAUSED", stateDto.state)
        assertEquals(5.0, stateDto.secondsPerDay)
        assertEquals(0, stateDto.timeStepsElapsed)
        assertEquals(15.minutes, stateDto.timeStepDuration)
    }

    @Test
    fun startAndPauseTransitionState() {
        liveSimulation.start()
        assertEquals(LiveSimulationState.RUNNING, liveSimulation.state)
        assertEquals("RUNNING", liveSimulation.getState().state)

        liveSimulation.pause()
        assertEquals(LiveSimulationState.PAUSED, liveSimulation.state)
        assertEquals("PAUSED", liveSimulation.getState().state)
    }

    @Test
    fun setSpeedUpdatesTickDelayAndRejectsInvalidValues() {
        liveSimulation.setSpeed(2.5)
        assertEquals(2.5, liveSimulation.secondsPerDay)
        assertEquals(26L, liveSimulation.calculateTickDelayMs())

        assertThrows<IllegalArgumentException> { liveSimulation.setSpeed(0.0) }
        assertThrows<IllegalArgumentException> { liveSimulation.setSpeed(-1.0) }
        assertThrows<IllegalArgumentException> { liveSimulation.setSpeed(Double.POSITIVE_INFINITY) }
        assertThrows<IllegalArgumentException> { liveSimulation.setSpeed(Double.NaN) }
    }

    @Test
    fun currentInstantReflectsElapsedTimesteps() {
        val initialInstant = liveSimulation.currentInstant()
        energyModel.v_timeStepsElapsed = 4
        val afterHourInstant = liveSimulation.currentInstant()
        assertEquals(initialInstant.plus(3600.seconds), afterHourInstant)
    }

    @Test
    fun restartResetsElapsedTimesteps() {
        energyModel.v_timeStepsElapsed = 42
        liveSimulation.restart()
        assertEquals(0, energyModel.v_timeStepsElapsed)
        assertEquals(0, liveSimulation.getState().timeStepsElapsed)
    }

    @Test
    fun whilePausedSuspendsTickingAndRestoresRunningState() {
        liveSimulation.start()
        assertEquals(LiveSimulationState.RUNNING, liveSimulation.state)

        var executedWhilePaused = false
        val result = liveSimulation.whilePaused {
            assertEquals(LiveSimulationState.PAUSED, liveSimulation.state)
            executedWhilePaused = true
            "computed-result"
        }

        assertTrue(executedWhilePaused)
        assertEquals("computed-result", result)
        assertEquals(LiveSimulationState.RUNNING, liveSimulation.state)

        liveSimulation.pause()
        liveSimulation.whilePaused {
            assertEquals(LiveSimulationState.PAUSED, liveSimulation.state)
        }
        assertEquals(LiveSimulationState.PAUSED, liveSimulation.state)
    }

    @Test
    fun tickerLoopActivelyStepsModelWhenRunning() {
        val stepsExecuted = AtomicInteger(0)
        val testModel = object : EnergyModel() {
            override fun f_runTimestep() {
                stepsExecuted.incrementAndGet()
            }
        }
        testModel.p_timeParameters = J_TimeParameters(0.25, 2026, 0.0, 8760.0, 27, 3)
        testModel.p_timeVariables = J_TimeVariables()

        val activeSimulation = LiveSimulation(testModel, "businesspark")
        try {
            // Set speed to ~10ms tick interval (0.96s per day / 96 steps = 10ms)
            activeSimulation.setSpeed(0.96)
            activeSimulation.start()

            // Wait until ticks start accumulating
            val startedTicking = (1..50).any {
                Thread.sleep(20)
                stepsExecuted.get() >= 2
            }
            assertTrue(startedTicking, "expected ticker loop to advance step count")

            activeSimulation.pause()
            val stepsAtPause = stepsExecuted.get()
            Thread.sleep(40)
            assertEquals(stepsAtPause, stepsExecuted.get(), "expected stepping to stop when paused")
        } finally {
            activeSimulation.close()
        }
    }

    @Test
    fun whilePausedExcludesConcurrentModelStepping() {
        val tickEntered = CountDownLatch(1)
        val pauseCanProceed = CountDownLatch(1)
        val tickFinished = CountDownLatch(1)
        val insideWhilePaused = AtomicBoolean(false)
        val tickOccurredDuringWhilePaused = AtomicBoolean(false)

        val testModel = object : EnergyModel() {
            override fun f_runTimestep() {
                if (insideWhilePaused.get()) {
                    tickOccurredDuringWhilePaused.set(true)
                }
                tickEntered.countDown()
                pauseCanProceed.await(1, TimeUnit.SECONDS)
                tickFinished.countDown()
            }
        }
        testModel.p_timeParameters = J_TimeParameters(0.25, 2026, 0.0, 8760.0, 27, 3)
        testModel.p_timeVariables = J_TimeVariables()

        val concurrentSim = LiveSimulation(testModel, "businesspark")
        try {
            concurrentSim.setSpeed(0.1) // fast ticks
            concurrentSim.start()

            // Wait for ticker to enter f_runTimestep
            assertTrue(tickEntered.await(2, TimeUnit.SECONDS))

            // Launch whilePaused on separate thread; it should block waiting for active tick to finish
            val whilePausedFinished = CountDownLatch(1)
            Thread {
                concurrentSim.whilePaused {
                    insideWhilePaused.set(true)
                    Thread.sleep(50)
                    insideWhilePaused.set(false)
                }
                whilePausedFinished.countDown()
            }.start()

            // Allow the in-flight tick to finish
            pauseCanProceed.countDown()
            assertTrue(tickFinished.await(1, TimeUnit.SECONDS))

            // whilePaused now executes
            assertTrue(whilePausedFinished.await(2, TimeUnit.SECONDS))
            assertFalse(tickOccurredDuringWhilePaused.get(), "no tick should occur during whilePaused")
        } finally {
            concurrentSim.close()
        }
    }

    @Test
    fun unhandledExceptionInStepTransitionsToPaused() {
        val testModel = object : EnergyModel() {
            override fun f_runTimestep() {
                throw RuntimeException("intentional step failure")
            }
        }
        testModel.p_timeParameters = J_TimeParameters(0.25, 2026, 0.0, 8760.0, 27, 3)
        testModel.p_timeVariables = J_TimeVariables()

        val failingSim = LiveSimulation(testModel, "businesspark")
        try {
            failingSim.setSpeed(0.1)
            failingSim.start()

            val transitionedToPaused = (1..50).any {
                Thread.sleep(20)
                failingSim.state == LiveSimulationState.PAUSED
            }
            assertTrue(transitionedToPaused, "simulation should transition to PAUSED on step error")
        } finally {
            failingSim.close()
        }
    }

    @Test
    fun closeStopsSimulation() {
        liveSimulation.start()
        liveSimulation.close()
        assertEquals(LiveSimulationState.PAUSED, liveSimulation.state)
        assertThrows<IllegalStateException> {
            liveSimulation.start()
        }
    }
}
