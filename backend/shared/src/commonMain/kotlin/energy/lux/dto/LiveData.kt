package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Which part of the model a live-data stream encompasses.
 */
@JsExport
@Serializable
sealed interface LiveDataScope {
    /**
     * The whole area — the only scope without an id.
     *
     * A class rather than a `data object`: Kotlin/JS cannot export an object nested in an exported interface.
     */
    @Serializable
    @SerialName(MODEL)
    class Model : LiveDataScope {
        override fun equals(other: Any?): Boolean = other is Model
        override fun hashCode(): Int = MODEL.hashCode()
        override fun toString(): String = "Model"
    }

    @Serializable
    @SerialName(GC)
    data class GridConnectionScope(val gridConnectionId: String) : LiveDataScope

    @Serializable
    @SerialName(COOP)
    data class CoopScope(val coopId: String) : LiveDataScope

    @Serializable
    @SerialName(NODE)
    data class GridNodeScope(val gridNodeId: String) : LiveDataScope

    /**
     * Several connections added up, such as the connections of one building, without a group in the model.
     */
    @Serializable
    @SerialName(GCS)
    data class GridConnectionsScope(val gridConnectionIds: List<String>) : LiveDataScope

    companion object {
        const val MODEL = "model"
        const val GC = "gc"
        const val COOP = "coop"
        const val NODE = "node"
        const val GCS = "gcs"
    }
}

/** The energy carriers the engine tracks. Same literals as `OL_EnergyCarriers`. */
@JsExport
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
@JsExport
@Serializable
enum class Direction {
    DELIVERY,
    CONSUMPTION,
    PRODUCTION,
}

@JsExport
@Serializable
enum class AssetFlowSide {
    CONSUMPTION,
    PRODUCTION,
}

/**
 * The asset flow categories the engine tracks, with the side and the carrier of each flow. Same literals as
 * `OL_AssetFlowCategories`. Asset flow series can not be split by carrier and direction.
 */
@JsExport
@Serializable
enum class AssetFlowCategory(val side: AssetFlowSide, val carrier: EnergyCarrier) {
    fixedConsumptionElectric_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.ELECTRICITY),
    heatPumpElectricityConsumption_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.ELECTRICITY),
    airConditionersElectricPower_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.ELECTRICITY),
    evChargingPower_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.ELECTRICITY),
    V2GPower_kW(AssetFlowSide.PRODUCTION, EnergyCarrier.ELECTRICITY),
    batteriesChargingPower_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.ELECTRICITY),
    batteriesDischargingPower_kW(AssetFlowSide.PRODUCTION, EnergyCarrier.ELECTRICITY),
    electrolyserElectricityConsumption_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.ELECTRICITY),
    electricHobConsumption_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.ELECTRICITY),
    districtHeatDelivery_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.HEAT),
    pvProductionElectric_kW(AssetFlowSide.PRODUCTION, EnergyCarrier.ELECTRICITY),
    windProductionElectric_kW(AssetFlowSide.PRODUCTION, EnergyCarrier.ELECTRICITY),
    ptProductionHeat_kW(AssetFlowSide.PRODUCTION, EnergyCarrier.HEAT),
    CHPProductionElectric_kW(AssetFlowSide.PRODUCTION, EnergyCarrier.ELECTRICITY),
    hotWaterConsumption_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.HEAT),
    spaceHeating_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.HEAT),
    electricHeaterElectricityConsumption_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.ELECTRICITY),
    dieselGeneratorProductionElectric_kW(AssetFlowSide.PRODUCTION, EnergyCarrier.ELECTRICITY),
    methaneGeneratorProductionElectric_kW(AssetFlowSide.PRODUCTION, EnergyCarrier.ELECTRICITY),
    hydrogenFuelCellProductionElectric_kW(AssetFlowSide.PRODUCTION, EnergyCarrier.ELECTRICITY),
    hydrogenForTransport_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.HYDROGEN),
    petroleumFuelForTransport_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.PETROLEUM_FUEL),
}

