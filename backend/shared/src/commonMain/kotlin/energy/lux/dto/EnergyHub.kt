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
data class CustomCoopRequest(
    val action: String = "configure",
    val ids: List<String> = emptyList(),
) {
    /** JS interop */
    val idsArray get() = ids.toTypedArray()

    fun toJsonString(): String = dtoJson.encodeToString(serializer(), this)
}

@JsExport
@Serializable
data class CustomCoopState(
    val coopId: String? = null,
) {
    fun toJsonString(): String = dtoJson.encodeToString(serializer(), this)
}
