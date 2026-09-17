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
import energy.lux.endpoints.GeoEndpoint
import energy.lux.endpoints.RapidRunResultEndpoint
import energy.lux.endpoints.ResultsDataEndpoint
import energy.lux.endpoints.ResultsEndpoint
import energy.lux.endpoints.ScopeEndpoint
import energy.lux.endpoints.SessionSpecificEndpoint
import energy.lux.service.SessionRegistry
import energy.lux.service.SimulationSession
import org.http4k.client.JavaHttpClient
import org.http4k.core.ContentType
import org.http4k.core.Filter
import org.http4k.core.HttpHandler
import org.http4k.core.Method
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status
import org.http4k.core.Uri
import org.http4k.core.then
import org.http4k.filter.AllowAllOriginPolicy
import org.http4k.filter.ClientFilters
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
 * Main entry point of the new server.
 * This replaces [energy.lux.uiservices.server.CatalogServer].
 */
fun startInFrontOfCatalog(
    sessions: SessionRegistry,
    publicPort: Int,
    catalogBaseUrl: String,
    staticResourceRoot: String? = null,
) {
    var fallback = catalogFallback(catalogBaseUrl)

    if (staticResourceRoot != null) {
        fallback = routes(
            staticFilesFromClasspath(staticResourceRoot),
            orElse bind catalogFallback(catalogBaseUrl)
        )
    }

    startServer(sessions, publicPort, fallback)
}

/**
 * Serve a built frontend from the classpath as static files. http4k's own `mime.types` does not know
 * `.geojson`, so it is added explicitly, otherwise the frontend's map data would be refused as
 * `application/octet-stream`. Unlike [singlePageApp], this does NOT fall back to the index page for
 * unknown paths, so the legacy catalog endpoints (/catalog, /values, ...) still fall through to the
 * CatalogServer proxy.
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
    return accessLogFilter
        .then(corsFilter)
        .then(
            routes(
                createSessionSpecificRouteHandler(sessions, RapidRunResultEndpoint()),
                createSessionSpecificRouteHandler(sessions, ResultsDataEndpoint()),
                DatasetsEndpoint(sessions).route,
                createSessionSpecificRouteHandler(sessions, CatalogEndpoint()),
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
    val dataset = request.query("dataset") ?: "businesspark"
    val session = sessions.getSession(dataset)
    handle(session, request)
}

/**
 * Allow the browser to read this server's own routes.
 *
 * This used to be `ResponseFilters.Tap { it.header("Access-Control-Allow-Origin", "*") }`, which stamped
 * nothing: http4k messages are immutable, `header()` returns a NEW response, and `Tap` exists for side
 * effects and drops what the block returns. Nobody noticed because no browser had reached a route this
 * server answers itself — the app's reads all fell through to the catalog server, which sets its own CORS
 * headers. `/results-data` is the first one that does not, and it was blocked outright.
 *
 * [ServerFilters.Cors] is the intended tool and also answers the `OPTIONS` preflight the old filter ignored.
 * The policy is the one the original line meant: any origin, no credentials — so the header is a literal
 * `*`, and it is sent even to a caller that presents no `Origin` at all. The header lens replaces rather
 * than appends, so a fall-through response that already carries the catalog server's `*` keeps exactly one.
 */
val corsFilter: Filter = ServerFilters.Cors(
    CorsPolicy(
        originPolicy = AllowAllOriginPolicy,
        headers = listOf("content-type"),
        methods = Method.entries,
        credentials = false,
    )
)
