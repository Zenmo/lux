package energy.lux.dto

import kotlin.js.JsExport
import kotlin.js.JsStatic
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
    val profiles: Profiles = Profiles(),
    val totals: Totals = Totals(),
    val netLoadHeatmap: NetLoadHeatmap = NetLoadHeatmap(),
    val sankey: SankeyTotals = SankeyTotals(),
    val netLoad: NetLoadGrowthPotential = NetLoadGrowthPotential(),
    val co2: Co2Totals? = null,
    val costs: Costs? = null,
    /** One row per grid connection — the panel's CSV export and the map's connection facts. Area scope only. */
    val gridConnections: Array<GridConnectionSummary> = emptyArray(),
    /** One row per grid node — the map's congestion overlay. Area scope only. */
    val gridNodes: Array<GridNodeSummary> = emptyArray(),
    val buildings: Array<BuildingSummary> = emptyArray(),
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
            is ModelScope -> arrayOf("groupContract")
            is ConnectionScope -> arrayOf("gridConnections", "gridNodes", "buildings", "groupContract")
            is CoopScope -> arrayOf("gridConnections", "gridNodes", "buildings")
            // A grid node has no J_RapidRunData, only its own year balance and what is read off it.
            is NodeScope -> arrayOf(
                "totals", "sankey", "costs",
                "gridConnections", "gridNodes", "buildings", "connectionCosts", "totalCosts", "groupContract",
            )
        }

    /**
     * The whole area — the default, and the only scope without an id.
     *
     * [name] is set when the project looks at the whole model as one of its groups, like the closed distribution
     * system of a campus: the results column then names it. Null for the area itself, which is not announced.
     *
     * A class rather than a `data object`: Kotlin/JS cannot export an object nested in an exported interface.
     */
    @Serializable
    @SerialName(MODEL)
    class ModelScope(val name: String? = null) : ResultsScope {
        override fun equals(other: Any?): Boolean = other is ModelScope && other.name == name
        override fun hashCode(): Int = MODEL.hashCode() * 31 + (name?.hashCode() ?: 0)
        override fun toString(): String = if (name == null) "ModelScope" else "ModelScope(name=$name)"
    }

    @Serializable
    @SerialName(GC)
    data class ConnectionScope(val id: String, val name: String? = null, val largeConnection: Boolean? = null) : ResultsScope

    /**
     * A group of connections and the connections in it.
     */
    @Serializable
    @SerialName(COOP)
    data class CoopScope(
        val id: String?,
        val memberIds: Array<String>,
        val energyHub: Boolean = false,
    ) : ResultsScope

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
    data class NodeScope(
        val id: String,
        val nodeType: String?,
        val carrier: String,
        val downstreamGridNodeIds: Array<String>,
        val downstreamGridConnectionIds: Array<String>,
    ) : ResultsScope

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
    val energyBalanceClosure_MWh: Double? = null,
)

/** The energy carriers, with the names of `OL_EnergyCarriers` and in the order the charts list them. */
@JsExport
@Serializable
enum class EnergyCarrier {
    ELECTRICITY,
    METHANE,
    PETROLEUM_FUEL,
    HEAT,
    HYDROGEN,
    IRON_POWDER,
}

/**
 * The energy of every carrier together, counted so that a conversion inside the selection counts once: the final
 * energy the assets use (a boiler's losses included), and the primary energy produced locally (sun, wind, and the
 * ambient heat a heat pump draws in). Each has the side of a stack it stands on.
 */
@JsExport
@Serializable
enum class EnergyTotal(val side: AssetFlowSide) {
    FINAL_ENERGY_CONSUMPTION(AssetFlowSide.CONSUMPTION),
    PRIMARY_ENERGY_PRODUCTION(AssetFlowSide.PRODUCTION),
}

@JsExport
@Serializable
enum class AssetFlowSide {
    CONSUMPTION,
    PRODUCTION,
}

/**
 * The devices whose flows the model keeps, with the side and the carrier of each flow. The names are those of
 * `OL_AssetFlowCategories`. A live series of a device is not split by carrier or direction.
 */
