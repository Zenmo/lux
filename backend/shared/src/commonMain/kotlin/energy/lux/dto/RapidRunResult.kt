@file:OptIn(ExperimentalJsExport::class)

package energy.lux.dto

import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport
import kotlinx.serialization.Serializable

@JsExport
@Serializable
abstract class RapidRunResult {
    abstract val totalEnergyConsumed_MWh: Double
    abstract val totalEnergyProduced_MWh: Double
}
