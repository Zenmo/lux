package energy.lux.client

import energy.lux.dto.DefaultRapidRunResult
import kotlin.js.JsExport

@JsExport
class DefaultLuxClient(
    baseUrl: String = "http://localhost:8080",
) : LuxClient<DefaultRapidRunResult>(DefaultRapidRunResult.serializer(), baseUrl)
