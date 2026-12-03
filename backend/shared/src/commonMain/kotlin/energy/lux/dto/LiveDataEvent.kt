package energy.lux.dto

import kotlin.js.JsExport
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One live-data event: the points since the previous event, per series.
 */
@JsExport
@Serializable
data class LiveDataEvent(
    val scope: LiveDataScope,
    /** Time of the first value. */
    val timeStamp: Instant,
    /** Time between values. */
    val timeStep: Duration,
    val timeSeries: List<LiveTimeSeries>,
) {
    /** JS interop */
    val timeSeriesArray: Array<LiveTimeSeries> get() = timeSeries.toTypedArray()

    /**
     * The series of one side added up per point. Asset flows count on the side of their category, carrier and
     * connection series by their direction, and net series on neither side. Import is drawn in the upper stack
     * as consumption is, and export in the lower one as production is, so they count on those sides.
     */
    fun sideTotal_kW(side: AssetFlowSide): Array<Double> {
        val total_kW = DoubleArray(timeSeries.maxOfOrNull { it.values_kW.size } ?: 0)
        for (series in timeSeries) {
            if (series.meta.side() == side) {
                series.values_kW.forEachIndexed { i, value_kW -> total_kW[i] += value_kW }
            }
        }
        return total_kW.toTypedArray()
    }

    fun toJsonString(): String = encodeDto(serializer())
}

@JsExport
@Serializable
data class LiveTimeSeries(
    val values_kW: List<Double>,
    val meta: TimeSeriesMeta,
) {
    /** JS interop */
    val valuesKwArray: Array<Double> get() = values_kW.toTypedArray()
}

/**
 * What a [LiveTimeSeries] shows. Sealed so every series is an asset flow, a carrier flow, the energy of every
 * carrier together, or one connection's part of a group in one of those — always exactly one of them.
 */
@JsExport
@Serializable
sealed interface TimeSeriesMeta {
    @Serializable
    @SerialName("assetFlow")
    data class AssetFlowMeta(val assetFlowCategories: List<AssetFlowCategory>) : TimeSeriesMeta {
        init {
            require(assetFlowCategories.isNotEmpty()) { "assetFlowCategories requires at least one category" }
        }

        /** JS interop */
        val assetFlowCategoriesArray: Array<AssetFlowCategory> get() = assetFlowCategories.toTypedArray()
    }

    @Serializable
    @SerialName("carrier")
    data class CarrierMeta(val direction: Direction, val energyCarriers: List<EnergyCarrier>) : TimeSeriesMeta {
        init {
            require(energyCarriers.isNotEmpty()) { "energyCarriers requires at least one carrier" }
        }

        /** JS interop */
        val energyCarriersArray: Array<EnergyCarrier> get() = energyCarriers.toTypedArray()
    }

    /** One connection of a group: its own flow of [energyCarriers] in [direction]. */
    @Serializable
    @SerialName("gridConnection")
    data class GridConnectionMeta(
        val gridConnectionId: String,
        val name: String,
        val direction: Direction,
        val energyCarriers: List<EnergyCarrier>,
    ) : TimeSeriesMeta {
        init {
            require(energyCarriers.isNotEmpty()) { "energyCarriers requires at least one carrier" }
        }

        /** JS interop */
        val energyCarriersArray: Array<EnergyCarrier> get() = energyCarriers.toTypedArray()
    }

    /** The energy of every carrier together: final consumption or primary production. */
    @Serializable
    @SerialName("energy")
    data class EnergyMeta(val energyTotal: EnergyTotal) : TimeSeriesMeta

    /** One connection of a group: its own flows of [assetFlowCategories] summed, all on one side. */
    @Serializable
    @SerialName("gridConnectionAssetFlow")
    data class GridConnectionAssetFlowMeta(
        val gridConnectionId: String,
        val name: String,
        val assetFlowCategories: List<AssetFlowCategory>,
    ) : TimeSeriesMeta {
        init {
            require(assetFlowCategories.isNotEmpty()) { "assetFlowCategories requires at least one category" }
        }

        /** JS interop */
        val assetFlowCategoriesArray: Array<AssetFlowCategory> get() = assetFlowCategories.toTypedArray()

        /** The side its categories stand on. */
        val side: AssetFlowSide get() = assetFlowCategories.first().side
    }

    /** One connection of a group: its own final energy consumption or primary energy production. */
    @Serializable
    @SerialName("gridConnectionEnergy")
    data class GridConnectionEnergyMeta(
        val gridConnectionId: String,
        val name: String,
        val energyTotal: EnergyTotal,
    ) : TimeSeriesMeta
}

private fun TimeSeriesMeta.side(): AssetFlowSide? =
    when (this) {
        is TimeSeriesMeta.AssetFlowMeta -> assetFlowCategories.map { it.side }.distinct().singleOrNull()
        is TimeSeriesMeta.CarrierMeta -> direction.side()
        is TimeSeriesMeta.GridConnectionMeta -> direction.side()
        is TimeSeriesMeta.EnergyMeta -> energyTotal.side
        is TimeSeriesMeta.GridConnectionAssetFlowMeta -> side
        is TimeSeriesMeta.GridConnectionEnergyMeta -> energyTotal.side
    }

private fun Direction.side(): AssetFlowSide? =
    when (this) {
        Direction.CONSUMPTION, Direction.IMPORT -> AssetFlowSide.CONSUMPTION
        Direction.PRODUCTION, Direction.EXPORT -> AssetFlowSide.PRODUCTION
        Direction.NET_LOAD -> null
    }
