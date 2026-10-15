package energy.lux.dto

import kotlin.js.JsExport
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Wire contract for simulation results across all scopes.
 *
 * Served by `GET /results-data`, `POST /values` (when recomputing), and `POST /capacity-sharing`, and read by
 * `LuxClient`. Living in `shared` means the JVM server and the JS frontend agree on the shape by construction.
 *
 * Series are `Array<Double>`, not `DoubleArray`: Kotlin/JS compiles `DoubleArray` to a `Float64Array`, whose
 * `.map()` coerces its result back to a float — and the chart builders map series to `[x, y]` pairs, which
 * would come out as NaN. `Array<Double>` is a plain JS array of numbers, which is what the builders expect.
 *
 * Every optional field has a default, so a payload from an engine that does not serialize a block yet decodes
 * instead of throwing.
 */
@JsExport
@Serializable
data class ResultsData(
    /** WHICH scope these numbers describe — the area, one connection, one building total, or one node. */
    val scope: ResultsScope = ResultsScope.ModelScope(),
    /** The scenario the results were computed on, or null on Custom. Names live in `ScenarioMetaData`. */
    val scenarioUUID: String? = null,
    val engineVersion: String = "",
    val timeParameters: ResultsTimeParameters = ResultsTimeParameters(),
    val kpis: ResultsKpis = ResultsKpis(),
    /** The full-year net ELECTRICITY balance, one sample per time step (+ = offtake, − = feed-in). */
    val yearBalance_kW: Array<Double> = emptyArray(),
    val yearBalanceDaily_kW: Array<Double> = emptyArray(),
    val summerWeek: WeekSlice = WeekSlice(),
    val winterWeek: WeekSlice = WeekSlice(),
    val sankey: SankeyTotals = SankeyTotals(),
    val netLoad: NetLoadGrowthPotential = NetLoadGrowthPotential(),
    val co2: Co2Totals? = null,
    val costs: Costs? = null,
    val assetFlows: Array<AssetFlow> = emptyArray(),
    /** Every active carrier's year balance. Empty at NODE scope, which has no `J_RapidRunData`. */
    val carrierBalances: Array<CarrierBalance> = emptyArray(),
    /** One row per grid connection — the panel's CSV export and the map's connection facts. Area scope only. */
    val gridConnections: Array<GridConnectionSummary> = emptyArray(),
    /** One row per grid node — the map's congestion overlay. Area scope only. */
    val gridNodes: Array<GridNodeSummary> = emptyArray(),
    val buildings: Array<BuildingSummary> = emptyArray(),
    /**
     * Each member's OWN week slices, so the profile charts can be split per connection. COOP scope only;
     * empty everywhere else, which is also what makes the results column's split toggle appear or not.
     */
    val members: Array<MemberSlices> = emptyArray(),
    val groupContract: GroupContract? = null,
) {
    fun toJsonString(): String = encodeDto(serializer())
}

@JsExport
@Serializable
data class GroupContract(
    val delivery: GroupContractDirection = GroupContractDirection(),
    val feedin: GroupContractDirection = GroupContractDirection(),
)

@JsExport
@Serializable
data class GroupContractDirection(
    val scenario: GroupContractValues = GroupContractValues(),
    val currentSituation: GroupContractValues? = null,
)

@JsExport
@Serializable
data class GroupContractValues(
    val groupContractCapacity_kW: Double? = null,
    val cumulativeIndividualPeak_kW: Double? = null,
    val collectivePeak_kW: Double? = null,
    val cumulativeContractedCapacity_kW: Double? = null,
)

/**
 * One coop member's contribution, as the two week slices the profile charts draw.
 *
 * The members sum to the coop's own [ResultsData.summerWeek] / [ResultsData.winterWeek] by construction:
 * both come from the same per-connection accumulators, read once by `SimulationSession.memberSlices`. So the
 * stacked and aggregate views are the same numbers drawn two ways, not a second calculation that could drift.
 *
 * No year balance here: at ~2 MB of JSON per member it would roughly double an ordinary recompute per
 * connection, for data nothing on screen draws. The Excel export needs it, and reads each member from
 * CONNECTION scope at download time instead (`profileExport.memberSheets`).
 */
