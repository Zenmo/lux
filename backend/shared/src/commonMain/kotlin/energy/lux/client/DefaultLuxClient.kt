package energy.lux.client

import energy.lux.dto.AssetDataResponse
import kotlin.js.JsExport

@JsExport
class DefaultLuxClient(
    baseUrl: String = "http://localhost:8080",
) : LuxClient<AssetDataResponse>(AssetDataResponse.serializer(), baseUrl)
