package energy.lux.server

import org.http4k.core.Filter
import org.http4k.core.PolyFilter
import org.http4k.core.PolyHandler
import org.http4k.core.Request
import org.http4k.core.Status
import org.http4k.core.then
import org.http4k.sse.then
import org.http4k.sse.SseFilter
import org.http4k.sse.SseResponse
import kotlin.time.Duration
import kotlin.time.measureTime
import kotlin.time.measureTimedValue

/**
 * Logs a short line for every request like "200 GET /geo (40ms)", except for the rapid run's progress: the
 * interface asks for that several times a second.
 */
val accessLogFilter: Filter = Filter { next ->
    { request: Request ->
        val (response, duration) = measureTimedValue {
            next(request)
        }

        if (request.uri.path != "/rapid-run/progress" || !response.status.successful) {
            println(createLogMessage(request, response.status, duration))
        }
        response
    }
}

val sseAccessLogFilter: SseFilter = SseFilter { next ->
    { request: Request ->
        val (response, duration) = measureTimedValue {
            next(request)
        }

        println(createLogMessage(request, response.status, duration))
        response
    }
}

fun createLogMessage(request: Request, status: Status, duration: Duration): String {
    val method = request.method.name
    val path = request.uri.path

    return "${status.code} $method $path (${duration.inWholeMilliseconds}ms)"
}

val polyAccessLogFilter: PolyFilter = PolyFilter { next: PolyHandler ->
    PolyHandler(
        http = next.http?.let { accessLogFilter.then(it) },
        sse = next.sse?.let { sseAccessLogFilter.then(it) },
        ws = next.ws,
    )
}
