package energy.lux.server

import energy.lux.endpoints.AssetDataEndpoint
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
import energy.lux.endpoints.ProjectCalculation
import energy.lux.endpoints.ProjectCalculationEndpoint
import energy.lux.endpoints.ProjectDataEndpoint
import energy.lux.endpoints.ProjectDocument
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
import org.http4k.core.ContentType
import org.http4k.core.Filter
import org.http4k.core.HttpHandler
import org.http4k.core.Method
import org.http4k.core.PolyHandler
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status
import org.http4k.core.then
import org.http4k.filter.AllowAllOriginPolicy
import org.http4k.filter.CorsPolicy
import org.http4k.filter.ServerFilters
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
    projectDocuments: Map<String, ProjectDocument> = emptyMap(),
    projectCalculations: Map<String, ProjectCalculation> = emptyMap(),
) {
    createServer(sessions, port, fallback, projectDocuments, projectCalculations).start().block()
}

/**
 * Start the API server, optionally serving a built frontend from [staticResourceRoot] on the classpath.
 * A convenience for callers (notably Java ones) that should not need to see [HttpHandler].
 *
 * [projectDocuments] are the documents of the project's own, by the name `GET /project-data/{name}` serves
 * them under: see [ProjectDataEndpoint]. [projectCalculations] are its calculations on the model, by the name
 * `POST /project-calculation/{name}` runs them under: see [ProjectCalculationEndpoint]. Left out, the server
 * has none of either.
 */
@JvmOverloads
fun startApiServer(
    sessions: SessionRegistry,
    port: Int = 8080,
    staticResourceRoot: String? = null,
    projectDocuments: Map<String, ProjectDocument> = emptyMap(),
    projectCalculations: Map<String, ProjectCalculation> = emptyMap(),
) {
    startServer(
        sessions,
        port,
        staticResourceRoot?.let(::staticFileFallback) ?: defaultFallback,
        projectDocuments,
        projectCalculations,
    )
}

fun createServer(
    sessions: SessionRegistry,
    port: Int,
    fallback: HttpHandler = defaultFallback,
    projectDocuments: Map<String, ProjectDocument> = emptyMap(),
    projectCalculations: Map<String, ProjectCalculation> = emptyMap(),
): Http4kServer {
    return createPolyHandler(sessions, fallback, projectDocuments, projectCalculations).asServer(Jetty(port))
}

/**
 * The HTTP routes and the SSE routes combined. The SSE routes only answer requests with an
 * `Accept: text/event-stream` header; anything else falls through to the HTTP routes.
 */
fun createPolyHandler(
    sessions: SessionRegistry,
    fallback: HttpHandler = defaultFallback,
    projectDocuments: Map<String, ProjectDocument> = emptyMap(),
    projectCalculations: Map<String, ProjectCalculation> = emptyMap(),
): PolyHandler =
    accessLogFilter
        .then(corsFilter)
        .then(poly(httpRoutes(sessions, fallback, projectDocuments, projectCalculations), sseRoutes(sessions)))

fun createHandler(
    sessions: SessionRegistry,
    fallback: HttpHandler = defaultFallback,
): HttpHandler {
    return accessLogFilter
        .then(corsFilter)
        .then(httpRoutes(sessions, fallback))
}

private fun httpRoutes(
    sessions: SessionRegistry,
    fallback: HttpHandler,
    projectDocuments: Map<String, ProjectDocument> = emptyMap(),
    projectCalculations: Map<String, ProjectCalculation> = emptyMap(),
): RoutingHttpHandler {
    return routes(
        createSessionSpecificRouteHandler(sessions, ResultsDataEndpoint()),
        createSessionSpecificRouteHandler(sessions, ScenarioExportPostEndpoint()),
        createSessionSpecificRouteHandler(sessions, ScenarioExportClearPostEndpoint()),
        DatasetsEndpoint(sessions).route,
        SessionCloseEndpoint(sessions).route,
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
        createSessionSpecificRouteHandler(sessions, ProjectDataEndpoint(projectDocuments)),
        createSessionSpecificRouteHandler(sessions, ProjectCalculationEndpoint(projectCalculations)),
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

/**
 * Allow the browser to read this server's routes.
 *
 * [ServerFilters.Cors] is the intended tool and also answers the `OPTIONS` preflight. The policy is
 * any origin, no credentials — so the header is a literal `*`, and it is sent even to a caller that
 * presents no `Origin` at all. The header lens replaces rather than appends, so a response that
 * already carries a `*` keeps exactly one.
 */
val corsFilter: Filter = ServerFilters.Cors(
    CorsPolicy(
        originPolicy = AllowAllOriginPolicy,
        headers = listOf("content-type", "cache-control", "last-event-id"),
        methods = Method.entries,
        credentials = false,
    )
)
