package energy.lux.server

import energy.lux.service.DefaultEnergyModelService
import energy.lux.engine.EnergyModel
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
                DefaultEnergyModelService(energyModel),
                catalogFallback("http://127.0.0.1:${catalog.port()}"),
            )

            val proxied = handler(Request(GET, "/catalog?dataset=businesspark"))
            assertEquals(OK, proxied.status)
            assertEquals("from-catalog", proxied.bodyString())

            val local = handler(Request(GET, "/simulation-result"))
            assertEquals(OK, local.status)
            assertTrue(local.bodyString().contains("totalEnergyConsumed_MWh"))
        } finally {
            catalog.stop()
        }
    }
}
