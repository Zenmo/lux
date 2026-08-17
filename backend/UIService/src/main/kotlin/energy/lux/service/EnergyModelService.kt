package energy.lux.service

import energy.lux.dto.DefaultRapidRunResult
import energy.lux.dto.RapidRunResult
import energy.lux.engine.EnergyModel

abstract class EnergyModelService<T : RapidRunResult>(
    val energyModel: EnergyModel,
) {
    abstract fun getSimulationResult(): T

    protected fun baseSimulationResult(): DefaultRapidRunResult {
        return DefaultRapidRunResult(
            totalEnergyConsumed_MWh = energyModel.v_totalEnergyConsumed_MWh,
            totalEnergyProduced_MWh = energyModel.v_totalEnergyProduced_MWh,
        )
    }
}
