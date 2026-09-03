package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.Serializable

/**
 * THE WIRE CONTRACT OF THE RESULTS COLUMN.
 *
 * Everything the redesigned right-hand results panel draws, for one dataset, as of the last rapid run —
 * served by `GET /results-data` and read by `LuxClient.fetchResultsData`. Living in `shared` means the JVM
 * server and the JS frontend agree on the shape by construction; the legacy `GET /results` payload
 * (hand-built LinkedHashMaps in `RapidRunSerializer.toUiMap`) had no such guard.
 *
 * The field NAMES are deliberately identical to that legacy payload. Two reasons: the mapper that feeds this
 * reads `toUiMap`, so the physics extraction keeps ONE source of truth; and the app's offline mode — the
 * static `public/data/<dataset>.json` snapshots, read when no engine is running — stays readable by the same
 * component without a second shape.
 *
 * Series are `Array<Double>`, NOT `DoubleArray`: Kotlin/JS compiles `DoubleArray` to a `Float64Array`, whose
 * `.map()` coerces its result back to a float — and the chart builders map series to `[x, y]` pairs, which
 * would come out as NaN. `Array<Double>` is a plain JS array of numbers, which is what the builders expect.
 *
 * Every optional field has a default, so a payload from an engine that does not serialize a block yet (or a
 * snapshot predating one) decodes instead of throwing.
 */
@JsExport
@Serializable
data class ResultsData(
    /** WHICH scope these numbers describe — the whole area, one connection, or one building total. */
    val scope: ResultsScope = ResultsScope(),
    /** The session's scenario NAME ("Huidige situatie", "Custom", …) — not the decorated `scenarioLabel()`. */
    val scenario: String = "",
    val engineVersion: String = "",
    val timeParameters: ResultsTimeParameters = ResultsTimeParameters(),
    val kpis: ResultsKpis = ResultsKpis(),
    /** The full-year net ELECTRICITY balance, one sample per time step (+ = offtake, − = feed-in). */
    val yearBalance_kW: Array<Double> = emptyArray(),
    val summerWeek: WeekSlice = WeekSlice(),
    val winterWeek: WeekSlice = WeekSlice(),
    val sankey: SankeyTotals = SankeyTotals(),
    val netLoad: NetLoad = NetLoad(),
    val batteries: Batteries? = null,
    val co2: Co2Totals? = null,
    val costs: Costs? = null,
    val assetFlows: Array<AssetFlow> = emptyArray(),
    val gto: GtoTotals? = null,
    val gelijktijdigheid: SimultaneityTotals? = null,
    /** One row per grid connection — the panel's CSV export and its "is this id ours?" test. Area scope only. */
    val gridConnections: Array<GridConnectionSummary> = emptyArray(),
    /**
     * Each member's OWN week slices, so the profile charts can be split per connection. COOP scope only;
     * empty everywhere else, which is also what makes the results column's split toggle appear or not.
     */
    val members: Array<MemberSlices> = emptyArray(),
)

/**
 * One coop member's contribution, as the two week slices the profile charts draw.
 *
 * The members of a coop sum to that coop's own [ResultsData.summerWeek] / [ResultsData.winterWeek] by
 * construction: both come from the same per-connection accumulators, read once by
 * `RapidRunSerializer.memberSlices`. So the stacked view and the aggregate view are the same numbers, drawn
 * two ways — not a second calculation that could drift from the first.
 *
 * Only the WEEK slices are carried, not the year balance. See `RapidRunSerializer.memberSlices` for why.
 */
@JsExport
@Serializable
data class MemberSlices(
    val id: String = "",
    /** What the legend prints: owner name, else address, else the id. Never blank. */
    val label: String = "",
    val summerWeek: WeekSlice = WeekSlice(),
    val winterWeek: WeekSlice = WeekSlice(),
)

