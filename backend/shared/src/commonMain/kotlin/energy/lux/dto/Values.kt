package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

/**
 * Request body of `POST /values`: a scenario to select and/or slider values to apply.
 *
 * Both fields are optional. A scenario selection applies that scenario's presets; explicit values
 * are then applied on top and mark the session `Custom`. An empty request is a deliberate re-run of
 * whatever the model holds.
 *
 * See [energy.lux.endpoints.ValuesEndpoint] and `SimulationSession.updateValues`.
 */
@JsExport
@Serializable
data class ValuesRequest(
    val scenario: String? = null,
    /** `inputId -> value`. Ids the catalog does not serve are ignored. */
    val values: Map<String, Double> = emptyMap(),
) {
    fun toJsonString(): String = encodeDto(serializer())
}

/**
 * Apply-and-report answer of `POST /values?recompute=false`.
 *
 * Because the year is not recomputed, the response carries the engine's own standing rather than
 * KPI's: [values] is the model's current reading of every slider (which may differ from what was
 * requested — a fleet counts whole vehicles, for instance), and [ranges] holds only the inputs whose
 * range comes from model state, so the frontend can re-bound those controls.
 *
 * See [energy.lux.endpoints.ValuesEndpoint] and `SimulationSession.updateValues`.
 */
@JsExport
@Serializable
data class ValuesAppliedResponse(
    val scenario: String,
    val values: Map<String, Double> = emptyMap(),
    val ranges: Map<String, List<Double>> = emptyMap(),
) {
    fun toJsonString(): String = encodeDto(serializer())
}
