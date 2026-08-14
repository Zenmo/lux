package energy.lux.server

import energy.lux.dto.RapidRunResult
import energy.lux.service.EnergyModelService
import org.http4k.core.HttpHandler
import org.http4k.core.Method.GET
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
import org.http4k.format.KotlinxSerialization.json
import org.http4k.routing.bind
import org.http4k.routing.routes
import org.http4k.server.Http4kServer
import org.http4k.server.Netty
import org.http4k.server.asServer

inline fun <reified T : RapidRunResult> startServer(
    service: EnergyModelService<T>,
    port: Int = 8081,
) {
    createServer(service, port).start().block()
}

inline fun <reified T : RapidRunResult> createServer(
    service: EnergyModelService<T>,
    port: Int,
): Http4kServer {
    return createHandler(service).asServer(Netty(port))
}

inline fun <reified T : RapidRunResult> createHandler(service: EnergyModelService<T>): HttpHandler {
    return routes(
        "/simulation-result" bind GET to {
            Response(OK).json(service.getSimulationResult())
                .header("Access-Control-Allow-Origin", "*")
        }
    )
}
