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
    val startYear: Int? = null,
)

@JsExport
@Serializable
data class SankeyDto(
    val flows: List<SankeyFlow> = emptyList(),
)

@JsExport
@Serializable
data class LoadDurationCurveDto(
    val period: LoadDurationCurvePeriod,
    val kW: List<Double>? = null,
    val hours: Double? = null,
    val time_h: List<Double>? = null,
    val peakDelivery_kW: Double? = null,
    val peakFeedin_kW: Double? = null,
)

@JsExport
@Serializable
data class LoadDurationCurveChartDto(
    val periodGrouped: LoadDurationCurvePeriodGrouped,
    val curves: List<LoadDurationCurveDto> = emptyList(),
    val peakDelivery_kW: Double? = null,
    val peakFeedin_kW: Double? = null,
    val deliveryLimitUsed_pct: Double? = null,
    val feedinLimitUsed_pct: Double? = null,
    val overDeliveryLimit_h: Double? = null,
    val overFeedinLimit_h: Double? = null,
    val axisEnd_h: Double? = null,
)

@JsExport
@Serializable
data class NetLoadGrowthPotentialDto(
    val loadDurationCurveCharts: List<LoadDurationCurveChartDto> = emptyList(),
    val contractedDeliveryCapacity_kW: Double? = null,
    val contractedFeedinCapacity_kW: Double? = null,
    val deliveryCapacityKnown: Boolean? = null,
    val feedinCapacityKnown: Boolean? = null,
    val peakDelivery_kW: Double? = null,
    val peakFeedin_kW: Double? = null,
    val growthFactor_fr: Double? = null,
    val requiredBatteryCapacity_kWh: Double? = null,
)

@JsExport
@Serializable
data class Co2CarrierDto(
    val carrier: String? = null,
    val monthly_kg: List<Double>? = null,
    val total_kg: Double? = null,
    val share_pct: Double? = null,
)

@JsExport
@Serializable
data class Co2Dto(
    val carriers: List<Co2CarrierDto> = emptyList(),
    val monthly_kg: List<Double>? = null,
    val total_kg: Double? = null,
)

@JsExport
@Serializable
data class TotalCostsDto(
    val energy_eurpyr: Double? = null,
    val connection_eurpyr: Double? = null,
    val capexMaintenance_eurpyr: Double? = null,
    val total_eurpyr: Double? = null,
    val savingOnEnergyAndConnection_eurpyr: Double? = null,
    val addedInvestment_eur: Double? = null,
    val addedMaintenancePerYear_eurpyr: Double? = null,
    val energyVat_eurpyr: Double? = null,
    val capexMaintenanceVat_eurpyr: Double? = null,
    val connectionVat_eurpyr: Double? = null,
)

@JsExport
@Serializable
data class ModelCostsDto(
    val tariffsAvailable: Boolean? = null,
    val currentSituation: CurrentSituation? = null,
    val energy: EnergyCosts? = null,
    val capexMaintenance: CapexMaintenance? = null,
    val connection: ConnectionCosts? = null,
    val total: TotalCostsDto? = null,
    val connectionGto: ConnectionCosts? = null,
    val totalGto: TotalCostsDto? = null,
    val totalOverTime: Array<TotalCostsOverTime>? = null,
)
