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

    companion object {
        const val MODEL = "model"
        const val GC = "gc"
        const val COOP = "coop"
        const val NODE = "node"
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

/**
 * The asset flow categories the engine tracks. Same literals as `OL_AssetFlowCategories`.
 * Asset flow series can not be split by carrier and direction.
 */
@JsExport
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

