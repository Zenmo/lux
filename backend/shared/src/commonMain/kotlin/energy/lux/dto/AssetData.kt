package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

/**
 * Response body of [energy.lux.endpoints.AssetDataEndpoint] (`GET /asset-data`).
 */
@JsExport
@Serializable
data class AssetDataResponse(
    val buildings: List<BuildingAssetData>,
    val gridConnections: List<GridConnectionAssetData>,
) {
    /** JS interop */
    val buildingsArray get() = buildings.toTypedArray()

    /** JS interop */
    val gridConnectionsArray get() = gridConnections.toTypedArray()

    fun toJsonString(): String = encodeDto(serializer())
}

@JsExport
@Serializable
data class BuildingAssetData(
    val id: String?,
    val installedPVPower_kW: Double,
)

@JsExport
@Serializable
data class GridConnectionAssetData(
    val id: String?,
    val installedPVPower_kW: Double,
)
