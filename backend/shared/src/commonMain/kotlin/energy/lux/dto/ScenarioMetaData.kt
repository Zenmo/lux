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
