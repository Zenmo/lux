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
    /** Only for a group: each of its connections' own electricity, in these directions. */
    val gridConnectionDirections: Array<Direction>?
    val lookBackDuration: TemporalDuration?
}

/** Several connections added up, such as the connections of one building. */
@JsExport
fun createGridConnectionsLiveScope(gridConnectionIds: Array<String>): LiveDataScope =
    LiveDataScope.GridConnectionsScope(gridConnectionIds.toList())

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
        )
    } else {
        null
    }
    val assetFlowSeries = if (options.assetFlowCategories != null) {
        LiveDataRequest.AssetFlowSeries(
            assetFlowCategories = options.assetFlowCategories!!.toSet(),
            splitOrSum = options.assetFlowSplitOrSum ?: SplitOrSum.SPLIT,
        )
    } else {
        null
    }
    return LiveDataRequest(
        scope = options.scope ?: LiveDataScope.Model(),
        carrierSeries = carrierSeries,
        assetFlowSeries = assetFlowSeries,
        gridConnectionSeries = options.gridConnectionDirections?.let {
            LiveDataRequest.GridConnectionSeries(it.toSet())
        },
        lookBackDuration = options.lookBackDuration?.toKotlinDuration() ?: 7.days,
    )
}
