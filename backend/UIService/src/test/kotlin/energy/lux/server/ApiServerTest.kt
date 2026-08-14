package energy.lux.server

import energy.lux.service.DefaultEnergyModelService
import energy.lux.engine.EnergyModel
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Status.Companion.OK
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ApiServerTest {

    @Test
    fun getSimulationResultReturnsJson() {
        val energyModel = EnergyModel()
        energyModel.v_totalEnergyConsumed_MWh = 10.0
        energyModel.v_totalEnergyProduced_MWh = 4.0
        val handler = createHandler(DefaultEnergyModelService(energyModel))

        val response = handler(Request(GET, "/simulation-result"))

        assertEquals(OK, response.status)
        assertTrue(response.bodyString().contains("totalEnergyConsumed_MWh"))
        assertTrue(response.bodyString().contains("totalEnergyProduced_MWh"))
    }
}
