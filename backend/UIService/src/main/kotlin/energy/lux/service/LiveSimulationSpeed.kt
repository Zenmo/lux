package energy.lux.service

import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

/**
 * How fast the live simulation runs: simulated time per real second.
 *
 * Zero runs as fast as possible.
 */
data class LiveSimulationSpeed(
    val simulationTimePerSecond: Duration = 6.hours,
) {
    init {
        require(!simulationTimePerSecond.isNegative()) {
            "live simulation speed must not be negative, got $simulationTimePerSecond"
        }
    }

    /**
     * Real time to wait between two ticks that each simulate [timeStep]. Zero speed means no wait.
     */
    fun realTimePerTick(timeStep: Duration): Duration =
        if (simulationTimePerSecond == Duration.ZERO) {
            Duration.ZERO
        } else {
            timeStep * (1.seconds / simulationTimePerSecond)
        }
}
