package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

@JsExport
@Serializable
data class ScenarioMetaData(
    val scenarioUUID: String,
    val scenarioNameDutch: String,
    val scenarioNameEnglish: String,
    val scenarioInfoDutch: String,
    val scenarioInfoEnglish: String,
)

@JsExport
@Serializable
data class SaveScenarioRequest(
    val name: String = "",
    val overwrite: Boolean = false,
) {
    fun toJsonString(): String = encodeDto(serializer())
}

@JsExport
@Serializable
data class SaveScenarioResponse(
    val saved: Boolean,
    val exists: Boolean = false,
    val reason: String? = null,
    val scenarioUUID: String? = null,
    val scenarios: List<ScenarioMetaData> = emptyList(),
) {
    /** JS interop */
    val scenariosArray get() = scenarios.toTypedArray()

    fun toJsonString(): String = encodeDto(serializer())
}
