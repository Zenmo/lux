package energy.lux.endpoints

import energy.lux.service.SimulationSession
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/**
 * Serves what is installed on each building and each grid connection (`GET /asset-data`).
 *
 * Separate from [GeoEndpoint] on purpose: that one says where things are, this one says what stands there.
 * See [energy.lux.dto.AssetDataResponse].
 */
class AssetDataEndpoint : SessionSpecificEndpoint {
    override val route = "/asset-data" bind GET

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        return Response(OK).body(simulationSession.getAssetData().toJsonString())
    }
}
