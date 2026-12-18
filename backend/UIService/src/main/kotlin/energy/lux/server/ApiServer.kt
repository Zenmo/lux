package energy.lux.server

import energy.lux.endpoints.AssetDataEndpoint
import energy.lux.endpoints.AuthLoginEndpoint
import energy.lux.endpoints.FilterMatchesEndpoint
import energy.lux.endpoints.Buildings3dEndpoint
import energy.lux.endpoints.CapacitySharingGetEndpoint
import energy.lux.endpoints.CapacitySharingPostEndpoint
import energy.lux.endpoints.CatalogEndpoint
import energy.lux.endpoints.CompanyGetEndpoint
import energy.lux.endpoints.CompanyPostEndpoint
import energy.lux.endpoints.CustomGcGetEndpoint
import energy.lux.endpoints.CustomGcPostEndpoint
import energy.lux.endpoints.DatasetsEndpoint
import energy.lux.endpoints.CoopsGetEndpoint
import energy.lux.endpoints.EnergyHubGetEndpoint
import energy.lux.endpoints.EnergyHubPostEndpoint
import energy.lux.endpoints.CustomCoopPostEndpoint
import energy.lux.endpoints.GeoEndpoint
import energy.lux.endpoints.live.LiveDataEndpoint
import energy.lux.endpoints.live.LivePauseEndpoint
import energy.lux.endpoints.live.LiveSpeedEndpoint
import energy.lux.endpoints.live.LiveStartEndpoint
import energy.lux.endpoints.live.LiveStateEndpoint
import energy.lux.endpoints.EsdlExportGetEndpoint
import energy.lux.endpoints.RapidRunProgressEndpoint
import energy.lux.endpoints.ResultsDataEndpoint
import energy.lux.endpoints.ScenarioExportClearPostEndpoint
import energy.lux.endpoints.ScenarioExportPostEndpoint
import energy.lux.endpoints.ScenarioSavePostEndpoint
import energy.lux.endpoints.SessionCloseEndpoint
import energy.lux.endpoints.SessionSpecificEndpoint
import energy.lux.endpoints.SessionSpecificSseEndpoint
import energy.lux.endpoints.sseError
import energy.lux.endpoints.ValuesEndpoint
import energy.lux.service.SessionRegistry
import energy.lux.service.SimulationSession
import org.eclipse.jetty.server.Server
import org.http4k.core.ContentType
import org.http4k.core.Filter
import org.http4k.core.HttpHandler
import org.http4k.core.Method
import org.http4k.core.PolyFilter
import org.http4k.core.PolyHandler
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status
import org.http4k.core.then
import org.http4k.filter.AllowAll
import org.http4k.filter.AllowAllOriginPolicy
import org.http4k.filter.CorsAndRebindProtection
import org.http4k.filter.CorsPolicy
import org.http4k.filter.HttpRebindProtection
import org.http4k.filter.OriginPolicy
import org.http4k.filter.Pattern
import org.http4k.filter.PolyFilters
import org.http4k.filter.ServerFilters
import org.http4k.filter.SseRebindProtection
import org.http4k.routing.RoutingHttpHandler
import org.http4k.routing.RoutingSseHandler
import org.http4k.routing.ResourceLoader
import org.http4k.routing.bind
import org.http4k.routing.orElse
import org.http4k.routing.poly
import org.http4k.routing.routes
import org.http4k.routing.sse
import org.http4k.routing.static
import org.http4k.routing.to
import org.http4k.server.Http4kServer
import org.http4k.server.Jetty
import org.http4k.server.asServer
import org.http4k.sse.SseFilter
import org.http4k.sse.SseHandler
import org.http4k.sse.SseResponse

val defaultFallback: HttpHandler = { Response(Status.NOT_FOUND) }

/**
 * Serve a built frontend from the classpath, with a 404 for anything else.
 */
fun staticFileFallback(root: String): HttpHandler =
    routes(staticFilesFromClasspath(root), orElse bind defaultFallback)

/**
 * Serve a built frontend from the classpath as static files. http4k's own `mime.types` does not know
 * `.geojson`, so it is added explicitly, otherwise the frontend's map data would be refused as
 * `application/octet-stream`. Unlike [staticFileFallback], this does not answer unknown paths.
 */
fun staticFilesFromClasspath(root: String): RoutingHttpHandler =
    static(ResourceLoader.Classpath(root), "geojson" to ContentType("application/geo+json"))

fun startServer(
    sessions: SessionRegistry,
    port: Int = 8080,
    fallback: HttpHandler = defaultFallback,
) {
    createServer(sessions, port, fallback).start().block()
}

/**
 * Start the API server, optionally serving a built frontend from [staticResourceRoot] on the classpath.
 * A convenience for callers (notably Java ones) that should not need to see [HttpHandler].
 */
fun startApiServer(
    sessions: SessionRegistry,
    port: Int = 8080,
    staticResourceRoot: String? = null,
) {
    startServer(sessions, port, staticResourceRoot?.let(::staticFileFallback) ?: defaultFallback)
}

fun createServer(
    sessions: SessionRegistry,
    port: Int,
    fallback: HttpHandler = defaultFallback,
): Http4kServer {
    return createPolyHandler(sessions, fallback).asServer(Jetty(port))
}

