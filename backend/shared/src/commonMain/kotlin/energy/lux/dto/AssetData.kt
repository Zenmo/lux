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
    abstract val gridNodes: List<GridNodeAssetData>
}

@JsExport
@Serializable
data class AssetDataResponse(
    override val buildings: List<BuildingAssetData>,
    override val gridConnections: List<GridConnectionAssetData>,
    override val gridNodes: List<GridNodeAssetData>,
) : AssetDataResult() {
    /** JS interop */
    val buildingsArray get() = buildings.toTypedArray()

    /** JS interop */
    val gridConnectionsArray get() = gridConnections.toTypedArray()

    /** JS interop */
    val gridNodesArray get() = gridNodes.toTypedArray()
}

@JsExport
@Serializable
data class BuildingAssetData(
    val id: String?,
    val installedPVPower_kW: Double,
    val buildingType: BuildingType?,
    val energyLabel: EnergyLabel?,
    val buildYear: Int?,
    val parkingSpaceType: ParkingSpaceType?,
    val gridLoopId: String?,
    val supplyAreaIds: SupplyAreaIds? = null,
)

@JsExport
@Serializable
data class GridConnectionAssetData(
    val id: String?,
    val installedPVPower_kW: Double,
    val gridLoopId: String?,
    val supplyAreaIds: SupplyAreaIds? = null,
)

@JsExport
@Serializable
data class GridNodeAssetData(
    val id: String?,
    val gridLoopId: String?,
    val supplyAreaIds: SupplyAreaIds? = null,
)

@JsExport
@Serializable
data class SupplyAreaIds(
    val lvlv: String? = null,
    val mvlv: String? = null,
    val mvmv: String? = null,
    val hvmv: String? = null,
    val hvhv: String? = null,
)

@JsExport
@Serializable
enum class BuildingType {
    DETAILED_COMPANY,
    GENERIC_COMPANY,
    MIXED,
    HOUSE,
}

@JsExport
@Serializable
enum class EnergyLabel {
    A,
    B,
    C,
    D,
    E,
    F,
    G,
}

@JsExport
@Serializable
enum class ParkingSpaceType {
    PUBLIC,
    PRIVATE,
    ELECTRIC,
    DISABLED,
    KISS_AND_RIDE,
}
