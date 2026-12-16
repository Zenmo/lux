package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

/**
 * Request body of `POST /values`: a scenario to select and/or slider values to apply.
 *
 * Both fields are optional. A scenario is addressed by its UUID, the one `GET /catalog` handed out in
 * [ScenarioMetaData]; its presets apply first and explicit values on top, which marks the session Custom —
 * Custom being the absence of a scenario, so it is never posted. An empty request is a deliberate re-run of
 * whatever the model holds.
 *
 * See [energy.lux.endpoints.ValuesEndpoint] and `SimulationSession.updateValues`.
 */
@JsExport
@Serializable
data class ValuesRequest(
    val scenarioUUID: String? = null,
    /** `inputId -> value`. Ids the catalog does not serve are ignored. */
    val values: Map<String, Double> = emptyMap(),
    val coopId: String? = null,
) {
    fun toJsonString(): String = encodeDto(serializer())
}

/**
 * Apply-and-report answer of `POST /values?recompute=false`.
 *
 * Because the year is not recomputed, the response carries the engine's own standing rather than
 * KPI's: [values] is the model's current reading of every slider (which may differ from what was
 * requested — a fleet counts whole vehicles, for instance), and [ranges] holds only the inputs whose
 * range comes from model state, so the frontend can re-bound those controls. [disabled] lists the inputs
 * that are greyed out now and [hidden] the ones not drawn now, which can change with what another input set.
 *
 * See [energy.lux.endpoints.ValuesEndpoint] and `SimulationSession.updateValues`.
 */
@JsExport
@Serializable
data class ValuesAppliedResponse(
    val scenarioUUID: String? = null,
    val values: Map<String, Double> = emptyMap(),
    val ranges: Map<String, List<Double>> = emptyMap(),
    val disabled: List<String> = emptyList(),
    val hidden: List<String> = emptyList(),
) {
    /** JS interop */
    val disabledArray get() = disabled.toTypedArray()

    /** JS interop */
    val hiddenArray get() = hidden.toTypedArray()

    fun toJsonString(): String = encodeDto(serializer())
}
