package energy.lux.server

import energy.lux.endpoints.Buildings3dEndpoint
import energy.lux.endpoints.CapacitySharingGetEndpoint
import energy.lux.endpoints.CapacitySharingPostEndpoint
import energy.lux.endpoints.CatalogEndpoint
import energy.lux.endpoints.CompanyGetEndpoint
import energy.lux.endpoints.CompanyPostEndpoint
import energy.lux.endpoints.CoopGetEndpoint
import energy.lux.endpoints.CoopPostEndpoint
import energy.lux.endpoints.CustomGcGetEndpoint
import energy.lux.endpoints.CustomGcPostEndpoint
import energy.lux.endpoints.DatasetsEndpoint
import energy.lux.endpoints.EnergyHubGetEndpoint
import energy.lux.endpoints.EnergyHubPostEndpoint
import energy.lux.endpoints.FilterCoopPostEndpoint
import energy.lux.endpoints.GeoEndpoint
import energy.lux.endpoints.LivePauseEndpoint
import energy.lux.endpoints.LiveRestartEndpoint
import energy.lux.endpoints.LiveSpeedEndpoint
import energy.lux.endpoints.LiveStartEndpoint
import energy.lux.endpoints.LiveStateEndpoint
import energy.lux.endpoints.RapidRunResultEndpoint
import energy.lux.endpoints.ResultsDataEndpoint
import energy.lux.endpoints.ResultsEndpoint
import energy.lux.endpoints.ScenarioSavePostEndpoint
import energy.lux.endpoints.ScopeEndpoint
import energy.lux.endpoints.SessionSpecificEndpoint
import energy.lux.endpoints.ValuesEndpoint
import energy.lux.service.SessionRegistry
import energy.lux.service.SimulationSession
import kotlinx.serialization.json.Json
import org.http4k.core.ContentType
import org.http4k.core.Filter
import org.http4k.core.HttpHandler
import org.http4k.core.Method
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status
import org.http4k.core.then
import org.http4k.filter.AllowAllOriginPolicy
import org.http4k.filter.CorsPolicy
import org.http4k.filter.ServerFilters
import org.http4k.routing.RoutingHttpHandler
import org.http4k.routing.ResourceLoader
import org.http4k.routing.bind
import org.http4k.routing.orElse
import org.http4k.routing.routes
import org.http4k.routing.static
import org.http4k.server.Http4kServer
import org.http4k.server.Netty
import org.http4k.server.asServer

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
    return createHandler(sessions, fallback).asServer(Netty(port))
}

fun createHandler(
    sessions: SessionRegistry,
    fallback: HttpHandler = defaultFallback,
): HttpHandler {
    return accessLogFilter
        .then(corsFilter)
        .then(
            routes(
                createSessionSpecificRouteHandler(sessions, RapidRunResultEndpoint()),
                createSessionSpecificRouteHandler(sessions, ResultsDataEndpoint()),
                DatasetsEndpoint(sessions).route,
                createSessionSpecificRouteHandler(sessions, CatalogEndpoint()),
                createSessionSpecificRouteHandler(sessions, ValuesEndpoint()),
                createSessionSpecificRouteHandler(sessions, ResultsEndpoint()),
                createSessionSpecificRouteHandler(sessions, ScopeEndpoint()),
                createSessionSpecificRouteHandler(sessions, GeoEndpoint()),
                createSessionSpecificRouteHandler(sessions, Buildings3dEndpoint()),
                createSessionSpecificRouteHandler(sessions, CoopGetEndpoint()),
                createSessionSpecificRouteHandler(sessions, CoopPostEndpoint()),
                createSessionSpecificRouteHandler(sessions, CustomGcGetEndpoint()),
                createSessionSpecificRouteHandler(sessions, CustomGcPostEndpoint()),
                createSessionSpecificRouteHandler(sessions, CompanyGetEndpoint()),
                createSessionSpecificRouteHandler(sessions, CompanyPostEndpoint()),
                createSessionSpecificRouteHandler(sessions, CapacitySharingGetEndpoint()),
                createSessionSpecificRouteHandler(sessions, CapacitySharingPostEndpoint()),
                createSessionSpecificRouteHandler(sessions, EnergyHubGetEndpoint()),
                createSessionSpecificRouteHandler(sessions, EnergyHubPostEndpoint()),
                createSessionSpecificRouteHandler(sessions, FilterCoopPostEndpoint()),
                createSessionSpecificRouteHandler(sessions, ScenarioSavePostEndpoint()),
                createSessionSpecificRouteHandler(sessions, LiveStartEndpoint()),
                createSessionSpecificRouteHandler(sessions, LivePauseEndpoint()),
                createSessionSpecificRouteHandler(sessions, LiveSpeedEndpoint()),
                createSessionSpecificRouteHandler(sessions, LiveRestartEndpoint()),
                createSessionSpecificRouteHandler(sessions, LiveStateEndpoint()),
                orElse bind fallback,
            )
        )
}

fun createSessionSpecificRouteHandler(
    sessions: SessionRegistry,
    endpoint: SessionSpecificEndpoint,
): RoutingHttpHandler = endpoint.route to sessionHandler(sessions, endpoint::handle)

private fun sessionHandler(
    sessions: SessionRegistry,
    handle: (SimulationSession, Request) -> Response,
): HttpHandler = { request ->
    val dataset = request.query("dataset")
    if (dataset.isNullOrBlank()) {
        Response(Status.BAD_REQUEST).body("""{"error":"missing dataset parameter"}""")
    } else {
        try {
            handle(sessions.getSession(dataset), request)
        } catch (e: Exception) {
            if (e.message?.contains("Unknown dataset") == true) {
                Response(Status.NOT_FOUND).body("""{"error":${Json.encodeToString(e.message)}}""")
            } else {
                throw e
            }
        }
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
        headers = listOf("content-type"),
        methods = Method.entries,
        credentials = false,
    )
)