/**
 * The scope a [ResultsData] describes.
 *
 * The results column draws the same charts for the whole area, for one grid connection and for a building
 * total, because those three differ only in which `J_RapidRunData` the engine reads. A grid node is the
 * fourth, and the one that is not like the others: it has no `J_RapidRunData` at all, so of the blocks below
 * it fills only the two its own metering can answer. This block is how the payload says which of the four it
 * is — and, in [notApplicable], which blocks that scope structurally cannot produce, so the column can
 * strike those charts through instead of showing an empty picture.
 *
 * [notApplicable] names fields of [ResultsData], not charts: the server describes its own payload and the
 * frontend registry maps chart to field. A block being absent is NOT the same statement — `batteries` is null
 * for a scenario with no batteries at every scope, and that is a real, drawable "no batteries here" answer.
 */
@JsExport
@Serializable
data class ResultsScope(
    /**
     * `model` = the whole area, `gc` = one grid connection, `coop` = a building total over several,
     * `node` = one transformer/station.
     */
    val kind: String = MODEL,
    /** The connection id, the building (pand) id a coop was built over, or the node id. Null at area scope. */
    val id: String? = null,
    /** What the column's header prints — an address where the engine has one, else the id. */
    val label: String = "",
    /** The connections a coop aggregates. Empty at area scope; the single id at connection scope. */
    val memberIds: Array<String> = emptyArray(),
    /** Fields of [ResultsData] this scope cannot produce. See the class note. */
    val notApplicable: Array<String> = emptyArray(),
    /**
     * NODE scope: the grid-node type CODE — `LVLV`, `MVLV`, `MVMV`, `HVMV`, `HVHV` or `HT`. Null at every
     * other scope.
     *
     * A code and not a name on purpose: the Dutch and English words for these ("MS/LS-transformator",
     * "MV/LV transformer") are rows of the frontend's own string table, and a server that emitted UI text
     * would be a second place they could be changed.
     */
    val nodeType: String? = null,
    /**
     * The energy carrier this scope meters, when it meters exactly ONE — a grid node, which is either an
     * electricity node or a heat node. Null at every scope that spans carriers, which is every other one.
     *
     * The results column reads this as the carrier it may not offer a choice about: at node scope the
     * carrier is not a reading of the data, it is a property of the thing being read.
     */
    val carrier: String? = null,
) {
    companion object {
        const val MODEL = "model"
        const val GC = "gc"
        const val COOP = "coop"
        const val NODE = "node"
    }
}

@JsExport
@Serializable
data class ResultsTimeParameters(
    val timeStep_h: Double = 0.25,
    val runStartTime_h: Double = 0.0,
    val runEndTime_h: Double = 0.0,
    val steps: Int = 0,
)