@JsExport
@Serializable
data class MemberSlices(
    val id: String = "",
    val label: String = "",
    val summerWeek: WeekSlice = WeekSlice(),
    val winterWeek: WeekSlice = WeekSlice(),
)

/**
 * The scope a [ResultsData] describes: the whole area, one grid connection, a building total over several,
 * or one transformer.
 *
 * A SEALED INTERFACE rather than one class with nullable fields, because the four do not carry the same
 * things. Only a coop has members, only a node has a type and a carrier, and only the area has no id at
 * all — a single flat class can hold every combination of those, including the ones that mean nothing.
 *
 * ON THE WIRE it is still one object with a `kind` field: [dtoJson] sets `classDiscriminator = "kind"`, so
 * `{"kind":"gc","id":"SF1"}` is what both ends read and the browser goes on switching on `scope.kind`.
 */
@JsExport
@Serializable
sealed interface ResultsScope {
    /**
     * WHICH OF THE FOUR THIS IS, as a value the browser can switch on.
     *
     * Kotlin has the type and does not need it; the frontend reads a decoded object rather than the JSON, so
     * without this the discriminator would exist on the wire and nowhere the browser could see it.
     *
     * A getter and not a field on purpose: it has no backing field, so kotlinx leaves it out of the serial
     * descriptor. A stored `kind` property would collide with `classDiscriminator = "kind"` and fail to
     * serialize at all.
     */
    val kind: String
        get() = when (this) {
            is ModelScope -> MODEL
            is ConnectionScope -> GC
            is CoopScope -> COOP
            is NodeScope -> NODE
        }

    /**
     * The fields of [ResultsData] this scope cannot produce, so the results column can strike the charts that
     * need them through. Field names, not chart names: the frontend registry maps charts to fields.
     *
     * An absent block says something else. For example, `costs` is null at model scope when the dataset has no
     * economic data. That is a real answer.
     *
     * A getter, like [kind]: the list follows from the type, so it is not on the wire, and the frontend reads
     * it off the decoded object.
     */
    val notApplicable: Array<String>
        get() = when (this) {
            // Connection and total costs are those of one connection, not of the whole area.
            is ModelScope -> arrayOf("connectionCosts", "totalCosts", "groupContract")
            is ConnectionScope -> arrayOf("gridConnections", "gridNodes", "buildings", "groupContract")
            // Only the group of an energy hub has a group contract to charge connection costs on.
            is CoopScope -> if (energyHub) {
                arrayOf("gridConnections", "gridNodes", "buildings")
            } else {
                arrayOf("connectionCosts", "totalCosts", "gridConnections", "gridNodes", "buildings")
            }
            // A grid node has no J_RapidRunData, only its own year balance and the duration curves and CO2 off it.
            is NodeScope -> arrayOf(
                "summerWeek", "winterWeek", "sankey", "assetFlows", "costs",
                "gridConnections", "gridNodes", "buildings", "connectionCosts", "totalCosts", "groupContract",
            )
        }

    /**
     * The whole area — the default, and the only scope without an id.
     *
     * A class rather than a `data object`: Kotlin/JS cannot export an object nested in an exported interface.
     */
    @Serializable
    @SerialName(MODEL)
    class ModelScope : ResultsScope {
        override fun equals(other: Any?): Boolean = other is ModelScope
        override fun hashCode(): Int = MODEL.hashCode()
        override fun toString(): String = "ModelScope"
    }

    @Serializable
    @SerialName(GC)
    data class ConnectionScope(val id: String, val name: String? = null) : ResultsScope

    /** A building total: the building (pand) id it was built over, and the connections the engine aggregated. */
    @Serializable
    @SerialName(COOP)
    data class CoopScope(val id: String?, val memberIds: Array<String>, val energyHub: Boolean = false) : ResultsScope

