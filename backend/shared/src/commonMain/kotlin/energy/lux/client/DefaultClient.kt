@file:OptIn(ExperimentalJsExport::class)

package energy.lux.client

import energy.lux.dto.DefaultRapidRunResult
import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport

@JsExport
class DefaultClient(
    baseUrl: String = "http://localhost:8080",
) : Client<DefaultRapidRunResult>(DefaultRapidRunResult.serializer(), baseUrl)