/** The model-scope headline numbers (`f_calculateKPIs`). Null where the engine produced a non-finite value. */
@JsExport
@Serializable
data class ResultsKpis(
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

/** A typical-week slice: paired production/consumption ELECTRICITY series (168 h). */
@JsExport
@Serializable
data class WeekSlice(
    val production_kW: Array<Double>? = null,
    val consumption_kW: Array<Double>? = null,
    /**
     * The same week broken down PER DEVICE — the week counterpart of [AssetFlow.series_kW]. Read from the
     * engine's own week accumulators, which are always 0.25 h over 168 h (672 samples) whatever
     * `storeTotalAssetFlows` says, so unlike the year profile these need no resolution or zoom gate.
     *
     * Empty on a payload that predates this block AND on the static offline snapshot, which carries no asset
     * flows at all — which is why the week charts check it before choosing the stacked drawing.
     */
    val flows: Array<WeekFlow> = emptyArray(),
)

/** One device's contribution across a week slice. */
@JsExport
@Serializable
data class WeekFlow(
    val category: String = "",
    val series_kW: Array<Double> = emptyArray(),
)

/** ChartSankey — the whole-area flow aggregates, in MWh. */
@JsExport
@Serializable
data class SankeyTotals(
    val selfConsumed_MWh: Double? = null,
    val importElectricity_MWh: Double? = null,
    val importMethane_MWh: Double? = null,
    val importPetroleum_MWh: Double? = null,
    val importHeat_MWh: Double? = null,
    val importHydrogen_MWh: Double? = null,
    val exportElectricity_MWh: Double? = null,
    val exportHydrogen_MWh: Double? = null,
)

/** One load-duration curve: sorted kW samples plus the hour extent they span. */
@JsExport
@Serializable
data class DurationCurve(
    val kW: Array<Double>? = null,
    val hours: Double = 0.0,
)

/** ChartNetbelasting — the seven duration curves, the contracted-capacity envelope and the peaks. */
@JsExport
@Serializable
data class NetLoad(
    val total: DurationCurve = DurationCurve(),
    val summer: DurationCurve = DurationCurve(),
    val winter: DurationCurve = DurationCurve(),
    val daytime: DurationCurve = DurationCurve(),
    val nighttime: DurationCurve = DurationCurve(),
    val weekday: DurationCurve = DurationCurve(),
    val weekend: DurationCurve = DurationCurve(),
    val contractedDeliveryCapacity_kW: Double? = null,
    val contractedFeedinCapacity_kW: Double? = null,
    /** False when the capacity above is the engine's ESTIMATE rather than a contracted figure. */
    val deliveryCapacityKnown: Boolean = false,
    val feedinCapacityKnown: Boolean = false,
    val peakDelivery_kW: Double? = null,
    val peakFeedin_kW: Double? = null,
    val growthFactor_fr: Double? = null,
    val requiredBatteryCapacity_kWh: Double? = null,
)

/** ChartBatteries — one week slice (peak week when the assets carry flows, otherwise the fixed week). */
@JsExport
@Serializable
data class BatteryWeek(
    val label: String? = null,
    val weekStart_h: Double? = null,
    val soc_fr: Array<Double>? = null,
    val balance_kW: Array<Double>? = null,
    val deliveryCapacity_kW: Array<Double>? = null,
    val feedinCapacity_kW: Array<Double>? = null,
)

@JsExport
@Serializable
data class Batteries(
    val capacity_MWh: Double? = null,
    val socYear_fr: Array<Double>? = null,
    val socResolution_h: Double? = null,
    val cyclesTotal: Double? = null,
    val cyclesSummerWeek: Double? = null,
    val cyclesWinterWeek: Double? = null,
    val lifetime_yr: Double? = null,
    val summerWeek: BatteryWeek? = null,
    val winterWeek: BatteryWeek? = null,
)

/** ChartCO2 — one carrier's monthly emissions and its year total, in kg. */
@JsExport
@Serializable
data class Co2Carrier(
    val carrier: String = "",
    val monthly_kg: Array<Double>? = null,
    val total_kg: Double? = null,
)

@JsExport
@Serializable
data class Co2Totals(
    val carriers: Array<Co2Carrier> = emptyArray(),
)

/** ChartEnergyCosts — one carrier's monthly import cost / export revenue and the year totals, in euro. */
@JsExport
@Serializable
data class EnergyCostCarrier(
    val carrier: String = "",
    val monthlyImport_eur: Array<Double>? = null,
    val monthlyExport_eur: Array<Double>? = null,
    val totalImport_eur: Double? = null,
    val totalExport_eur: Double? = null,
)

@JsExport
@Serializable
data class EnergyCosts(
    val carriers: Array<EnergyCostCarrier> = emptyArray(),
)

/** ChartCAPEXAndOPEX — one active asset type with its catalogue lifetime and yearly CAPEX/OPEX. */
@JsExport
@Serializable
data class CapexOpexAsset(
    val asset: String = "",
    val count: Double? = null,
    val capacity_kW: Double? = null,
    val lifetime_yr: Double? = null,
    val capex_eurpyr: Double? = null,
    val opex_eurpyr: Double? = null,
)

@JsExport
@Serializable
data class CapexOpex(
    val assets: Array<CapexOpexAsset> = emptyArray(),
)

/** ChartConnectionCosts — the four yearly components plus the monthly build-up. GRIDCONNECTION scope only. */
@JsExport
@Serializable
data class ConnectionCosts(
    val physical_eurpyr: Double? = null,
    val contract_eurpyr: Double? = null,
    val transport_eur: Double? = null,
    val peak_eur: Double? = null,
    val total_eur: Double? = null,
    val monthlyPhysical_eur: Double? = null,
    val monthlyContract_eur: Double? = null,
    val monthlyTransport_eur: Array<Double>? = null,
    val monthlyPeak_eur: Array<Double>? = null,
)

/** ChartTotalCosts — the three yearly posts plus their sum. GRIDCONNECTION scope only. */
@JsExport
@Serializable
data class TotalCosts(
    val energy_eurpyr: Double? = null,
    val connection_eurpyr: Double? = null,
    val capexOpex_eurpyr: Double? = null,
    val total_eurpyr: Double? = null,
)

/**
 * The cost block of a scope. `tariffsAvailable` is false where the project has no grid-operator tariff engine.
 *
 * `energy` and `capexOpex` exist at every scope. [connection] and [total] are the mirror image of the GTO
 * asymmetry: the original draws them at GRIDCONNECTION scope only, so they are null everywhere else and the
 * scope block names them in `notApplicable`.
 */
@JsExport
@Serializable
data class Costs(
    val tariffsAvailable: Boolean = false,
    val energy: EnergyCosts? = null,
    val capexOpex: CapexOpex? = null,
    val connection: ConnectionCosts? = null,
    val total: TotalCosts? = null,
)

/** ChartProfielen's per-device breakdown: the engine's own flow-category name plus the year total. */
@JsExport
@Serializable
data class AssetFlow(
    val category: String = "",
    val integral_MWh: Double? = null,
    /**
     * The category's own YEAR series, at whatever resolution the engine kept it — 35 040 samples when the
     * full profile was stored, 365 daily averages when it was not. Empty on a payload from an engine that
     * predates this block, which is why the year profile checks the length before drawing.
     */
    val series_kW: Array<Double> = emptyArray(),
    /** Hours per sample of [series_kW]: 0.25 for a full profile, 24.0 for daily averages. */
    val resolution_h: Double? = null,
    /**
     * `J_RapidRunData.storeTotalAssetFlows` — the engine's own word for "this is the full profile, not daily
     * averages". [resolution_h] is the same fact measured off the data; this is the flag that caused it, and
     * it is what the results column gates zooming on. They cannot disagree unless the engine changes.
     */
    val full: Boolean = false,
)

/** ChartGTO — the group transport requirement against the sum of the individual peaks. */
@JsExport
@Serializable
data class GtoTotals(
    val hasOriginalRun: Boolean = false,
    val scope: String = "",
    val memberCount: Int = 0,
    val gtoDelivery_kW: Double? = null,
    val gtoFeedin_kW: Double? = null,
    val peakIndividualDelivery_kW: Double? = null,
    val peakIndividualFeedin_kW: Double? = null,
    val peakCollectiveDelivery_kW: Double? = null,
    val peakCollectiveFeedin_kW: Double? = null,
    val contractedDelivery_kW: Double? = null,
    val contractedFeedin_kW: Double? = null,
)

/** ChartGelijktijdigheid — the four year totals plus the battery flag. */
@JsExport
@Serializable
data class SimultaneityTotals(
    val productionTotal_MWh: Double? = null,
    val import_MWh: Double? = null,
    val export_MWh: Double? = null,
    val totalCustomerDelivery_MWh: Double? = null,
    val batteryPresent: Boolean = false,
)

/** One grid connection, as the results column needs it: identity plus the six per-scope totals. */
@JsExport
@Serializable
data class GridConnectionSummary(
    val id: String = "",
    val scope: String = "",
    val active: Boolean = false,
    val type: String? = null,
    val produced_MWh: Double? = null,
    val consumed_MWh: Double? = null,
    val import_MWh: Double? = null,
    val export_MWh: Double? = null,
    val peakDelivery_kW: Double? = null,
    val peakFeedin_kW: Double? = null,
)