@JsExport
@Serializable
enum class AssetFlowCategory(val side: AssetFlowSide, val carrier: EnergyCarrier) {
    fixedConsumptionElectric_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.ELECTRICITY),
    heatPumpElectricityConsumption_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.ELECTRICITY),
    airConditionersElectricPower_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.ELECTRICITY),
    evChargingPower_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.ELECTRICITY),
    V2GPower_kW(AssetFlowSide.PRODUCTION, EnergyCarrier.ELECTRICITY),
    batteriesChargingPower_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.ELECTRICITY),
    batteriesDischargingPower_kW(AssetFlowSide.PRODUCTION, EnergyCarrier.ELECTRICITY),
    electrolyserElectricityConsumption_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.ELECTRICITY),
    electricHobConsumption_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.ELECTRICITY),
    districtHeatDelivery_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.HEAT),
    pvProductionElectric_kW(AssetFlowSide.PRODUCTION, EnergyCarrier.ELECTRICITY),
    windProductionElectric_kW(AssetFlowSide.PRODUCTION, EnergyCarrier.ELECTRICITY),
    ptProductionHeat_kW(AssetFlowSide.PRODUCTION, EnergyCarrier.HEAT),
    CHPProductionElectric_kW(AssetFlowSide.PRODUCTION, EnergyCarrier.ELECTRICITY),
    hotWaterConsumption_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.HEAT),
    spaceHeating_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.HEAT),
    electricHeaterElectricityConsumption_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.ELECTRICITY),
    dieselGeneratorProductionElectric_kW(AssetFlowSide.PRODUCTION, EnergyCarrier.ELECTRICITY),
    methaneGeneratorProductionElectric_kW(AssetFlowSide.PRODUCTION, EnergyCarrier.ELECTRICITY),
    hydrogenFuelCellProductionElectric_kW(AssetFlowSide.PRODUCTION, EnergyCarrier.ELECTRICITY),
    hydrogenForTransport_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.HYDROGEN),
    petroleumFuelForTransport_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.PETROLEUM_FUEL),
    baseloadHouseholds_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.ELECTRICITY),
    baseloadIndustry_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.ELECTRICITY),
    baseloadAgriculture_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.ELECTRICITY),
    baseloadUtility_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.ELECTRICITY),
    baseloadICT_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.ELECTRICITY),
    coolingHouseholds_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.ELECTRICITY),
    coolingUtility_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.ELECTRICITY),
    heatIntoATES_kW(AssetFlowSide.CONSUMPTION, EnergyCarrier.HEAT),
    heatOutOfATES_kW(AssetFlowSide.PRODUCTION, EnergyCarrier.HEAT);

    companion object {
        /**
         * What heat is used for, the heat the sun makes, and the heat an ATES takes in and gives out. Heat from a
         * heat network delivers the same heat.
         */
        @JsStatic
        val HEAT_DEVICES = arrayOf(
            spaceHeating_kW,
            hotWaterConsumption_kW,
            ptProductionHeat_kW,
            // heatIntoATES_kW, // is for now always zero. Enable when fixed.
            heatOutOfATES_kW,
        )
    }
}

/** Which carriers a chart shows: electricity, heat, or every carrier together. */
@JsExport
@Serializable
enum class CarrierSelection {
    ELECTRICITY,
    HEAT,
    ALL,
}

/** ChartProfielen — per period, where it starts and the series it draws for each carrier selection. */
@JsExport
@Serializable
data class Profiles(
    val windows: Array<ProfilesWindow> = emptyArray(),
    val carrierBalances: Array<CarrierBalance> = emptyArray(),
    /**
     * The connections of a group that take part in the run, in the group's order, however many there are; empty
     * for any other scope. Only a small group also gets each connection's series ([ProfilesStack.members]).
     */
    val connections: Array<ProfilesConnection> = emptyArray(),
)

