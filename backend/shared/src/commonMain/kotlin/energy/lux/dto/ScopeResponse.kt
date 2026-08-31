package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

/**
 * Response body of [energy.lux.endpoints.ScopeEndpoint] (`GET /scope`).
 *
 * Shape depends on `type=gc|node`; unused fields stay null.
 */
@JsExport
@Serializable
data class ScopeResponse(
    val id: String? = null,
    val scope: String? = null,
    val active: Boolean? = null,
    val type: String? = null,
    val isSliderGC: Boolean? = null,
    val energyLabel: String? = null,
    val eigenOprit: Boolean? = null,
    val buildYear: Int? = null,
    val detailed: Boolean? = null,
    val vehicleCount: Int? = null,
    val evCount: Int? = null,
    val parentId: String? = null,
    val carrier: String? = null,
    val capacity_kW: Double? = null,
    val import_MWh: Double? = null,
    val export_MWh: Double? = null,
    val excessImport_MWh: Double? = null,
    val excessExport_MWh: Double? = null,
    val peakLoad_kW: Double? = null,
    val peakFeedin_kW: Double? = null,
    val originalCapacity_kW: Double? = null,
    val kpis: ScopeKpisDto? = null,
    val sankey: SankeyDto? = null,
    val summerWeek: WeekSliceDto? = null,
    val winterWeek: WeekSliceDto? = null,
    val netLoad: NetLoadDto? = null,
    val costs: ModelCostsDto? = null,
    val assetFlows: List<AssetFlowDto>? = null,
    val periods: NodePeriodsDto? = null,
    val gridConnectionIds: List<String>? = null,
    val childNodeIds: List<String>? = null,
) {
    fun toJsonString(): String = encodeDto(serializer())
}
