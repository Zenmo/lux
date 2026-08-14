package energy.lux.service

import energy.lux.engine.EnergyModel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class EnergyModelServiceTest {

    @Test
    fun readsTotalsFromModel() {
        val energyModel = EnergyModel()
        energyModel.v_totalEnergyConsumed_MWh = 10.0
        energyModel.v_totalEnergyProduced_MWh = 4.0

        val result = DefaultEnergyModelService(energyModel).getSimulationResult()

        assertEquals(10.0, result.totalEnergyConsumed_MWh)
        assertEquals(4.0, result.totalEnergyProduced_MWh)
    }
}
