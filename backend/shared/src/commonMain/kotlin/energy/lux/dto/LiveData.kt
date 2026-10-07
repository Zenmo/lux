package energy.lux.dto

import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.serialization.Serializable

/**
 * Which part of the model a live-data stream reads.
 *
 * Slices 3-5 add the scopes one by one; this slice answers only [ENERGY_MODEL].
 */
@Serializable
enum class LiveDataScope {
    ENERGY_MODEL,
    GRID_CONNECTION,
    COOP,
    GRID_NODE,
}

/** The energy carriers the engine tracks. Same literals as `OL_EnergyCarriers`, matched by name. */
@Serializable
enum class EnergyCarrier {
    ELECTRICITY,
    HEAT,
    METHANE,
    HYDROGEN,
    PETROLEUM_FUEL,
    IRON_POWDER,
}

/**
 * Which side of a carrier flow a series shows.
 *
 * `DELIVERY` is the signed net flow: positive is taken from the grid, negative is fed in.
 * `CONSUMPTION` and `PRODUCTION` are non-negative magnitudes.
 */
@Serializable
enum class Direction {
    DELIVERY,
    CONSUMPTION,
    PRODUCTION,
}

/**
 * The asset flow categories the engine tracks. Same literals as `OL_AssetFlowCategories`, matched
 * by name. Asset flow series carry no carrier and no direction.
 */
@Serializable
enum class AssetFlowCategory {
    fixedConsumptionElectric_kW,
    heatPumpElectricityConsumption_kW,
    airConditionersElectricPower_kW,
    evChargingPower_kW,
    V2GPower_kW,
    batteriesChargingPower_kW,
    batteriesDischargingPower_kW,
    electrolyserElectricityConsumption_kW,
    electricHobConsumption_kW,
    districtHeatDelivery_kW,
    pvProductionElectric_kW,
    windProductionElectric_kW,
    ptProductionHeat_kW,
    CHPProductionElectric_kW,
    hotWaterConsumption_kW,
    spaceHeating_kW,
    electricHeaterElectricityConsumption_kW,
    dieselGeneratorProductionElectric_kW,
    methaneGeneratorProductionElectric_kW,
    hydrogenFuelCellProductionElectric_kW,
    hydrogenForTransport_kW,
    petroleumFuelForTransport_kW,
}

@Serializable
data class LiveDataRequest(
    val scope: LiveDataScope,
    /** Required for every scope but [LiveDataScope.ENERGY_MODEL]. */
    val id: String? = null,
    /** Empty means no carrier series. */
    val directions: Set<Direction> = emptySet(),
    /** Null means every active carrier. */
    val energyCarriers: Set<EnergyCarrier>? = null,
    /** False means one summed series per direction. */
    val groupByEnergyCarrier: Boolean = false,
    /** Empty means no asset flow series. */
    val assetFlowCategories: Set<AssetFlowCategory> = emptySet(),
    /** False means one summed series. */
    val groupByAssetFlowCategory: Boolean = true,
    /** First point to return. Null means only the latest point, then new ticks. */
    val fromDateTime: Instant? = null,
) {
    fun toJsonString(): String = encodeDto(serializer())
}

@Serializable
data class LiveDataEvent(
    val scope: LiveDataScope,
    val id: String?,
    /** Time of the first value. */
    val timeStamp: Instant,
    /** Time between values. */
    val timeStep: Duration,
    val timeSeries: List<LiveTimeSeries>,
) {
    fun toJsonString(): String = encodeDto(serializer())
}

@Serializable
data class LiveTimeSeries(
    val values_kW: List<Double>,
    /** Null means summed over the selected carriers, or an asset flow series. */
    val energyCarrier: EnergyCarrier?,
    /** Null means an asset flow series. */
    val direction: Direction?,
    /** Null means a carrier series, or summed over the selected categories. */
    val assetFlowCategory: AssetFlowCategory?,
)