/** One connection of a group: its id and the name it goes by in the legends and the export. */
@JsExport
@Serializable
data class ProfilesConnection(
    val id: String = "",
    val label: String = "",
)

@JsExport
@Serializable
enum class ProfilesPeriod {
    YEAR,
    PEAK_WEEK_DELIVERY,
    PEAK_WEEK_FEEDIN,
    PEAK_DAY_DELIVERY,
    PEAK_DAY_FEEDIN,
    SUMMER_WEEK,
    WINTER_WEEK,
    SUMMER_DAY,
    WINTER_DAY,
}

@JsExport
@Serializable
data class ProfilesWindow(
    val period: ProfilesPeriod,
    val start_h: Double = 0.0,
    val hours: Double = 0.0,
    val stacks: Array<ProfilesStack> = emptyArray(),
    val balance_kW: Array<Double> = emptyArray(),
)

/** What the two stacks of a carrier selection hold: what is used and produced, or what comes in and goes out. */
@JsExport
@Serializable
enum class ProfilesReading {
    CONSUMPTION_PRODUCTION,
    IMPORT_EXPORT,
}

/**
 * The two stacks of one carrier selection and [reading]: [consumption] is drawn on top, [production] below. For
 * [ProfilesReading.IMPORT_EXPORT] they hold what the selection imports and exports per carrier instead.
 * Electricity and heat have only [ProfilesReading.CONSUMPTION_PRODUCTION]; every carrier together has both.
 *
 * [members] is each connection's own part of the two sides, for a small group of connections and only on
 * [ProfilesReading.CONSUMPTION_PRODUCTION]; empty otherwise.
 */
@JsExport
@Serializable
data class ProfilesStack(
    val carrier: CarrierSelection,
    /** Hours per value: the run's time step, or 24 where the year was kept per day. No default, see [ProfilesMember.resolution_h]. */
    val resolution_h: Double,
    val consumption: ProfilesSide = ProfilesSide(),
    val production: ProfilesSide = ProfilesSide(),
    val reading: ProfilesReading = ProfilesReading.CONSUMPTION_PRODUCTION,
    val members: Array<ProfilesMember> = emptyArray(),
)

@JsExport
@Serializable
data class ProfilesSide(
    val series: Array<ProfilesSeries> = emptyArray(),
    val total_kW: Array<Double> = emptyArray(),
    val totalDaily_kW: Array<Double> = emptyArray(),
)

/** One series of a stack: a device, a carrier as a whole, or the energy of every carrier together. */
@JsExport
@Serializable
sealed interface ProfilesSeries {
    val kW: Array<Double>
    val daily_kW: Array<Double>

    val key: String
        get() = when (this) {
            is Device -> device.name
            is Carrier -> carrier.name
            is Energy -> energy.name
        }

    @Serializable
    @SerialName("device")
    data class Device(
        val device: AssetFlowCategory,
        override val kW: Array<Double> = emptyArray(),
        override val daily_kW: Array<Double> = emptyArray(),
    ) : ProfilesSeries

    @Serializable
    @SerialName("carrier")
    data class Carrier(
        val carrier: EnergyCarrier,
        override val kW: Array<Double> = emptyArray(),
        override val daily_kW: Array<Double> = emptyArray(),
    ) : ProfilesSeries

    @Serializable
    @SerialName("energy")
    data class Energy(
        val energy: EnergyTotal,
        override val kW: Array<Double> = emptyArray(),
        override val daily_kW: Array<Double> = emptyArray(),
    ) : ProfilesSeries
}

/** One connection of a group: its own part of each side of a stack, the same series summed. */
@JsExport
@Serializable
data class ProfilesMember(
    val id: String = "",
    val label: String = "",
    val consumption_kW: Array<Double> = emptyArray(),
    val production_kW: Array<Double> = emptyArray(),
    /**
     * Hours per value. Over the year a connection's part is daily averages, also where its stack has finer ones:
     * per time step it would about double the year for a small group, and the peak week and day windows already
     * show each connection per time step. No default: the server always sets it, from the run's own step.
     */
    val resolution_h: Double,
)

