package energy.lux.client

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.sse.SSE

internal actual fun createHttpClient(): HttpClient = HttpClient(CIO) { install(SSE) }
