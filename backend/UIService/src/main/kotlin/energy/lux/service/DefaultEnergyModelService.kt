package energy.lux.service

import energy.lux.dto.DefaultRapidRunResult
import energy.lux.engine.EnergyModel

class DefaultEnergyModelService(
    energyModel: EnergyModel,
) : EnergyModelService<DefaultRapidRunResult>(energyModel) {
    override fun getSimulationResult(): DefaultRapidRunResult = baseSimulationResult()
}
