@file:OptIn(ExperimentalJsExport::class)

package energy.lux.dto

import kotlin.js.ExperimentalJsExport
import kotlin.js.JsExport
import kotlinx.serialization.Serializable

@JsExport
@Serializable
data class DefaultRapidRunResult(
    override val totalEnergyConsumed_MWh: Double,
    override val totalEnergyProduced_MWh: Double,
) : RapidRunResult()
