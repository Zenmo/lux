package energy.lux.server

import energy.lux.engine.EnergyModel
import energy.lux.service.testSessionService
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.server.Netty
import org.http4k.server.asServer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FallThroughTest {

    @Test
    fun unmatchedRouteGoesToCatalogOverTheNetwork() {
        val catalog = { _: Request -> Response(OK).body("from-catalog") }
            .asServer(Netty(0))
            .start()
        try {
            val energyModel = EnergyModel()
            energyModel.v_totalEnergyConsumed_MWh = 10.0
            val handler = createHandler(
                testSessionService(energyModel),
                catalogFallback("http://127.0.0.1:${catalog.port()}"),
            )

            // /values is the CatalogServer's endpoint, so it falls through to the proxy.
            val proxied = handler(Request(GET, "/values?dataset=businesspark"))
            assertEquals(OK, proxied.status)
            assertEquals("from-catalog", proxied.bodyString())

            val local = handler(Request(GET, "/simulation-result"))
            assertEquals(OK, local.status)
            assertTrue(local.bodyString().contains("totalEnergyConsumed_MWh"))
        } finally {
            catalog.stop()
        }
    }

    @Test
    fun catalogIsAnsweredLocally() {
        val catalog = { _: Request -> Response(OK).body("from-catalog") }
            .asServer(Netty(0))
            .start()
        try {
            // Wiring only: a bare EnergyModel has no live slider state, so the session is stubbed
            // the way ApiServerTest stubs the company catalogue.
            val base = energy.lux.service.testSession(EnergyModel())
            val session = object : energy.lux.service.SimulationSession(
                base.em, base.catalog, base.dataset, base.residential, base.label,
            ) {
                override fun getCatalog(): energy.lux.dto.CatalogResponse =
                    energy.lux.dto.CatalogResponse(
                        scenarioUUID = null,
                        scenarios = listOf(
                energy.lux.dto.ScenarioMetaData("11111111-1111-1111-1111-111111111111", "Huidige situatie", "Current situation", "", ""),
            ),
                        settings = energy.lux.dto.CatalogSettings(
                            timeStep_h = 0.25,
                            summerWeekNumber = 27,
                            winterWeekNumber = 3,
                            simDuration_h = 8760.0,
                            isPublicModel = false,
                            resultsUISelectedChartTypes_Energy = emptyList(),
                            resultsUISelectedChartTypes_Economic = emptyList(),
                            resultsUISelectedChartTypes_Sustainability = emptyList(),
                            activeMapOverlayTypes = emptyList(),
                            source = emptyMap(),
                        ),
                        infoTexts = emptyMap(),
                        tabs = emptyList(),
                    )
            }
            val handler = createHandler(
                energy.lux.service.SessionRegistry(initialSessions = mapOf("businesspark" to session)),
                catalogFallback("http://127.0.0.1:${catalog.port()}"),
            )

            // /catalog is a local route, so it must not fall through to the proxy.
            val response = handler(Request(GET, "/catalog?dataset=businesspark"))
            assertEquals(OK, response.status)
            val body = response.bodyString()
            assertTrue(body.contains("\"scenario\":\"Custom\""), body)
            assertTrue(body.contains("\"scenarios\""), body)
        } finally {
            catalog.stop()
        }
    }
}
