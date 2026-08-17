package energy.lux.server

import energy.lux.dto.RapidRunResult
import energy.lux.service.DefaultEnergyModelService
import energy.lux.service.EnergyModelService
import org.http4k.client.JavaHttpClient
import org.http4k.core.HttpHandler
import org.http4k.core.Method.GET
import org.http4k.core.Response
import org.http4k.core.Status
import org.http4k.core.Status.Companion.OK
import org.http4k.core.Uri
import org.http4k.core.then
import org.http4k.filter.ClientFilters
import org.http4k.format.KotlinxSerialization.json
import org.http4k.routing.bind
import org.http4k.routing.orElse
import org.http4k.routing.routes
import org.http4k.server.Http4kServer
import org.http4k.server.Netty
import org.http4k.server.asServer

val defaultFallback: HttpHandler = { Response(Status.NOT_FOUND) }

inline fun <reified T : RapidRunResult> startServer(
    service: EnergyModelService<T>,
    port: Int = 8080,
    noinline fallback: HttpHandler = defaultFallback,
) {
    createServer(service, port, fallback).start().block()
}

// Java-friendly entry method
fun startInFrontOfCatalog(
    service: DefaultEnergyModelService,
    publicPort: Int,
    catalogBaseUrl: String,
) {
    startServer(service, publicPort, catalogFallback(catalogBaseUrl))
}

inline fun <reified T : RapidRunResult> createServer(
    service: EnergyModelService<T>,
    port: Int,
    noinline fallback: HttpHandler = defaultFallback,
): Http4kServer {
    return createHandler(service, fallback).asServer(Netty(port))
}

fun catalogFallback(catalogBaseUrl: String): HttpHandler {
    return ClientFilters.SetHostFrom(Uri.of(catalogBaseUrl)).then(JavaHttpClient())
}

inline fun <reified T : RapidRunResult> createHandler(
    service: EnergyModelService<T>,
    noinline fallback: HttpHandler = defaultFallback,
): HttpHandler {
    val api = "/simulation-result" bind GET to {
        Response(OK).json(service.getSimulationResult())
            .header("Access-Control-Allow-Origin", "*")
    }

    return routes(api, orElse bind fallback)
}
