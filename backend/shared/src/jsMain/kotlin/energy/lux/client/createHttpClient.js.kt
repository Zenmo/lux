package energy.lux.client

import io.ktor.client.HttpClient
import io.ktor.client.engine.js.Js
import io.ktor.client.plugins.sse.SSE

internal actual fun createHttpClient(): HttpClient = HttpClient(Js) {
    engine {
        configureRequest {
            // Do send cookies
            credentials = "include"
        }
    }
    install(SSE)
}
