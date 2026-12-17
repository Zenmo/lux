package energy.lux.service

import energy.lux.engine.EnergyModel
import kotlin.time.Duration
import kotlin.time.Instant
import kotlin.time.toKotlinDuration
import kotlin.time.toKotlinInstant

/**
 * The part of a model that [LiveSimulation] drives.
 *
 * This is an interface so the live loop can be tested without loading a dataset.
 * Callers hold the session lock while calling any of these.
 */
interface LiveModel {
    /** Simulate one time step. */
    fun runTimeStep()

    /** Simulated time that passes in one [runTimeStep]. */
    val timeStep: Duration

    /** Simulated time of the next [runTimeStep]. */
    val currentTime: Instant
}

/**
 * [LiveModel] over the current [EnergyModel].
 *
 * Read the model through [getEnergyModel] on every call: applying a scenario replaces it.
 */
internal class EnergyModelLiveModel(private val getEnergyModel: () -> EnergyModel) : LiveModel {
    override fun runTimeStep() {
        getEnergyModel().f_runTimestep()
    }

    override val timeStep: Duration
        get() = getEnergyModel().p_timeParameters.timeStep.toKotlinDuration()

    override val currentTime: Instant
        get() {
            val energyModel = getEnergyModel()
            // p_timeVariables describes the last tick, so use the step counter, which already points at the next one
            return energyModel.p_timeParameters.instantOfTimeStep(energyModel.v_timeStepsElapsed).toKotlinInstant()
        }
}
