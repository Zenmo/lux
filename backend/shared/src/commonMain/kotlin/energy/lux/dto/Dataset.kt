package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

@JsExport
@Serializable
data class Dataset(
    val id: String,
    val label: String,
)

@JsExport
@Serializable
data class DatasetList(
    val datasets: List<Dataset>,
)
