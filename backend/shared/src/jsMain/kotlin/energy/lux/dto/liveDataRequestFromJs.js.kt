package energy.lux.dto

import js.temporal.Duration as TemporalDuration
import kotlin.js.JsExport
import kotlin.time.Duration.Companion.days

@JsExport
fun createLiveSpeedRequest(simulationTimePerSecond: TemporalDuration): LiveSpeedRequest =
    LiveSpeedRequest(simulationTimePerSecond = simulationTimePerSecond.toKotlinDuration())

/**
 * Options for [createLiveDataRequest]. Arrays and `Temporal.Duration` cross the JS boundary directly,
 * whereas Kotlin's `Set` and `Duration` value class do not.
 */
@JsExport
external interface LiveDataRequestOptions {
    val scope: LiveDataScope?
    val directions: Array<Direction>?
    val energyCarriers: Array<EnergyCarrier>?
    val splitOrSum: SplitOrSum?
    val assetFlowCategories: Array<AssetFlowCategory>?
    val assetFlowSplitOrSum: SplitOrSum?
    val energyTotals: Array<EnergyTotal>?
    /** Each connection of a group apart, for every kind of series asked for. */
    val perGridConnection: Boolean?
    val lookBackDuration: TemporalDuration?
}

/**
 * Build a [LiveDataRequest] from plain JavaScript options.
 */
@JsExport
fun createLiveDataRequest(options: LiveDataRequestOptions): LiveDataRequest {
    val carrierSeries = if (options.directions != null || options.energyCarriers != null) {
        LiveDataRequest.CarrierSeries(
            directions = options.directions?.toSet() ?: Direction.entries.toSet(),
            energyCarriers = options.energyCarriers?.toSet() ?: EnergyCarrier.entries.toSet(),
            splitOrSum = options.splitOrSum ?: SplitOrSum.SPLIT,
            perGridConnection = options.perGridConnection ?: false,
        )
    } else {
        null
    }
    val assetFlowSeries = if (options.assetFlowCategories != null) {
        LiveDataRequest.AssetFlowSeries(
            assetFlowCategories = options.assetFlowCategories!!.toSet(),
            splitOrSum = options.assetFlowSplitOrSum ?: SplitOrSum.SPLIT,
            perGridConnection = options.perGridConnection ?: false,
        )
    } else {
        null
    }
    val energySeries = options.energyTotals?.let {
        LiveDataRequest.EnergySeries(energyTotals = it.toSet(), perGridConnection = options.perGridConnection ?: false)
    }
    return LiveDataRequest(
        scope = options.scope ?: LiveDataScope.Model(),
        carrierSeries = carrierSeries,
        assetFlowSeries = assetFlowSeries,
        energySeries = energySeries,
        lookBackDuration = options.lookBackDuration?.toKotlinDuration() ?: 7.days,
    )
}
