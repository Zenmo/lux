package energy.lux.server

import energy.lux.engine.EnergyModel
import energy.lux.loader.ProjectSettings
import energy.lux.service.SessionRegistry
import energy.lux.service.testSession
import energy.lux.service.testSessionService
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
        val handler = createHandler(testSessionService(energyModel))

        val response = handler(Request(GET, "/simulation-result"))

        assertEquals(OK, response.status)
        assertTrue(response.bodyString().contains("totalEnergyConsumed_MWh"))
        assertTrue(response.bodyString().contains("totalEnergyProduced_MWh"))
    }

    @Test
    fun getDatasetsReturnsJson() {
        val settings = ProjectSettings.builder().residential(false).build()
        val sessions = SessionRegistry(
            datasets = mapOf(
                "businesspark" to SessionRegistry.DatasetSpec(settings, "Bedrijventerrein") { error("unused") },
            ),
            initialSessions = mapOf("businesspark" to testSession(EnergyModel())),
        )
        val handler = createHandler(sessions)

        val response = handler(Request(GET, "/datasets"))

        assertEquals(OK, response.status)
        assertTrue(response.bodyString().contains("businesspark"))
        assertTrue(response.bodyString().contains("Bedrijventerrein"))
    }

    @Test
    fun getGeoReturnsTopologyShell() {
        val handler = createHandler(testSessionService(EnergyModel()))

        val response = handler(Request(GET, "/geo?dataset=businesspark"))

        assertEquals(OK, response.status)
        assertTrue(response.bodyString().contains("gridNodes"))
        assertTrue(response.bodyString().contains("connections"))
        assertTrue(response.bodyString().contains("buildings"))
        assertTrue(response.bodyString().contains("regions"))
    }

    @Test
    fun getScopeWithoutIdIsBadRequest() {
        val handler = createHandler(testSessionService(EnergyModel()))

        val response = handler(Request(GET, "/scope?dataset=businesspark&type=gc"))

        assertEquals(org.http4k.core.Status.BAD_REQUEST, response.status)
    }
}
