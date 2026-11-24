package energy.lux.service

import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class LiveSimulationSpeedTest {

    @Test
    fun defaultIsSixSimulatedHoursPerSecond() {
        assertEquals(6.hours, LiveSimulationSpeed().simulationTimePerSecond)
    }

    @Test
    fun theDefaultFollowsTheTimeStepOfTheModel() {
        // The usual quarter-hour step keeps the six hours per second it always had.
        assertEquals(6.hours, LiveSimulationSpeed.defaultFor(15.minutes).simulationTimePerSecond)
        // A model that steps at one minute plays a day in a minute, not in four seconds.
        assertEquals(24.minutes, LiveSimulationSpeed.defaultFor(1.minutes).simulationTimePerSecond)
    }

    @Test
    fun negativeSpeedIsRefused() {
        assertThrows(IllegalArgumentException::class.java) {
            LiveSimulationSpeed((-1).seconds)
        }
    }

    @Test
    fun intervalIsSimulatedStepAtThisSpeed() {
        // A quarter-hour step at 4 simulated hours per second takes 62.5 ms of real time.
        assertEquals(62.5.milliseconds, LiveSimulationSpeed(4.hours).realTimePerTick(0.25.hours))
        assertEquals(1.seconds, LiveSimulationSpeed(1.seconds).realTimePerTick(1.seconds))
    }

    @Test
    fun zeroSpeedMeansNoDelay() {
        assertEquals(Duration.ZERO, LiveSimulationSpeed(Duration.ZERO).realTimePerTick(1.hours))
    }
}
