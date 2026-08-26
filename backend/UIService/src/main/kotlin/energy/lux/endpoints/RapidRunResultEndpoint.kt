package energy.lux.endpoints

import energy.lux.dto.RapidRunResult
import energy.lux.service.SimulationSession
import kotlinx.serialization.InternalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.routing.bind

/** Example typed rapid-run summary endpoint (`GET /simulation-result`). */
class RapidRunResultEndpoint : SessionSpecificEndpoint {
    override val route = "/simulation-result" bind GET

    override fun handle(simulationSession: SimulationSession, request: Request): Response {
        val body = encode(simulationSession.getSimulationResult())
        return Response(OK).body(body)
    }

    @OptIn(InternalSerializationApi::class)
    fun encode(rapidRunResult: RapidRunResult): String {
        @Suppress("UNCHECKED_CAST")
        val serializer = rapidRunResult::class.serializer() as KSerializer<RapidRunResult>
        return Json.encodeToString(serializer, rapidRunResult)
    }
}
