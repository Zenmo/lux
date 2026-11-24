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

    companion object {
        /** How many time steps a second a live simulation runs until someone sets its speed. */
        private const val DEFAULT_TICKS_PER_SECOND = 24

        /**
         * The speed a live simulation of a model that steps at [timeStep] starts at.
         *
         * Counted in ticks, so that every model plays at the same pace on screen. For the usual step of a
         * quarter of an hour this is the six hours per second the default always was. A model that steps at
         * one minute would run through a day in four seconds at that speed; this gives it a minute.
         */
        fun defaultFor(timeStep: Duration): LiveSimulationSpeed =
            LiveSimulationSpeed(timeStep * DEFAULT_TICKS_PER_SECOND)
    }
}