/** One carrier's year balance (+ = offtake, − = feed-in). */
@JsExport
@Serializable
data class CarrierBalance(
    val carrier: EnergyCarrier,
    val series_kW: Array<Double> = emptyArray(),
    val resolution_h: Double? = null,
)

/** ChartBars (Totalen) — per period and split, the two sides with their parts, in MWh. */
@JsExport
@Serializable
data class Totals(
    val periodTotals: Array<TotalsPeriodTotal> = emptyArray(),
)

@JsExport
@Serializable
enum class TotalsPeriod {
    YEAR,
    WINTER_WEEK,
    SUMMER_WEEK,
    DAYTIME,
    NIGHTTIME,
    WEEKDAY,
    WEEKEND,
}

@JsExport
@Serializable
enum class TotalsSplit {
    SELF_CONSUMPTION,
    DEVICES,
    HEAT,
    ALL_CARRIERS,
}

@JsExport
@Serializable
enum class TotalsSide {
    CONSUMPTION,
    PRODUCTION,
    USE,
    SOURCE,
    IMPORT,
    EXPORT,
}

@JsExport
@Serializable
data class TotalsPeriodTotal(
    val period: TotalsPeriod,
    val split: TotalsSplit,
    val sides: Array<TotalsSideTotal> = emptyArray(),
)

@JsExport
@Serializable
data class TotalsSideTotal(
    val side: TotalsSide,
    val parts: Array<TotalsPart> = emptyArray(),
) {
    val total_MWh: Double
        get() = parts.sumOf { it.value_MWh }

    val shares_pct: Array<Double>
        get() {
            val total = total_MWh
            return parts.map { if (total > 0.0) it.value_MWh / total * 100.0 else 0.0 }.toTypedArray()
        }
}

@JsExport
@Serializable
enum class TotalsItem {
    LOCALLY_GENERATED,
    EXTERNAL_SOURCES,
    LOCALLY_USED,
    RETURNED_TO_GRID,
    AMBIENT_HEAT,
}

/** One part of a side: a device, a carrier, the losses of a carrier, or one of the fixed items. */
@JsExport
@Serializable
sealed interface TotalsPart {
    val value_MWh: Double

    val kind: String
        get() = when (this) {
            is Device -> "device"
            is Carrier -> "carrier"
            is Losses -> "losses"
            is Item -> "item"
        }

    val key: String
        get() = when (this) {
            is Device -> device.name
            is Carrier -> carrier.name
            is Losses -> carrier.name
            is Item -> item.name
        }

    @Serializable
    @SerialName("device")
    data class Device(val device: AssetFlowCategory, override val value_MWh: Double = 0.0) : TotalsPart

    @Serializable
    @SerialName("carrier")
    data class Carrier(val carrier: EnergyCarrier, override val value_MWh: Double = 0.0) : TotalsPart

    @Serializable
    @SerialName("losses")
    data class Losses(val carrier: EnergyCarrier, override val value_MWh: Double = 0.0) : TotalsPart

    @Serializable
    @SerialName("item")
    data class Item(val item: TotalsItem, override val value_MWh: Double = 0.0) : TotalsPart
}

/** The Netbelasting heatmap — per month and hour of the day, the strongest net quarter hour. */
@JsExport
@Serializable
data class NetLoadHeatmap(
    val cells: Array<NetLoadHeatmapCell> = emptyArray(),
    val samplesExpected: Int = 0,
    val scales: Array<NetLoadHeatmapScale> = emptyArray(),
) {
    val samplesUsed: Int
        get() = cells.sumOf { it.samples }

    val strongestOfftake: NetLoadHeatmapCell?
        get() = cells.filter { it.samples > 0 && it.value_kW >= 0.0 }.maxByOrNull { it.value_kW }

    val strongestFeedin: NetLoadHeatmapCell?
        get() = cells.filter { it.samples > 0 && it.value_kW < 0.0 }.minByOrNull { it.value_kW }

    val largestPeak_kW: Double
        get() = maxOf(strongestOfftake?.value_kW ?: 0.0, -(strongestFeedin?.value_kW ?: 0.0))

    val householdConnection_kW: Double
        get() = NET_LOAD_HEATMAP_HOUSEHOLD_CONNECTION_KW
}

