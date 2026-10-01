package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

/**
 * Response body of [energy.lux.endpoints.ResultsEndpoint] (`GET /results`).
 */
@JsExport
@Serializable
data class ResultsResponse(
    val scenarioUUID: String? = null,
    val engineVersion: String? = null,
    val timeParameters: TimeParametersDto? = null,
    val kpis: ResultsKpisDto? = null,
    val yearBalance_kW: List<Double>? = null,
    val yearBalanceDaily_kW: List<Double>? = null,
    val summerWeek: WeekSliceDto? = null,
    val winterWeek: WeekSliceDto? = null,
    val sankey: SankeyDto? = null,
    val netLoad: NetLoadDto? = null,
    val batteries: BatteriesDto? = null,
    val co2: Co2Dto? = null,
    val costs: ModelCostsDto? = null,
    val assetFlows: List<AssetFlowDto> = emptyList(),
    val carrierBalances: List<CarrierBalanceDto> = emptyList(),
    val gto: GtoDto? = null,
    val gelijktijdigheid: GelijktijdigheidDto? = null,
    val gridConnections: List<ResultsGridConnectionDto> = emptyList(),
    val gridNodes: List<ResultsGridNodeDto> = emptyList(),
) {
    /** JS interop */
    val gridConnectionsArray get() = gridConnections.toTypedArray()

    /** JS interop */
    val gridNodesArray get() = gridNodes.toTypedArray()

    /** JS interop */
    val assetFlowsArray get() = assetFlows.toTypedArray()

    /** JS interop */
    val carrierBalancesArray get() = carrierBalances.toTypedArray()

    fun toJsonString(): String = encodeDto(serializer())
}

@JsExport
@Serializable
data class ResultsKpisDto(
    val totalEnergyProduced_MWh: Double? = null,
    val totalEnergyConsumed_MWh: Double? = null,
    val totalEnergyImport_MWh: Double? = null,
    val totalEnergyExport_MWh: Double? = null,
    val totalEnergyCurtailed_MWh: Double? = null,
    val totalElectricityProduced_MWh: Double? = null,
    val totalElectricityConsumed_MWh: Double? = null,
    val totalElectricitySelfConsumed_MWh: Double? = null,
    val individualSelfConsumption_fr: Double? = null,
    val collectiveSelfConsumption_fr: Double? = null,
    val individualSelfSufficiency_fr: Double? = null,
    val totalEnergySelfConsumed_MWh: Double? = null,
    val modelSelfConsumption_fr: Double? = null,
    val modelSelfSufficiency_fr: Double? = null,
    val batteryStoredEnergyDelta_MWh: Double? = null,
    val energyBalanceClosure_MWh: Double? = null,
)

@JsExport
@Serializable
data class ResultsGridConnectionDto(
    val id: String? = null,
    val scope: String? = null,
    val active: Boolean? = null,
    val type: String? = null,
    val energyLabel: String? = null,
    val eigenOprit: Boolean? = null,
    val buildYear: Int? = null,
    val detailed: Boolean? = null,
    val vehicleCount: Int? = null,
    val evCount: Int? = null,
    val produced_MWh: Double? = null,
    val consumed_MWh: Double? = null,
    val import_MWh: Double? = null,
    val export_MWh: Double? = null,
    val peakDelivery_kW: Double? = null,
    val peakFeedin_kW: Double? = null,
)

@JsExport
@Serializable
data class ResultsGridNodeDto(
    val id: String? = null,
    val parentId: String? = null,
    val type: String? = null,
    val carrier: String? = null,
    val capacity_kW: Double? = null,
    val import_MWh: Double? = null,
    val export_MWh: Double? = null,
    val excessImport_MWh: Double? = null,
    val excessExport_MWh: Double? = null,
    val peakLoad_kW: Double? = null,
    val peakFeedin_kW: Double? = null,
)
