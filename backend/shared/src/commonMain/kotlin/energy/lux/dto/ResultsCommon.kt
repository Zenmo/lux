package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

@JsExport
@Serializable
data class TimeParametersDto(
    val timeStep_h: Double? = null,
    val runStartTime_h: Double? = null,
    val runEndTime_h: Double? = null,
    val steps: Int? = null,
    /**
     * The calendar year the run starts in (`J_TimeParameters.startYear`). Null on a payload that predates
     * this field.
     *
     * The charts never needed it — they count in a flat 8760 h year — but the Excel export writes real
     * ISO-8601 timestamps in its `Datum` column, and without the year there is no date to write.
     */
    val startYear: Int? = null,
)

@JsExport
@Serializable
data class WeekFlowDto(
    val category: String? = null,
    val series_kW: List<Double>? = null,
)

@JsExport
@Serializable
data class WeekSliceDto(
    val production_kW: List<Double>? = null,
    val consumption_kW: List<Double>? = null,
    val flows: List<WeekFlowDto> = emptyList(),
)

@JsExport
@Serializable
data class SankeyDto(
    val selfConsumed_MWh: Double? = null,
    val importElectricity_MWh: Double? = null,
    val importMethane_MWh: Double? = null,
    val importPetroleum_MWh: Double? = null,
    val importHeat_MWh: Double? = null,
    val importHydrogen_MWh: Double? = null,
    val exportElectricity_MWh: Double? = null,
    val exportHydrogen_MWh: Double? = null,
)

@JsExport
@Serializable
data class LoadCurveDto(
    val kW: List<Double>? = null,
    val hours: Double? = null,
)

@JsExport
@Serializable
data class NetLoadDto(
    val total: LoadCurveDto? = null,
    val summer: LoadCurveDto? = null,
    val winter: LoadCurveDto? = null,
    val daytime: LoadCurveDto? = null,
    val nighttime: LoadCurveDto? = null,
    val weekday: LoadCurveDto? = null,
    val weekend: LoadCurveDto? = null,
    val contractedDeliveryCapacity_kW: Double? = null,
    val contractedFeedinCapacity_kW: Double? = null,
    val deliveryCapacityKnown: Boolean? = null,
    val feedinCapacityKnown: Boolean? = null,
    val peakDelivery_kW: Double? = null,
    val peakFeedin_kW: Double? = null,
    val growthFactor_fr: Double? = null,
    val requiredBatteryCapacity_kWh: Double? = null,
    val capacity_kW: Double? = null,
)

@JsExport
@Serializable
data class BatteryWeekDto(
    val label: String? = null,
    val weekStart_h: Double? = null,
    val soc_fr: List<Double>? = null,
    val balance_kW: List<Double>? = null,
    val deliveryCapacity_kW: List<Double>? = null,
    val feedinCapacity_kW: List<Double>? = null,
)

@JsExport
@Serializable
data class BatteriesDto(
    val capacity_MWh: Double? = null,
    val cyclesTotal: Double? = null,
    val cyclesSummerWeek: Double? = null,
    val cyclesWinterWeek: Double? = null,
    val lifetime_yr: Double? = null,
    val socYear_fr: List<Double>? = null,
    val socResolution_h: Double? = null,
    val summerWeek: BatteryWeekDto? = null,
    val winterWeek: BatteryWeekDto? = null,
)

@JsExport
@Serializable
data class Co2CarrierDto(
    val carrier: String? = null,
    val monthly_kg: List<Double>? = null,
    val total_kg: Double? = null,
)

@JsExport
@Serializable
data class Co2Dto(
    val carriers: List<Co2CarrierDto> = emptyList(),
)

@JsExport
@Serializable
data class EnergyCostCarrierDto(
    val carrier: String? = null,
    val monthlyImport_eur: List<Double>? = null,
    val monthlyExport_eur: List<Double>? = null,
    val totalImport_eur: Double? = null,
    val totalExport_eur: Double? = null,
)

@JsExport
@Serializable
data class EnergyCostsDto(
    val carriers: List<EnergyCostCarrierDto> = emptyList(),
)

