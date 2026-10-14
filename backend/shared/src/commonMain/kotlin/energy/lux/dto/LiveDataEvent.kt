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
 * What a [LiveTimeSeries] shows. Sealed so every series is either an asset flow or a carrier flow —
 * never both, never neither.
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
}