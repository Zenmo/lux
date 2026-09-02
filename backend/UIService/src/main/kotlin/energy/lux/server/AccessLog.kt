package energy.lux.server

import org.http4k.core.Filter
import org.http4k.core.Request
import kotlin.system.measureTimeMillis

/**
 * Logs a short line for every request like "200 GET /geo (40ms)"
 */
val accessLogFilter: Filter = Filter { next ->
    { request: Request ->
        val response: org.http4k.core.Response
        val durationMs = measureTimeMillis {
            response = next(request)
        }
        val statusCode = response.status.code
        val method = request.method.name
        val path = request.uri.path

        println("$statusCode $method $path (${durationMs}ms)")
        response
    }
}