@JsExport
@Serializable
data class CapexOpexAssetDto(
    val asset: String? = null,
    val count: Double? = null,
    val capacity_kW: Double? = null,
    val lifetime_yr: Double? = null,
    val capex_eurpyr: Double? = null,
    val opex_eurpyr: Double? = null,
)

@JsExport
@Serializable
data class CapexOpexDto(
    val assets: List<CapexOpexAssetDto> = emptyList(),
)

@JsExport
@Serializable
data class ConnectionCostsDto(
    val physical_eurpyr: Double? = null,
    val contract_eurpyr: Double? = null,
    val transport_eur: Double? = null,
    val peak_eur: Double? = null,
    val total_eur: Double? = null,
    val monthlyPhysical_eur: Double? = null,
    val monthlyContract_eur: Double? = null,
    val monthlyTransport_eur: List<Double>? = null,
    val monthlyPeak_eur: List<Double>? = null,
)

@JsExport
@Serializable
data class TotalCostsDto(
    val energy_eurpyr: Double? = null,
    val connection_eurpyr: Double? = null,
    val capexOpex_eurpyr: Double? = null,
    val total_eurpyr: Double? = null,
)

@JsExport
@Serializable
data class ModelCostsDto(
    val tariffsAvailable: Boolean? = null,
    val energy: EnergyCostsDto? = null,
    val capexOpex: CapexOpexDto? = null,
    val connection: ConnectionCostsDto? = null,
    val total: TotalCostsDto? = null,
)

@JsExport
@Serializable
data class AssetFlowDto(
    val category: String? = null,
    val integral_MWh: Double? = null,
    val series_kW: List<Double>? = null,
    val resolution_h: Double? = null,
    val full: Boolean? = null,
)

/**
 * One energy carrier's total balance over the run (`am_totalBalanceAccumulators_kW`), as a year series.
 *
 * ELECTRICITY is also carried on its own as [ResultsResponse.yearBalance_kW], which every chart reads; this
 * block exists because the Excel export offers a column per carrier the way the AnyLogic export did, and
 * electricity was the only carrier whose time series ever reached the browser.
 */
@JsExport
@Serializable
data class CarrierBalanceDto(
    val carrier: String? = null,
    val series_kW: List<Double>? = null,
    val resolution_h: Double? = null,
)

@JsExport
@Serializable
data class GtoDto(
    val hasOriginalRun: Boolean? = null,
    val scope: String? = null,
    val gtoDelivery_kW: Double? = null,
    val gtoFeedin_kW: Double? = null,
    val memberCount: Int? = null,
    val peakIndividualDelivery_kW: Double? = null,
    val peakIndividualFeedin_kW: Double? = null,
    val peakCollectiveDelivery_kW: Double? = null,
    val peakCollectiveFeedin_kW: Double? = null,
    val contractedDelivery_kW: Double? = null,
    val contractedFeedin_kW: Double? = null,
)

@JsExport
@Serializable
data class GelijktijdigheidDto(
    val productionTotal_MWh: Double? = null,
    val import_MWh: Double? = null,
    val export_MWh: Double? = null,
    val totalCustomerDelivery_MWh: Double? = null,
    val batteryPresent: Boolean? = null,
)

@JsExport
@Serializable
data class ScopeKpisDto(
    val produced_MWh: Double? = null,
    val consumed_MWh: Double? = null,
    val import_MWh: Double? = null,
    val export_MWh: Double? = null,
    val peakDelivery_kW: Double? = null,
    val peakFeedin_kW: Double? = null,
    val selfConsumed_MWh: Double? = null,
    val curtailed_MWh: Double? = null,
)

@JsExport
@Serializable
data class NodePeriodDto(
    val import_MWh: Double? = null,
    val export_MWh: Double? = null,
    val excessImport_MWh: Double? = null,
    val excessExport_MWh: Double? = null,
)

@JsExport
@Serializable
data class NodePeriodsDto(
    val summerWeek: NodePeriodDto? = null,
    val winterWeek: NodePeriodDto? = null,
    val daytime: NodePeriodDto? = null,
    val nighttime: NodePeriodDto? = null,
    val weekday: NodePeriodDto? = null,
    val weekend: NodePeriodDto? = null,
)