    /**
     * One transformer/station.
     *
     * [nodeType] is the CODE the engine uses — `LVLV`, `MVLV`, `MVMV`, `HVMV`, `HVHV`, `HT` — and not a
     * name: the Dutch and English words for these are rows of the frontend's string table, and a server
     * that emitted UI text would be a second place they could be changed.
     *
     * [carrier] is the carrier of the node's balance: `HEAT` for a heat node, `ELECTRICITY` for every other
     * node. The results column locks its carrier cell to it.
     */
    @Serializable
    @SerialName(NODE)
    data class NodeScope(val id: String, val nodeType: String?, val carrier: String) : ResultsScope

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
    val startYear: Int? = null,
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
    val flows: Array<SankeyFlow> = emptyArray(),
) {
    /** Every bar that has a flow, with the sum of its flows, in the order the chart lists the bars. */
    val nodes: Array<SankeyNode>
        get() = SankeyNodeId.entries.mapNotNull { node ->
            val flowsOfNode = flows.filter { it.source == node || it.target == node }
            if (flowsOfNode.isEmpty()) null else SankeyNode(node, flowsOfNode.sumOf { it.value_MWh })
        }.toTypedArray()

    // The Totalen chart still reads these year totals. Each of them is one flow of this chart, so it is
    // looked up in the flows and not sent a second time.
    val selfConsumed_MWh: Double?
        get() = flow_MWh(SankeyNodeId.OWN_GENERATION, SankeyNodeId.CONSUMPTION)
    val importElectricity_MWh: Double?
        get() = flow_MWh(SankeyNodeId.IMPORT_ELECTRICITY, SankeyNodeId.CONSUMPTION)
    val importMethane_MWh: Double?
        get() = flow_MWh(SankeyNodeId.IMPORT_METHANE, SankeyNodeId.CONSUMPTION)
    val importPetroleum_MWh: Double?
        get() = flow_MWh(SankeyNodeId.IMPORT_PETROLEUM_FUEL, SankeyNodeId.CONSUMPTION)
    val importHeat_MWh: Double?
        get() = flow_MWh(SankeyNodeId.IMPORT_HEAT, SankeyNodeId.CONSUMPTION)
    val importHydrogen_MWh: Double?
        get() = flow_MWh(SankeyNodeId.IMPORT_HYDROGEN, SankeyNodeId.CONSUMPTION)
    val exportElectricity_MWh: Double?
        get() = flow_MWh(SankeyNodeId.OWN_GENERATION, SankeyNodeId.EXPORT_ELECTRICITY)
    val exportHydrogen_MWh: Double?
        get() = flow_MWh(SankeyNodeId.OWN_GENERATION, SankeyNodeId.EXPORT_HYDROGEN)

    private fun flow_MWh(source: SankeyNodeId, target: SankeyNodeId): Double? =
        flows.find { it.source == source && it.target == target }?.value_MWh
}

@JsExport
@Serializable
data class SankeyFlow(
    val source: SankeyNodeId,
    val target: SankeyNodeId,
    val value_MWh: Double = 0.0,
)

@JsExport
@Serializable
data class SankeyNode(
    val node: SankeyNodeId,
    val total_MWh: Double = 0.0,
)

/** The bars of the Sankey chart, in the order the chart lists them: where the energy comes from, then where it goes. */
@JsExport
@Serializable
enum class SankeyNodeId {
    OWN_GENERATION,
    IMPORT_ELECTRICITY,
    IMPORT_METHANE,
    IMPORT_PETROLEUM_FUEL,
    IMPORT_HEAT,
    IMPORT_HYDROGEN,
    CONSUMPTION,
    EXPORT_ELECTRICITY,
    EXPORT_HYDROGEN,
}

/** One load-duration curve: sorted kW samples plus the hour extent they span. */
@JsExport
@Serializable
data class LoadDurationCurve(
    val period: LoadDurationCurvePeriod,
    val kW: Array<Double>? = null,
    val hours: Double = 0.0,
    val time_h: Array<Double>? = null,
    val peakDelivery_kW: Double? = null,
    val peakFeedin_kW: Double? = null,
)

@JsExport
@Serializable
enum class LoadDurationCurvePeriod {
    TOTAL,
    SUMMER,
    WINTER,
    DAYTIME,
    NIGHTTIME,
    WEEKDAY,
    WEEKEND,
}