private const val NET_LOAD_HEATMAP_HOUSEHOLD_CONNECTION_KW = 5.0

@JsExport
@Serializable
enum class NetLoadHeatmapScale {
    LARGEST_PEAK,
    GRID_CAPACITY,
    HOUSEHOLD,
}

@JsExport
@Serializable
data class NetLoadHeatmapCell(
    val month: Int,
    val hour: Int,
    val value_kW: Double = 0.0,
    val samples: Int = 0,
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
    IMPORT_IRON_POWDER,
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
enum class CapexMaintenanceAssetType {
    STORAGE_ELECTRIC,
    PHOTOVOLTAIC,
    HEAT_PUMP_AIR,
    HEAT_PUMP_GROUND,
    HEAT_PUMP_WATER,
    PHOTOTHERMAL,
    WINDMILL,
    ELECTROLYSER,
    HYDROGEN_STORAGE,
    STORAGE_HEAT,
    STORAGE_HEAT_ATES,
    STORAGE_GAS,
    FUEL_CELL,
    DIESEL_GENERATOR,
    METHANE_GENERATOR,
    GAS_BURNER,
    HYDROGEN_BURNER,
    IRON_POWDER_BURNER,
    HEAT_DELIVERY_SET,
    METHANE_CHP,
    AIR_CONDITIONER,
    ELECTRIC_VEHICLE,
    ELECTRIC_VAN,
    ELECTRIC_TRUCK,
    HYDROGEN_VEHICLE,
    HYDROGEN_VAN,
    HYDROGEN_TRUCK,
    PETROLEUM_FUEL_VEHICLE,
    PETROLEUM_FUEL_VAN,
    PETROLEUM_FUEL_TRUCK,
}

/**
 * The amounts of one asset type over its own lifetime, or of several together. Not sent: the CAPEX
 * and maintenance type makes it.
 */
@JsExport
class CapexMaintenanceAmounts(
    val lifetime_yr: Double?,
    val investment: ComparedAmount,
    val maintenancePerYear: ComparedAmount,
    val costsPerYear_eurpyr: Double?,
) {
    val costsOverLifetime_eur: Double?
        get() = if (costsPerYear_eurpyr == null || lifetime_yr == null) null else (costsPerYear_eurpyr * lifetime_yr).finiteOrNull()

    /** The costs of every year: the investment at the start, and the costs to keep running in each year after it. */
    val yearlyCosts_eur: Array<Double>
        get() = costsPerYearOf(lifetime_yr, investment.scenario_eur ?: 0.0, maintenancePerYear.scenario_eur ?: 0.0)

    val cumulativeCosts_eur: Array<Double>
        get() = addedUp(yearlyCosts_eur)
}

/** What the scenario adds as investment against the current situation, and when it is earned back. Not sent. */
@JsExport
class CapexMaintenancePayback(
    val addedInvestment_eur: Double,
    private val addedMaintenancePerYear_eurpyr: Double,
    private val savingOnEnergyAndConnection_eurpyr: Double,
) {
    /** What is left of the saving on energy and connection once the assets' added running costs are paid. */
    val savingPerYear_eurpyr: Double
        get() = savingOnEnergyAndConnection_eurpyr - addedMaintenancePerYear_eurpyr

    val paybackTime_yr: Double?
        get() = if (addedInvestment_eur <= 0.0) {
            if (savingPerYear_eurpyr >= 0.0) 0.0 else null
        } else if (savingPerYear_eurpyr > 0.0) {
            (addedInvestment_eur / savingPerYear_eurpyr).finiteOrNull()
        } else {
            null
        }

    val returnPerYear_fr: Double?
        get() = if (addedInvestment_eur > 0.0) (savingPerYear_eurpyr / addedInvestment_eur).finiteOrNull() else null

    val years_yr: Double
        get() = YEARS_OF_ALL_ASSETS

    val returnOverLifetime_fr: Double?
        get() = if (addedInvestment_eur > 0.0) {
            ((savingPerYear_eurpyr * YEARS_OF_ALL_ASSETS - addedInvestment_eur) / addedInvestment_eur).finiteOrNull()
        } else {
            null
        }
}

@JsExport
@Serializable
data class CapexMaintenanceAsset(
    val asset: CapexMaintenanceAssetType,
    val count: Double? = null,
    val lifetime_yr: Double? = null,
    val investment_eur: Double = 0.0,
    val maintenancePerYear_eurpyr: Double = 0.0,
    val currentSituationInvestment_eur: Double? = null,
    val currentSituationMaintenancePerYear_eurpyr: Double? = null,
    val capacity_kW: Double? = null,
    val investmentPerAsset_eur: Double? = null,
    val investmentPerKW_eurpkW: Double? = null,
    val maintenancePerAsset_eurpyr: Double? = null,
    val maintenancePerKW_eurpkWpyr: Double? = null,
    val storageCapacity_kWh: Double? = null,
    val investmentPerKWh_eurpkWh: Double? = null,
    val maintenancePerKWh_eurpkWhpyr: Double? = null,
) {
    /** The costs of a year with the investment spread over the lifetime. */
    val costsPerYear_eurpyr: Double?
        get() = if (lifetime_yr == null) null else (investment_eur / lifetime_yr + maintenancePerYear_eurpyr).finiteOrNull()

    val amounts: CapexMaintenanceAmounts
        get() = CapexMaintenanceAmounts(
            lifetime_yr,
            ComparedAmount(investment_eur, currentSituationInvestment_eur, higherIsBetter = null),
            ComparedAmount(maintenancePerYear_eurpyr, currentSituationMaintenancePerYear_eurpyr, higherIsBetter = false),
            costsPerYear_eurpyr,
        )

    internal fun withVat(vat_fr: Double): CapexMaintenanceAsset = copy(
        investment_eur = investment_eur * (1 + vat_fr),
        maintenancePerYear_eurpyr = maintenancePerYear_eurpyr * (1 + vat_fr),
        currentSituationInvestment_eur = currentSituationInvestment_eur?.let { it * (1 + vat_fr) },
        currentSituationMaintenancePerYear_eurpyr = currentSituationMaintenancePerYear_eurpyr?.let { it * (1 + vat_fr) },
        investmentPerAsset_eur = investmentPerAsset_eur?.let { it * (1 + vat_fr) },
        investmentPerKW_eurpkW = investmentPerKW_eurpkW?.let { it * (1 + vat_fr) },
        maintenancePerAsset_eurpyr = maintenancePerAsset_eurpyr?.let { it * (1 + vat_fr) },
        maintenancePerKW_eurpkWpyr = maintenancePerKW_eurpkWpyr?.let { it * (1 + vat_fr) },
        investmentPerKWh_eurpkWh = investmentPerKWh_eurpkWh?.let { it * (1 + vat_fr) },
        maintenancePerKWh_eurpkWhpyr = maintenancePerKWh_eurpkWhpyr?.let { it * (1 + vat_fr) },
    )
}

/**
 * The asset types are sent once, and the ticked ones are added up here.
 */
@JsExport
@Serializable
data class CapexMaintenance(
    val assets: Array<CapexMaintenanceAsset> = emptyArray(),
    val vat_fr: Double = 0.0,
) {
    fun variant(vat: EnergyCostVat): CapexMaintenance =
        if (vat == EnergyCostVat.INCLUDING_VAT) CapexMaintenance(assets.map { it.withVat(vat_fr) }.toTypedArray(), vat_fr) else this

    /** The ticked asset types together. They have no lifetime in common, so the amounts over a lifetime stay empty. */
    fun tickedAssets(ticked: Array<CapexMaintenanceAssetType>): CapexMaintenanceAmounts {
        val chosen = assets.filter { ticked.contains(it.asset) }
        val compared = assets.any { it.currentSituationInvestment_eur != null }
        return CapexMaintenanceAmounts(
            null,
            ComparedAmount(
                chosen.sumOf { it.investment_eur },
                if (compared) chosen.sumOf { it.currentSituationInvestment_eur ?: 0.0 } else null,
                higherIsBetter = null,
            ),
            ComparedAmount(
                chosen.sumOf { it.maintenancePerYear_eurpyr },
                if (compared) chosen.sumOf { it.currentSituationMaintenancePerYear_eurpyr ?: 0.0 } else null,
                higherIsBetter = false,
            ),
            chosen.sumOf { it.costsPerYear_eurpyr ?: 0.0 },
        )
    }
}

/** The years the return over the lifetime of all asset types together is looked at. */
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
    CUMULATIVE,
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

    internal fun withVat(vat_fr: Double): ConnectionCostPartAmounts = copy(
        monthly_eur = monthly_eur.map { it * (1 + vat_fr) }.toTypedArray(),
        currentSituation_eur = currentSituation_eur?.let { it * (1 + vat_fr) },
    )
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

    internal fun withVat(vat_fr: Double): ConnectionCostBasis = copy(
        contractFixedAmount_eurpyr = contractFixedAmount_eurpyr?.let { it * (1 + vat_fr) },
        contractPrice_eurpkWpyr = contractPrice_eurpkWpyr?.let { it * (1 + vat_fr) },
        transportPrice_eurpkWh = transportPrice_eurpkWh?.let { it * (1 + vat_fr) },
        peakPrice_eurpkWpmonth = peakPrice_eurpkWpmonth?.let { it * (1 + vat_fr) },
    )
}

