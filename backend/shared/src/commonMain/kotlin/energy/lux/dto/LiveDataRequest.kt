package energy.lux.dto

import kotlin.js.JsExport
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlinx.serialization.Serializable

/**
 * A request for a live-data stream (`QUERY /live/data`, body a [LiveDataRequest]).
 *
 * [Series] selects which series the stream carries: carrier flows, asset flows, or both. A request
 * with both asks for one merged stream.
 */
@JsExport
@Serializable
data class LiveDataRequest(
    val scope: LiveDataScope,
    /** Currently add types for weather and prices */
    val carrierSeries: LiveDataRequest.CarrierSeries? = null,
    val assetFlowSeries: LiveDataRequest.AssetFlowSeries? = null,
    val solarIntensity: Boolean = false,
    /** How far back before the current model time the first event starts. */
    val lookBackDuration: Duration = 7.days,
) {
    init {
        if (carrierSeries == null && assetFlowSeries == null) {
            throw IllegalArgumentException(
                "At least one of LiveDataRequest::carrierSeries or LiveDataRequest::assetFlowSeries is required"
            )
        }
        if (carrierSeries?.perGridConnection == true && scope !is LiveDataScope.CoopScope && scope !is LiveDataScope.GridConnectionsScope) {
            throw IllegalArgumentException("CarrierSeries::perGridConnection needs a group scope, not $scope")
        }
    }
    /** The carrier flows the engine tracks: one series per direction and, split, per carrier. */
    @Serializable
    data class CarrierSeries(
        val directions: Set<Direction> = Direction.entries.toSet(),
        val energyCarriers: Set<EnergyCarrier> = EnergyCarrier.entries.toSet(),
        val splitOrSum: SplitOrSum = SplitOrSum.SPLIT,
        val perGridConnection: Boolean = false,
    )

    /** The asset flows the engine tracks: one series per category, or summed. */
    @Serializable
    data class AssetFlowSeries(
        val assetFlowCategories: Set<AssetFlowCategory> = AssetFlowCategory.entries.toSet(),
        val splitOrSum: SplitOrSum = SplitOrSum.SPLIT,
    )

    fun toJsonString(): String = encodeDto(serializer())
}

/**
 * One series or a sum of them, per kind of flow.
 */
@JsExport
@Serializable
enum class SplitOrSum {
    SPLIT,
    SUM,
}