@JsExport
@Serializable
data class LoadDurationCurveChart(
    val periodGrouped: LoadDurationCurvePeriodGrouped,
    val curves: Array<LoadDurationCurve> = emptyArray(),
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
enum class LoadDurationCurvePeriodGrouped {
    YEAR,
    SEASON,
    DAY_NIGHT,
    WEEK_WEEKEND,
}

/** ChartNetbelasting — the seven duration curves, the contracted-capacity envelope and the peaks. */
@JsExport
@Serializable
data class NetLoadGrowthPotential(
    val loadDurationCurveCharts: Array<LoadDurationCurveChart> = emptyArray(),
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

/** ChartCO2 — one carrier's monthly emissions and its year total, in kg. */
@JsExport
@Serializable
data class Co2Carrier(
    val carrier: String = "",
    val monthly_kg: Array<Double>? = null,
    val total_kg: Double? = null,
    val share_pct: Double? = null,
)

@JsExport
@Serializable
data class Co2Totals(
    val carriers: Array<Co2Carrier> = emptyArray(),
    val monthly_kg: Array<Double>? = null,
    val total_kg: Double? = null,
)

@JsExport
@Serializable
enum class EnergyCostVat {
    EXCLUDING_VAT,
    INCLUDING_VAT,
}

@JsExport
@Serializable
enum class CurrentSituation {
    NOT_KEPT,
    SAME_AS_SCENARIO,
    COMPARED,
}

/**
 * An amount of the scenario next to the same amount of the current situation. It is not sent: the cost types
 * make it from what they hold. [higherIsBetter] is null for an amount whose change is neither good nor bad.
 */
@JsExport
class ComparedAmount(
    val scenario_eur: Double?,
    val currentSituation_eur: Double?,
    private val higherIsBetter: Boolean?,
) {
    val change_eur: Double?
        get() = if (scenario_eur == null || currentSituation_eur == null) null else scenario_eur - currentSituation_eur

    val changeIsFavourable: Boolean?
        get() {
            val change = change_eur
            return if (change == null || change == 0.0 || higherIsBetter == null) null else (change > 0) == higherIsBetter
        }
}

@JsExport
@Serializable
data class EnergyCostAmounts(
    val monthlyImportCosts_eur: Array<Double> = emptyArray(),
    val monthlyExportRevenue_eur: Array<Double> = emptyArray(),
    val currentSituationImportCosts_eur: Double? = null,
    val currentSituationExportRevenue_eur: Double? = null,
) {
    // The net costs and the year amounts follow from the months, so they are worked out where they are read.
    val monthlyNetCosts_eur: Array<Double>
        get() = Array(monthlyImportCosts_eur.size) { month -> monthlyImportCosts_eur[month] - monthlyExportRevenue_eur[month] }

    val importCosts: ComparedAmount
        get() = ComparedAmount(monthlyImportCosts_eur.sum(), currentSituationImportCosts_eur, higherIsBetter = false)

    val exportRevenue: ComparedAmount
        get() = ComparedAmount(monthlyExportRevenue_eur.sum(), currentSituationExportRevenue_eur, higherIsBetter = true)

    val netCosts: ComparedAmount
        get() = ComparedAmount(
            monthlyNetCosts_eur.sum(),
            if (currentSituationImportCosts_eur == null || currentSituationExportRevenue_eur == null) {
                null
            } else {
                currentSituationImportCosts_eur - currentSituationExportRevenue_eur
            },
            higherIsBetter = false,
        )

    /** The same amounts with btw on the costs. Revenue carries no btw. */
    internal fun withVat(vat_fr: Double): EnergyCostAmounts = EnergyCostAmounts(
        monthlyImportCosts_eur.map { it * (1 + vat_fr) }.toTypedArray(),
        monthlyExportRevenue_eur,
        currentSituationImportCosts_eur?.let { it * (1 + vat_fr) },
        currentSituationExportRevenue_eur,
    )
}

@JsExport
@Serializable
data class EnergyCostCarrier(
    val carrier: String = "",
    val amounts: EnergyCostAmounts = EnergyCostAmounts(),
)

/** The carriers of the energy costs chart without or with btw. Not sent: [EnergyCosts.variant] makes it. */
@JsExport
class EnergyCostVariant(
    val vat: EnergyCostVat,
    val carriers: Array<EnergyCostCarrier>,
) {
    /** All carriers together: their months added up, and the same for the current situation when there is one. */
    val allCarriers: EnergyCostAmounts
        get() {
            val months = carriers.maxOfOrNull { it.amounts.monthlyImportCosts_eur.size } ?: 0
            val currentImports = carriers.mapNotNull { it.amounts.currentSituationImportCosts_eur }
            val currentExports = carriers.mapNotNull { it.amounts.currentSituationExportRevenue_eur }
            return EnergyCostAmounts(
                Array(months) { month -> carriers.sumOf { it.amounts.monthlyImportCosts_eur[month] } },
                Array(months) { month -> carriers.sumOf { it.amounts.monthlyExportRevenue_eur[month] } },
                if (currentImports.isEmpty()) null else currentImports.sum(),
                if (currentExports.isEmpty()) null else currentExports.sum(),
            )
        }
}

/** The amounts are sent without btw. The variant with btw is worked out here from the rate. */
@JsExport
@Serializable
data class EnergyCosts(
    val vat_fr: Double = 0.0,
    val carriers: Array<EnergyCostCarrier> = emptyArray(),
) {
    fun variant(vat: EnergyCostVat): EnergyCostVariant = EnergyCostVariant(
        vat,
        if (vat == EnergyCostVat.INCLUDING_VAT) {
            carriers.map { EnergyCostCarrier(it.carrier, it.amounts.withVat(vat_fr)) }.toTypedArray()
        } else {
            carriers
        },
    )
}

@JsExport
@Serializable
enum class CapexOpexAssetType {
    STORAGE_ELECTRIC,
    PHOTOVOLTAIC,
    HEAT_PUMP_AIR,
    PHOTOTHERMAL,
    WINDMILL,
    ELECTROLYSER,
    HYDROGEN_STORAGE,
    FUEL_CELL,
    DIESEL_GENERATOR,
    METHANE_GENERATOR,
    GAS_BURNER,
    ELECTRIC_VEHICLE,
    ELECTRIC_VAN,
    ELECTRIC_TRUCK,
    HYDROGEN_TRUCK,
}

/**
 * The amounts of one asset type over its own lifetime, or of several over twenty years. Not sent: the CAPEX
 * and OPEX type makes it.
 */
@JsExport
class CapexOpexAmounts(
    val lifetime_yr: Double?,
    val investment: ComparedAmount,
    val opexPerYear: ComparedAmount,
    val costsPerYear_eurpyr: Double?,
) {
    val costsOverLifetime_eur: Double?
        get() = if (costsPerYear_eurpyr == null || lifetime_yr == null) null else (costsPerYear_eurpyr * lifetime_yr).finiteOrNull()

    /** The costs of every year: the investment at the start, and the costs to keep running in each year after it. */
    val yearlyCosts_eur: Array<Double>
        get() = costsPerYearOf(lifetime_yr, investment.scenario_eur ?: 0.0, opexPerYear.scenario_eur ?: 0.0)

    val cumulativeCosts_eur: Array<Double>
        get() = addedUp(yearlyCosts_eur)
}

/** What the scenario adds as investment against the current situation, and when it is earned back. Not sent. */
@JsExport
class CapexOpexPayback(
    val addedInvestment_eur: Double,
    private val addedOpexPerYear_eurpyr: Double,
    private val savingOnEnergyAndConnection_eurpyr: Double,
) {
    /** What is left of the saving on energy and connection once the assets' added running costs are paid. */
    val savingPerYear_eurpyr: Double
        get() = savingOnEnergyAndConnection_eurpyr - addedOpexPerYear_eurpyr

    val paybackTime_yr: Double?
        get() = if (addedInvestment_eur > 0.0 && savingPerYear_eurpyr > 0.0) {
            (addedInvestment_eur / savingPerYear_eurpyr).finiteOrNull()
        } else {
            null
        }

    val returnPerYear_fr: Double?
        get() = if (addedInvestment_eur > 0.0) (savingPerYear_eurpyr / addedInvestment_eur).finiteOrNull() else null

    val returnOverLifetime_fr: Double?
        get() = if (addedInvestment_eur > 0.0) {
            ((savingPerYear_eurpyr * YEARS_OF_ALL_ASSETS - addedInvestment_eur) / addedInvestment_eur).finiteOrNull()
        } else {
            null
        }

    val yearlyAddedCosts_eur: Array<Double>
        get() = costsPerYearOf(YEARS_OF_ALL_ASSETS, addedInvestment_eur, addedOpexPerYear_eurpyr)

    val cumulativeAddedCosts_eur: Array<Double>
        get() = addedUp(yearlyAddedCosts_eur)

    val cumulativeSaving_eur: Array<Double>
        get() = addedUp(costsPerYearOf(YEARS_OF_ALL_ASSETS, 0.0, savingOnEnergyAndConnection_eurpyr))
}

@JsExport
@Serializable
data class CapexOpexAsset(
    val asset: CapexOpexAssetType,
    val count: Double? = null,
    val lifetime_yr: Double? = null,
    val investment_eur: Double = 0.0,
    val opexPerYear_eurpyr: Double = 0.0,
    val currentSituationInvestment_eur: Double? = null,
    val currentSituationOpexPerYear_eurpyr: Double? = null,
) {
    /** The costs of a year with the investment spread over the lifetime. */
    val costsPerYear_eurpyr: Double?
        get() = if (lifetime_yr == null) null else (investment_eur / lifetime_yr + opexPerYear_eurpyr).finiteOrNull()

    /** The same for the current situation, when there is one. */
    val currentSituationCostsPerYear_eurpyr: Double?
        get() = if (lifetime_yr == null || currentSituationInvestment_eur == null || currentSituationOpexPerYear_eurpyr == null) {
            null
        } else {
            (currentSituationInvestment_eur / lifetime_yr + currentSituationOpexPerYear_eurpyr).finiteOrNull()
        }

    val amounts: CapexOpexAmounts
        get() = CapexOpexAmounts(
            lifetime_yr,
            ComparedAmount(investment_eur, currentSituationInvestment_eur, higherIsBetter = null),
            ComparedAmount(opexPerYear_eurpyr, currentSituationOpexPerYear_eurpyr, higherIsBetter = false),
            costsPerYear_eurpyr,
        )
}

/**
 * The asset types are sent once, and the ticked ones are added up here. [savingOnEnergyAndConnection_eurpyr]
 * is what the scenario saves per year on energy and connection; it is null when there is no current situation
 * to compare with.
 */
@JsExport
@Serializable
data class CapexOpex(
    val assets: Array<CapexOpexAsset> = emptyArray(),
    val savingOnEnergyAndConnection_eurpyr: Double? = null,
) {
    /** The ticked asset types together, over twenty years, so asset types with different lifetimes add up. */
    fun tickedAssets(ticked: Array<CapexOpexAssetType>): CapexOpexAmounts {
        val chosen = assets.filter { ticked.contains(it.asset) }
        val compared = savingOnEnergyAndConnection_eurpyr != null
        return CapexOpexAmounts(
            YEARS_OF_ALL_ASSETS,
            ComparedAmount(
                chosen.sumOf { it.investment_eur },
                if (compared) chosen.sumOf { it.currentSituationInvestment_eur ?: 0.0 } else null,
                higherIsBetter = null,
            ),
            ComparedAmount(
                chosen.sumOf { it.opexPerYear_eurpyr },
                if (compared) chosen.sumOf { it.currentSituationOpexPerYear_eurpyr ?: 0.0 } else null,
                higherIsBetter = false,
            ),
            costsPerYear(ticked).scenario_eur,
        )
    }

    /** The costs of a year of the ticked asset types, every investment spread over the lifetime of its type. */
    fun costsPerYear(ticked: Array<CapexOpexAssetType>): ComparedAmount {
        val chosen = assets.filter { ticked.contains(it.asset) }
        return ComparedAmount(
            chosen.sumOf { it.costsPerYear_eurpyr ?: 0.0 },
            if (savingOnEnergyAndConnection_eurpyr == null) null else chosen.sumOf { it.currentSituationCostsPerYear_eurpyr ?: 0.0 },
            higherIsBetter = false,
        )
    }

    /**
     * When the investment the scenario adds for the ticked asset types is earned back. Only what the scenario
     * adds counts: an asset type it has less of gives no money back. Null without a current situation.
     */
    fun payback(ticked: Array<CapexOpexAssetType>): CapexOpexPayback? {
        val saving_eurpyr = savingOnEnergyAndConnection_eurpyr ?: return null
        val chosen = assets.filter { ticked.contains(it.asset) }
        return CapexOpexPayback(
            chosen.sumOf { maxOf(0.0, it.investment_eur - (it.currentSituationInvestment_eur ?: 0.0)) },
            chosen.sumOf { it.opexPerYear_eurpyr } - chosen.sumOf { it.currentSituationOpexPerYear_eurpyr ?: 0.0 },
            saving_eurpyr,
        )
    }
}

/** The years the ticked asset types together are looked at, so asset types with different lifetimes add up. */
private const val YEARS_OF_ALL_ASSETS = 20.0

/** The costs of every year: the investment at the start, and the same amount in each year after it. */
private fun costsPerYearOf(years: Double?, investment_eur: Double, perYear_eurpyr: Double): Array<Double> {
    if (years == null || !years.isFinite()) return emptyArray()
    return Array(kotlin.math.ceil(years).toInt() + 1) { year -> if (year == 0) investment_eur else perYear_eurpyr }
}

private fun addedUp(perYear_eur: Array<Double>): Array<Double> {
    var sum_eur = 0.0
    return Array(perYear_eur.size) { year ->
        sum_eur += perYear_eur[year]
        sum_eur
    }
}

private fun Double.finiteOrNull(): Double? = if (isFinite()) this else null

@JsExport
@Serializable
enum class ConnectionCostPart {
    PHYSICAL_CONNECTION,
    FIXED_CONTRACT,
    TRANSPORT,
    MONTHLY_PEAKS,
}

@JsExport
@Serializable
enum class ConnectionCostBilling {
    SMALL_CONNECTION,
    LARGE_CONNECTION,
    GROUP_CONTRACT,
}

@JsExport
@Serializable
data class ConnectionCostPartAmounts(
    val part: ConnectionCostPart,
    val monthly_eur: Array<Double> = emptyArray(),
    val currentSituation_eur: Double? = null,
) {
    /** The amount of the year is that of its months added up. */
    val amount: ComparedAmount
        get() = ComparedAmount(monthly_eur.sum(), currentSituation_eur, higherIsBetter = false)
}

@JsExport
@Serializable
data class ConnectionCostBasis(
    val memberCount: Int? = null,
    val physicalCapacity_kW: Double? = null,
    val contractFixedAmount_eurpyr: Double? = null,
    val contractedCapacity_kW: Double? = null,
    val contractPrice_eurpkWpyr: Double? = null,
    val offtake_kWh: Double? = null,
    val transportPrice_eurpkWh: Double? = null,
    val summedMonthlyPeaks_kW: Double? = null,
    val peakPrice_eurpkWpmonth: Double? = null,
) {
    val contractCapacityAmount_eurpyr: Double?
        get() = if (contractedCapacity_kW == null || contractPrice_eurpkWpyr == null) {
            null
        } else {
            contractedCapacity_kW * contractPrice_eurpkWpyr
        }
}

@JsExport
@Serializable
data class ConnectionCosts(
    val billing: ConnectionCostBilling,
    val parts: Array<ConnectionCostPartAmounts> = emptyArray(),
    val basis: ConnectionCostBasis = ConnectionCostBasis(),
    val withoutGroupContract_eur: Double? = null,
) {
    /** All cost parts together, and the same for the current situation when every part has one. */
    val total: ComparedAmount
        get() {
            val currentAmounts = parts.mapNotNull { it.currentSituation_eur }
            return ComparedAmount(
                parts.sumOf { it.monthly_eur.sum() },
                if (parts.isEmpty() || currentAmounts.size < parts.size) null else currentAmounts.sum(),
                higherIsBetter = false,
            )
        }
}

@JsExport
@Serializable
enum class TotalCostPart {
    ENERGY,
    CONNECTION,
    CAPEX_AND_OPEX,
}

/** One cost part of the total costs chart. Not sent: [Costs.total] makes it. */
@JsExport
class TotalCostPartAmounts(
    val part: TotalCostPart,
    val amount: ComparedAmount,
)

/** The total costs of a year, built from the numbers of the other three cost charts. Not sent. */
@JsExport
class TotalCosts(
    val parts: Array<TotalCostPartAmounts>,
) {
    /** All cost parts together, and the same for the current situation when every part has one. */
    val total: ComparedAmount
        get() {
            val currentAmounts = parts.mapNotNull { it.amount.currentSituation_eur }
            return ComparedAmount(
                parts.sumOf { it.amount.scenario_eur ?: 0.0 },
                if (currentAmounts.size < parts.size) null else currentAmounts.sum(),
                higherIsBetter = false,
            )
        }
}

/**
 * The cost block of a scope. `tariffsAvailable` is false where the project has no grid-operator tariff engine.
 *
 * `energy` and `capexOpex` exist at every scope. [connection] exists for one connection and for the group of
 * an energy hub, and so does the total costs chart, which follows from the other three. Both are absent
 * everywhere else, and the scope block names them in `notApplicable`.
 */
@JsExport
@Serializable
data class Costs(
    val tariffsAvailable: Boolean = false,
    val currentSituation: CurrentSituation = CurrentSituation.NOT_KEPT,
    val energy: EnergyCosts? = null,
    val capexOpex: CapexOpex? = null,
    val connection: ConnectionCosts? = null,
) {
    /**
     * The total costs chart: energy without btw, the connection, and the ticked asset types with every
     * investment spread over its lifetime. Null where there are no connection costs. Next to them stands the
     * current situation when the connection costs have one.
     */
    fun total(ticked: Array<CapexOpexAssetType>): TotalCosts? {
        val connectionAmount = connection?.total ?: return null
        val connection_eurpyr = connectionAmount.scenario_eur ?: return null
        val compared = connectionAmount.currentSituation_eur != null
        val energyAmount = energy?.variant(EnergyCostVat.EXCLUDING_VAT)?.allCarriers?.netCosts
        val assetsAmount = capexOpex?.costsPerYear(ticked)
        return TotalCosts(
            arrayOf(
                TotalCostPartAmounts(
                    TotalCostPart.ENERGY,
                    ComparedAmount(energyAmount?.scenario_eur ?: 0.0, energyAmount?.currentSituation_eur.takeIf { compared }, higherIsBetter = false),
                ),
                TotalCostPartAmounts(
                    TotalCostPart.CONNECTION,
                    ComparedAmount(connection_eurpyr, connectionAmount.currentSituation_eur, higherIsBetter = false),
                ),
                TotalCostPartAmounts(
                    TotalCostPart.CAPEX_AND_OPEX,
                    ComparedAmount(assetsAmount?.scenario_eur ?: 0.0, assetsAmount?.currentSituation_eur.takeIf { compared }, higherIsBetter = false),
                ),
            ),
        )
    }
}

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
    val dailySeries_kW: Array<Double> = emptyArray(),
)

/**
 * One carrier's year balance (+ = offtake, − = feed-in). ELECTRICITY is also carried on its own as
 * [ResultsData.yearBalance_kW], which every chart draws; this block exists for the Excel export.
 */
@JsExport
@Serializable
data class CarrierBalance(
    val carrier: String = "",
    val series_kW: Array<Double> = emptyArray(),
    val resolution_h: Double? = null,
)

/** One grid connection: identity, map/filter attributes, and the six per-scope totals. */
@JsExport
@Serializable
data class GridConnectionSummary(
    val id: String = "",
    val name: String? = null,
    val scope: String = "",
    val active: Boolean = false,
    val type: String? = null,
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

/** One grid node (transformer or station): topology and rapid-run metering scalars for the map overlay. */
@JsExport
@Serializable
data class GridNodeSummary(
    val id: String = "",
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
    val offtakeLoad_fr: Double? = null,
    val feedinLoad_fr: Double? = null,
) {
    val load_fr: Double? get() = largerLoad_fr(offtakeLoad_fr, feedinLoad_fr)
}

/** One building on the map: the year figures its map layers are coloured by. */
@JsExport
@Serializable
data class BuildingSummary(
    val id: String = "",
    val consumed_MWh: Double? = null,
    val offtakeLoad_fr: Double? = null,
    val feedinLoad_fr: Double? = null,
) {
    val load_fr: Double? get() = largerLoad_fr(offtakeLoad_fr, feedinLoad_fr)
}

private fun largerLoad_fr(offtake_fr: Double?, feedin_fr: Double?): Double? =
    if (offtake_fr == null) feedin_fr else if (feedin_fr == null) offtake_fr else maxOf(offtake_fr, feedin_fr)