/**
 * This CORS policy is mostly for development.
 * When the model is run by the Orchestrator, it takes over CORS handling.
 */
val corsPolicy = CorsPolicy(
    originPolicy = OriginPolicy.AllowAll(),
    headers = listOf("content-type", "cache-control", "last-event-id"),
    methods = Method.entries,
    credentials = true,
)

/**
 * The HTTP routes and the SSE routes combined. The SSE routes only answer requests with an
 * `Accept: text/event-stream` header; anything else falls through to the HTTP routes.
 */
fun createPolyHandler(
    sessions: SessionRegistry,
    fallback: HttpHandler = defaultFallback,
): PolyHandler =
    polyAccessLogFilter
        .then(PolyFilters.CorsAndRebindProtection(corsPolicy))
        .then(
            PolyHandler(
                http = httpRoutes(sessions, fallback),
                sse = sseRoutes(sessions),
            )
        )

/**
 * Handler without SSE for testing only.
 */
fun createHandler(
    sessions: SessionRegistry,
    fallback: HttpHandler = defaultFallback,
): HttpHandler {
    return accessLogFilter
        .then(ServerFilters.HttpRebindProtection(corsPolicy))
        .then(httpRoutes(sessions, fallback))
}

private fun httpRoutes(
    sessions: SessionRegistry,
    fallback: HttpHandler,
): RoutingHttpHandler {
    return routes(
        createSessionSpecificRouteHandler(sessions, ResultsDataEndpoint()),
        createSessionSpecificRouteHandler(sessions, RapidRunProgressEndpoint()),
        createSessionSpecificRouteHandler(sessions, ScenarioExportPostEndpoint()),
        createSessionSpecificRouteHandler(sessions, ScenarioExportClearPostEndpoint()),
        createSessionSpecificRouteHandler(sessions, EsdlExportGetEndpoint()),
        DatasetsEndpoint(sessions).route,
        SessionCloseEndpoint(sessions).route,
        AuthLoginEndpoint(sessions).route,
        createSessionSpecificRouteHandler(sessions, CatalogEndpoint()),
        createSessionSpecificRouteHandler(sessions, ValuesEndpoint()),
        createSessionSpecificRouteHandler(sessions, GeoEndpoint()),
        createSessionSpecificRouteHandler(sessions, Buildings3dEndpoint()),
        createSessionSpecificRouteHandler(sessions, AssetDataEndpoint()),
        createSessionSpecificRouteHandler(sessions, FilterMatchesEndpoint()),
        createSessionSpecificRouteHandler(sessions, CustomGcGetEndpoint()),
        createSessionSpecificRouteHandler(sessions, CustomGcPostEndpoint()),
        createSessionSpecificRouteHandler(sessions, CompanyGetEndpoint()),
        createSessionSpecificRouteHandler(sessions, CompanyPostEndpoint()),
        createSessionSpecificRouteHandler(sessions, CapacitySharingGetEndpoint()),
        createSessionSpecificRouteHandler(sessions, CapacitySharingPostEndpoint()),
        createSessionSpecificRouteHandler(sessions, EnergyHubGetEndpoint()),
        createSessionSpecificRouteHandler(sessions, CoopsGetEndpoint()),
        createSessionSpecificRouteHandler(sessions, EnergyHubPostEndpoint()),
        createSessionSpecificRouteHandler(sessions, CustomCoopPostEndpoint()),
        createSessionSpecificRouteHandler(sessions, ScenarioSavePostEndpoint()),
        createSessionSpecificRouteHandler(sessions, LiveStartEndpoint()),
        createSessionSpecificRouteHandler(sessions, LivePauseEndpoint()),
        createSessionSpecificRouteHandler(sessions, LiveSpeedEndpoint()),
        createSessionSpecificRouteHandler(sessions, LiveStateEndpoint()),
        orElse bind fallback,
    )
}

private fun sseRoutes(sessions: SessionRegistry): RoutingSseHandler =
    sse(createSessionSpecificSseRouteHandler(sessions, LiveDataEndpoint()))

fun createSessionSpecificRouteHandler(
    sessions: SessionRegistry,
    endpoint: SessionSpecificEndpoint,
): RoutingHttpHandler = endpoint.route to sessionHandler(sessions, endpoint::handle)

fun createSessionSpecificSseRouteHandler(
    sessions: SessionRegistry,
    endpoint: SessionSpecificSseEndpoint,
): RoutingSseHandler {
    val handler: SseHandler = { request ->
        val dataset = request.query("dataset")
        if (dataset.isNullOrBlank()) {
            sseError(Status.BAD_REQUEST)
        } else {
            endpoint.handle(sessions.getSession(dataset), request)
        }
    }
    return endpoint.route to handler
}

private fun sessionHandler(
    sessions: SessionRegistry,
    handle: (SimulationSession, Request) -> Response,
): HttpHandler = { request ->
    val dataset = request.query("dataset")
    if (dataset.isNullOrBlank()) {
        Response(Status.BAD_REQUEST).body("""{"error":"missing dataset parameter"}""")
    } else {
        handle(sessions.getSession(dataset), request)
    }
}
