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
    val heatingType: HeatingType? = null,
    val heatGridIds: HeatGridIds? = null,
)

@JsExport
@Serializable
data class GridConnectionAssetData(
    val id: String?,
    val installedPVPower_kW: Double,
    val gridLoopId: String?,
    val supplyAreaIds: SupplyAreaIds? = null,
    val heatingType: HeatingType? = null,
    val heatStrategy: HeatStrategy? = null,
    val heatGridIds: HeatGridIds? = null,
)

@JsExport
@Serializable
data class GridNodeAssetData(
    val id: String?,
    val gridLoopId: String?,
    val supplyAreaIds: SupplyAreaIds? = null,
    val heatGridIds: HeatGridIds? = null,
)

@JsExport
@Serializable
data class HeatGridIds(
    val root: String? = null,
    val transport: String? = null,
    val distribution: String? = null,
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
enum class HeatingType {
    NONE,
    GAS_BURNER,
    HYBRID_HEATPUMP,
    ELECTRIC_HEATPUMP,
    HYDROGENBURNER,
    GAS_CHP,
    DISTRICTHEAT,
    LT_DISTRICTHEAT,
    CUSTOM,
    MIXED,
}

@JsExport
@Serializable
enum class HeatStrategy {
    UNKNOWN,
    SAVINGS,
    GAS_GRID,
    ALL_ELECTRIC_2040,
    ALL_ELECTRIC_2050,
    DH_SHORT_TERM,
    DH_LONG_TERM,
    NEW_CONSTRUCTION,
    BUSINESS_PARK,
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
