package energy.lux.endpoints

import energy.lux.dto.AssetDataResult
import energy.lux.dto.dtoJson
import energy.lux.service.SimulationSession
import kotlinx.serialization.InternalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.serializer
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
        val body = encode(simulationSession.getAssetData())
        return Response(OK).body(body)
    }

    @OptIn(InternalSerializationApi::class)
    fun encode(assetData: AssetDataResult): String {
        @Suppress("UNCHECKED_CAST")
        val serializer = assetData::class.serializer() as KSerializer<AssetDataResult>
        return dtoJson.encodeToString(serializer, assetData)
    }
}
