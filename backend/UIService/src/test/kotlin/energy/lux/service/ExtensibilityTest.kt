package energy.lux.service

import energy.lux.dto.RapidRunResult
import energy.lux.engine.EnergyModel
import energy.lux.uiservices.ProjectSettings
import energy.lux.server.createHandler
import energy.lux.uiservices.inputs.InputCatalog
import energy.lux.uiservices.inputs.InputCatalogFactory
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Status.Companion.OK
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ExtensibilityTest {

    @Serializable
    data class MyRapidRunResult(
        override val totalEnergyConsumed_MWh: Double,
        override val totalEnergyProduced_MWh: Double,
        val peakConsumptionKw: Double,
    ) : RapidRunResult()

    class MyEnergySimulationService(
        energyModel: EnergyModel,
    ) : SimulationSession(
        energyModel,
        InputCatalogFactory.builder().project(ProjectSettings.builder().build()).build().createInputCatalog(energyModel),
        "businesspark",
        "test",
    ) {
        override fun getSimulationResult(): MyRapidRunResult {
            val base = super.getSimulationResult()
            return MyRapidRunResult(
                totalEnergyConsumed_MWh = base.totalEnergyConsumed_MWh,
                totalEnergyProduced_MWh = base.totalEnergyProduced_MWh,
                peakConsumptionKw = 42.0,
            )
        }
    }

    @Test
    fun extraFieldIsSerialized() {
        val session = MyEnergySimulationService(EnergyModel())
        val handler = createHandler(testSessionService(session.em, session = session))
        val response = handler(Request(GET, "/simulation-result?dataset=businesspark"))
        assertEquals(OK, response.status)
        val decoded = Json.decodeFromString(MyRapidRunResult.serializer(), response.bodyString())
        assertEquals(42.0, decoded.peakConsumptionKw)
    }
}
