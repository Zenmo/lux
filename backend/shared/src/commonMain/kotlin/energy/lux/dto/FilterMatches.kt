package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

/** Response body of [energy.lux.endpoints.FilterMatchesEndpoint] (`GET /filter-matches`). */
@JsExport
@Serializable
data class FilterMatchesResponse(
    val gridConnectionIds: List<String>,
) {
    /** JS interop */
    val gridConnectionIdsArray get() = gridConnectionIds.toTypedArray()

    fun toJsonString(): String = encodeDto(serializer())
}

@JsExport
@Serializable
enum class ValueFilter {
    CONSUMPTION_ABOVE,
    PEAK_ABOVE,
    NET_EXPORTER,
}