/** The amounts are sent without btw. The variant with btw is worked out here from the rate. */
@JsExport
@Serializable
data class ConnectionCosts(
    val billing: ConnectionCostBilling,
    val parts: Array<ConnectionCostPartAmounts> = emptyArray(),
    val basis: ConnectionCostBasis = ConnectionCostBasis(),
    val smallConnectionCount: Int? = null,
    val smallConnections_eur: Double? = null,
    val vat_fr: Double = 0.0,
) {
    fun variant(vat: EnergyCostVat): ConnectionCosts =
        if (vat == EnergyCostVat.INCLUDING_VAT) {
            copy(
                parts = parts.map { it.withVat(vat_fr) }.toTypedArray(),
                basis = basis.withVat(vat_fr),
                smallConnections_eur = smallConnections_eur?.let { it * (1 + vat_fr) },
            )
        } else {
            this
        }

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
data class TotalCosts(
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
) {
    fun variant(vat: EnergyCostVat): TotalCosts =
        if (vat == EnergyCostVat.INCLUDING_VAT) {
            copy(
                energy_eurpyr = energy_eurpyr?.let { it + (energyVat_eurpyr ?: 0.0) },
                connection_eurpyr = connection_eurpyr?.let { it + (connectionVat_eurpyr ?: 0.0) },
                capexMaintenance_eurpyr = capexMaintenance_eurpyr?.let { it + (capexMaintenanceVat_eurpyr ?: 0.0) },
                total_eurpyr = total_eurpyr?.let { it + (energyVat_eurpyr ?: 0.0) + (connectionVat_eurpyr ?: 0.0) + (capexMaintenanceVat_eurpyr ?: 0.0) },
                energyVat_eurpyr = 0.0,
                capexMaintenanceVat_eurpyr = 0.0,
                connectionVat_eurpyr = 0.0,
            )
        } else {
            this
        }

    val payback: CapexMaintenancePayback?
        get() = if (savingOnEnergyAndConnection_eurpyr == null || addedInvestment_eur == null || addedMaintenancePerYear_eurpyr == null) {
            null
        } else {
            CapexMaintenancePayback(addedInvestment_eur, addedMaintenancePerYear_eurpyr, savingOnEnergyAndConnection_eurpyr)
        }
}

@JsExport
@Serializable
enum class CostRun {
    ORIGINAL,
    CURRENT,
    CURRENT_WITH_GTO,
}

@JsExport
@Serializable
data class TotalCostsOverTime(
    val run: CostRun,
    val investment_eur: Double = 0.0,
    val energy_eurpyr: Double = 0.0,
    val connection_eurpyr: Double? = null,
    val maintenance_eurpyr: Double = 0.0,
    val investmentVat_eur: Double = 0.0,
    val energyVat_eurpyr: Double = 0.0,
    val maintenanceVat_eurpyr: Double = 0.0,
    val connectionVat_eurpyr: Double = 0.0,
) {
    fun variant(vat: EnergyCostVat): TotalCostsOverTime =
        if (vat == EnergyCostVat.INCLUDING_VAT) {
            copy(
                investment_eur = investment_eur + investmentVat_eur,
                energy_eurpyr = energy_eurpyr + energyVat_eurpyr,
                connection_eurpyr = connection_eurpyr?.let { it + connectionVat_eurpyr },
                maintenance_eurpyr = maintenance_eurpyr + maintenanceVat_eurpyr,
                investmentVat_eur = 0.0,
                energyVat_eurpyr = 0.0,
                maintenanceVat_eurpyr = 0.0,
                connectionVat_eurpyr = 0.0,
            )
        } else {
            this
        }

    val costsPerYear_eurpyr: Double
        get() = energy_eurpyr + (connection_eurpyr ?: 0.0) + maintenance_eurpyr

    val cumulativeCosts_eur: Array<Double>
        get() = cumulativeCostsOver_eur(YEARS_OF_ALL_ASSETS)

    fun cumulativeCostsOver_eur(years_yr: Double): Array<Double> = addedUp(costsPerYearOf(years_yr, investment_eur, costsPerYear_eurpyr))

    fun payback(against: TotalCostsOverTime): CapexMaintenancePayback =
        CapexMaintenancePayback(
            investment_eur - against.investment_eur,
            maintenance_eurpyr - against.maintenance_eurpyr,
            against.energy_eurpyr + (against.connection_eurpyr ?: 0.0) - energy_eurpyr - (connection_eurpyr ?: 0.0),
        )

    fun paybackTime_yr(against: TotalCostsOverTime): Double? = payback(against).paybackTime_yr
}

/**
 * The cost block of a scope. `tariffsAvailable` is false where the project has no grid-operator tariff engine.
 *
 * `energy` and `capexMaintenance` exist at every scope. [connection] exists for one connection and for the group of
 * an energy hub, [total] for one connection only. They are null everywhere else and the scope block names
 * them in `notApplicable`.
 */
@JsExport
@Serializable
data class Costs(
    val tariffsAvailable: Boolean = false,
    val currentSituation: CurrentSituation = CurrentSituation.NOT_KEPT,
    val energy: EnergyCosts? = null,
    val capexMaintenance: CapexMaintenance? = null,
    val connection: ConnectionCosts? = null,
    val total: TotalCosts? = null,
    val connectionGto: ConnectionCosts? = null,
    val totalGto: TotalCosts? = null,
    val totalOverTime: Array<TotalCostsOverTime> = emptyArray(),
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
    val originalPeakDelivery_kW: Double? = null,
    val originalPeakFeedin_kW: Double? = null,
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
    val selfConsumption_fr: Double? = null,
    val offtakeLoad_fr: Double? = null,
    val feedinLoad_fr: Double? = null,
    val peakDelivery_kW: Double? = null,
    val peakFeedin_kW: Double? = null,
    val originalPeakDelivery_kW: Double? = null,
    val originalPeakFeedin_kW: Double? = null,
) {
    val load_fr: Double? get() = largerLoad_fr(offtakeLoad_fr, feedinLoad_fr)
}

private fun largerLoad_fr(offtake_fr: Double?, feedin_fr: Double?): Double? =
    if (offtake_fr == null) feedin_fr else if (feedin_fr == null) offtake_fr else maxOf(offtake_fr, feedin_fr)
