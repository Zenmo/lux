package energy.lux.dto

import kotlin.js.JsExport

/**
 * Options for [createValuesRequest]. `values` is a plain JavaScript object of `inputId -> value`.
 */
@JsExport
external interface ValuesRequestOptions {
    val scenarioUUID: String?
    val values: dynamic
    val coopId: String?
}

/** Helper function because a plain JavaScript object does not cross the boundary as a `Map`. */
@JsExport
fun createValuesRequest(options: ValuesRequestOptions): ValuesRequest {
    val values = mutableMapOf<String, Double>()
    val keys = js("options.values == null ? [] : Object.keys(options.values)") as Array<String>
    for (key in keys) {
        val value = options.values[key]
        if (value is Number) {
            values[key] = value.toDouble()
        }
    }
    return ValuesRequest(
        scenarioUUID = options.scenarioUUID,
        values = values,
        coopId = options.coopId,
    )
}
