package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

/**
 * Response body of [energy.lux.endpoints.AssetDataEndpoint] (`GET /asset-data`).
 *
 * Abstract so a session subclass can answer with a subtype carrying extra fields;
 * the endpoint encodes with the runtime serializer, so they survive on the wire.
 * See `energy.lux.service.ExtensibilityTest`.
 */
@JsExport
@Serializable
abstract class AssetDataResult {
    abstract val buildings: List<BuildingAssetData>
    abstract val gridConnections: List<GridConnectionAssetData>
}

@JsExport
@Serializable
data class AssetDataResponse(
    override val buildings: List<BuildingAssetData>,
    override val gridConnections: List<GridConnectionAssetData>,
) : AssetDataResult() {
    /** JS interop */
    val buildingsArray get() = buildings.toTypedArray()

    /** JS interop */
    val gridConnectionsArray get() = gridConnections.toTypedArray()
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
