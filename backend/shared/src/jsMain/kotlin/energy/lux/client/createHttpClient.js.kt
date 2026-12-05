package energy.lux.client

import io.ktor.client.HttpClient
import io.ktor.client.engine.js.Js
import io.ktor.client.plugins.sse.SSE
import kotlinx.coroutines.Dispatchers

internal actual fun createHttpClient(): HttpClient = HttpClient(Js) {
    engine {
        // Dispatchers.Default can belong to the host page's Kotlin/JS app: kotlinx.coroutines shares it
        // through window.coroutineDispatcher. Ktor then can't find it in the context and streaming fails.
        // Main is this app's own wrapper around it.
        dispatcher = Dispatchers.Main
        configureRequest {
            // Do send cookies
            credentials = "include"
        }
    }
    install(SSE)
}
