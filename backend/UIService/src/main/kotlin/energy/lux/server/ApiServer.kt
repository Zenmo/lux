package energy.lux.server

import energy.lux.endpoints.DatasetsEndpoint
import energy.lux.endpoints.RapidRunResultEndpoint
import energy.lux.endpoints.SessionSpecificEndpoint
import energy.lux.service.SessionRegistry
import org.http4k.client.JavaHttpClient
import org.http4k.core.Filter
import org.http4k.core.HttpHandler
import org.http4k.core.Response
import org.http4k.core.Status
import org.http4k.core.Uri
import org.http4k.core.then
import org.http4k.filter.ClientFilters
import org.http4k.filter.ResponseFilters
import org.http4k.routing.RoutingHttpHandler
import org.http4k.routing.bind
import org.http4k.routing.orElse
import org.http4k.routing.routes
import org.http4k.server.Http4kServer
import org.http4k.server.Netty
import org.http4k.server.asServer

val defaultFallback: HttpHandler = { Response(Status.NOT_FOUND) }

/**
 * Main entry point of the new server.
 * This replaces [energy.lux.uiservices.server.CatalogServer].
 */
fun startInFrontOfCatalog(
    sessions: SessionRegistry,
    publicPort: Int,
    catalogBaseUrl: String,
) {
    startServer(sessions, publicPort, catalogFallback(catalogBaseUrl))
}

fun startServer(
    sessions: SessionRegistry,
    port: Int = 8080,
    fallback: HttpHandler = defaultFallback,
) {
    createServer(sessions, port, fallback).start().block()
}

fun createServer(
    sessions: SessionRegistry,
    port: Int,
    fallback: HttpHandler = defaultFallback,
): Http4kServer {
    return createHandler(sessions, fallback).asServer(Netty(port))
}

fun catalogFallback(catalogBaseUrl: String): HttpHandler {
    return ClientFilters.SetHostFrom(Uri.of(catalogBaseUrl)).then(JavaHttpClient())
}

fun createHandler(
    sessions: SessionRegistry,
    fallback: HttpHandler = defaultFallback,
): HttpHandler {
    return corsFilter.then(
        routes(
            createSessionSpecificRouteHandler(sessions, RapidRunResultEndpoint()),
            DatasetsEndpoint(sessions).route,
            orElse bind fallback,
        )
    )
}

fun createSessionSpecificRouteHandler(
    sessions: SessionRegistry,
    endpoint: SessionSpecificEndpoint,
): RoutingHttpHandler = endpoint.route to { request ->
    val dataset = request.query("dataset") ?: "businesspark"
    val session = sessions.getSession(dataset)
    endpoint.handle(session, request)
}

val corsFilter: Filter = ResponseFilters.Tap { response ->
    response.header("Access-Control-Allow-Origin", "*")
}
