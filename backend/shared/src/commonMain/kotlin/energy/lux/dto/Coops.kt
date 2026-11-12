package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

@JsExport
@Serializable
data class CoopSummary(
    val coopId: String,
    val actorId: String? = null,
    val memberIds: List<String> = emptyList(),
) {
    val memberIdsArray get() = memberIds.toTypedArray()
}

@JsExport
@Serializable
data class CoopList(
    val coops: List<CoopSummary> = emptyList(),
) {
    val coopsArray get() = coops.toTypedArray()

    fun toJsonString(): String = dtoJson.encodeToString(serializer(), this)
}
