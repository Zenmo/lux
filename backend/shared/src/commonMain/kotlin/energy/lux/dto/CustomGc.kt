package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

@JsExport
@Serializable
data class CustomGcRequest(
    val action: String,
    val kind: String? = null,
    val gridNodeId: String? = null,
    val polygon: List<List<Double>> = emptyList(),
    val lat: Double? = null,
    val lon: Double? = null,
    val id: String? = null,
    val values: Map<String, Double> = emptyMap(),
) {
    fun toJsonString(): String = encodeDto(serializer())
}

@JsExport
@Serializable
data class CustomGcEntry(
    val id: String,
    val kind: String,
    val name: String,
)

@JsExport
@Serializable
data class CustomGcControl(
    val id: String,
    val label: String,
    val kind: String,
    val unit: String = "",
    val min: Double = 0.0,
    val max: Double = 0.0,
    val step: Double = 1.0,
    val value: Double = 0.0,
    val options: List<String> = emptyList(),
) {
    /** JS interop */
    val optionsArray get() = options.toTypedArray()
}

@JsExport
@Serializable
data class CustomGcSettings(
    val id: String,
    val kind: String,
    val name: String,
    val gridNodeId: String? = null,
    val readouts: Map<String, Double> = emptyMap(),
    val controls: List<CustomGcControl> = emptyList(),
) {
    /** JS interop */
    val controlsArray get() = controls.toTypedArray()
}

@JsExport
@Serializable
data class CustomGcResponse(
    val scenarioUUID: String? = null,
    val assets: List<CustomGcEntry> = emptyList(),
    val settings: CustomGcSettings? = null,
    val applied: List<String> = emptyList(),
) {
    /** JS interop */
    val assetsArray get() = assets.toTypedArray()

    /** JS interop */
    val appliedArray get() = applied.toTypedArray()

    fun toJsonString(): String = encodeDto(serializer())
}
