package energy.lux.dto

import kotlin.js.JsExport
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlinx.serialization.Serializable

/**
 * A request for a live-data stream (`QUERY /live/data`, body a [LiveDataRequest]).
 *
 * [Series] selects which series the stream carries: carrier flows, asset flows, the energy of every carrier
 * together, or any mix of them. A request with more than one asks for one merged stream.
 */
@JsExport
@Serializable
data class LiveDataRequest(
    val scope: LiveDataScope,
    /** Currently add types for weather and prices */
    val carrierSeries: LiveDataRequest.CarrierSeries? = null,
    val assetFlowSeries: LiveDataRequest.AssetFlowSeries? = null,
    val energySeries: LiveDataRequest.EnergySeries? = null,
    /** How far back before the current model time the first event starts. */
    val lookBackDuration: Duration = 7.days,
) {
    init {
        if (carrierSeries == null && assetFlowSeries == null && energySeries == null) {
            throw IllegalArgumentException(
                "At least one of LiveDataRequest::carrierSeries, LiveDataRequest::assetFlowSeries or " +
                    "LiveDataRequest::energySeries is required"
            )
        }
        if (carrierSeries?.perGridConnection == true && scope !is LiveDataScope.CoopScope) {
            throw IllegalArgumentException("CarrierSeries::perGridConnection needs a group scope, not $scope")
        }
        if (assetFlowSeries?.perGridConnection == true && scope !is LiveDataScope.CoopScope) {
            throw IllegalArgumentException("AssetFlowSeries::perGridConnection needs a group scope, not $scope")
        }
        if (energySeries?.perGridConnection == true && scope !is LiveDataScope.CoopScope) {
            throw IllegalArgumentException("EnergySeries::perGridConnection needs a group scope, not $scope")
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

    /**
     * The energy of every carrier together: one series per [EnergyTotal], or with [perGridConnection] one per
     * [EnergyTotal] for each connection of the group.
     */
    @Serializable
    data class EnergySeries(
        val energyTotals: Set<EnergyTotal> = EnergyTotal.entries.toSet(),
        val perGridConnection: Boolean = false,
    )

    /**
     * The asset flows the engine tracks: one series per category, or summed. With [perGridConnection], each
     * connection of the group sends its own categories summed per side instead, whatever [splitOrSum] says.
     */
    @Serializable
    data class AssetFlowSeries(
        val assetFlowCategories: Set<AssetFlowCategory> = AssetFlowCategory.entries.toSet(),
        val splitOrSum: SplitOrSum = SplitOrSum.SPLIT,
        val perGridConnection: Boolean = false,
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