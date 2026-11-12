package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

@JsExport
@Serializable
data class EnergyHubState(
    val coopId: String? = null,
) {
    fun toJsonString(): String = encodeDto(serializer())
}

@JsExport
@Serializable
data class EnergyHubRequest(
    val action: String = "configure",
    val ids: List<String> = emptyList(),
) {
    /** JS interop */
    val idsArray get() = ids.toTypedArray()

    fun toJsonString(): String = encodeDto(serializer())
}

@JsExport
@Serializable
data class FilterCoopRequest(
    val action: String = "configure",
    val ids: List<String> = emptyList(),
    /**
     * For a clear: the coop it is meant for. The coop that stands is removed only when it is this one; without an id,
     * whatever stands is removed.
     */
    val coopId: String? = null,
) {
    /** JS interop */
    val idsArray get() = ids.toTypedArray()

    fun toJsonString(): String = dtoJson.encodeToString(serializer(), this)
}

@JsExport
@Serializable
data class FilterCoopState(
    val coopId: String? = null,
    val memberIds: List<String> = emptyList(),
) {
    /** JS interop */
    val memberIdsArray get() = memberIds.toTypedArray()

    fun toJsonString(): String = dtoJson.encodeToString(serializer(), this)
}
