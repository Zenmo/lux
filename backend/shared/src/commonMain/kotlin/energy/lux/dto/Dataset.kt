package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

@JsExport
@Serializable
data class Dataset(
    val id: String,
    val label: String,
)

/**
 * Response body of [energy.lux.endpoints.DatasetsEndpoint] (`GET /datasets`).
 */
@JsExport
@Serializable
data class DatasetList(
    val datasets: List<Dataset>,
) {
    /** JS interop */
    val datasetsArray get() = datasets.toTypedArray()

    fun toJsonString(): String = encodeDto(serializer())
}
