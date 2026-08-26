package energy.lux.service

import energy.lux.dto.AssetFlow
import energy.lux.dto.Batteries
import energy.lux.dto.BatteryWeek
import energy.lux.dto.CapexOpex
import energy.lux.dto.CapexOpexAsset
import energy.lux.dto.Co2Carrier
import energy.lux.dto.Co2Totals
import energy.lux.dto.ConnectionCosts
import energy.lux.dto.Costs
import energy.lux.dto.DurationCurve
import energy.lux.dto.EnergyCostCarrier
import energy.lux.dto.EnergyCosts
import energy.lux.dto.GridConnectionSummary
import energy.lux.dto.GtoTotals
import energy.lux.dto.MemberSlices
import energy.lux.dto.NetLoad
import energy.lux.dto.ResultsData
import energy.lux.dto.ResultsKpis
import energy.lux.dto.ResultsScope
import energy.lux.dto.ResultsTimeParameters
import energy.lux.dto.SankeyTotals
import energy.lux.dto.SimultaneityTotals
import energy.lux.dto.TotalCosts
import energy.lux.dto.WeekFlow
import energy.lux.dto.WeekSlice

/**
 * `RapidRunSerializer`'s untyped payload -> the typed [ResultsData] wire contract.
 *
 * The serializer stays the ONE place the engine's accumulators are read; this file only gives that reading a
 * shape. Keeping the two apart is deliberate: the serializer also feeds the legacy `GET /results` (which the
 * map and the scope screens still use), so it must not move while the results column migrates.
 *
 * Every read is total — a missing or wrongly-typed key yields the DTO's default rather than an exception, so
 * one absent block (a dataset with no batteries, an engine that does not serialize costs) degrades to "no
 * data" in the panel instead of a 500 for the whole column.
 */
object ResultsDataMapper {

    fun toResultsData(payload: Map<*, *>, scenario: String, scope: ResultsScope): ResultsData = ResultsData(
        scope = scope,
        scenario = scenario,
        engineVersion = payload.str("engineVersion") ?: "",
        timeParameters = timeParameters(payload.child("timeParameters")),
        kpis = kpis(payload.child("kpis")),
        yearBalance_kW = payload.series("yearBalance_kW") ?: emptyArray(),
        summerWeek = weekSlice(payload.child("summerWeek")),
        winterWeek = weekSlice(payload.child("winterWeek")),
        sankey = sankey(payload.child("sankey")),
        netLoad = netLoad(payload.child("netLoad")),
        batteries = payload.child("batteries")?.let(::batteries),
        co2 = payload.child("co2")?.let(::co2),
        costs = payload.child("costs")?.let(::costs),
        assetFlows = payload.children("assetFlows").map(::assetFlow).toTypedArray(),
        gto = payload.child("gto")?.let(::gto),
        gelijktijdigheid = payload.child("gelijktijdigheid")?.let(::simultaneity),
        gridConnections = payload.children("gridConnections").map(::gridConnection).toTypedArray(),
        members = payload.children("members").map(::memberSlices).toTypedArray(),
    )

    // ---- blocks ------------------------------------------------------------------------------------------

    private fun timeParameters(m: Map<*, *>?): ResultsTimeParameters = ResultsTimeParameters(
        timeStep_h = m.num("timeStep_h") ?: 0.25,
        runStartTime_h = m.num("runStartTime_h") ?: 0.0,
        runEndTime_h = m.num("runEndTime_h") ?: 0.0,
        steps = m.int("steps") ?: 0,
    )

    private fun kpis(m: Map<*, *>?): ResultsKpis = ResultsKpis(
        totalEnergyProduced_MWh = m.num("totalEnergyProduced_MWh"),
        totalEnergyConsumed_MWh = m.num("totalEnergyConsumed_MWh"),
        totalEnergyImport_MWh = m.num("totalEnergyImport_MWh"),
        totalEnergyExport_MWh = m.num("totalEnergyExport_MWh"),
        totalEnergyCurtailed_MWh = m.num("totalEnergyCurtailed_MWh"),
        totalElectricityProduced_MWh = m.num("totalElectricityProduced_MWh"),
        totalElectricityConsumed_MWh = m.num("totalElectricityConsumed_MWh"),
        totalElectricitySelfConsumed_MWh = m.num("totalElectricitySelfConsumed_MWh"),
        individualSelfConsumption_fr = m.num("individualSelfConsumption_fr"),
        collectiveSelfConsumption_fr = m.num("collectiveSelfConsumption_fr"),
        individualSelfSufficiency_fr = m.num("individualSelfSufficiency_fr"),
        totalEnergySelfConsumed_MWh = m.num("totalEnergySelfConsumed_MWh"),
        modelSelfConsumption_fr = m.num("modelSelfConsumption_fr"),
        modelSelfSufficiency_fr = m.num("modelSelfSufficiency_fr"),
        batteryStoredEnergyDelta_MWh = m.num("batteryStoredEnergyDelta_MWh"),
        energyBalanceClosure_MWh = m.num("energyBalanceClosure_MWh"),
    )

    private fun weekSlice(m: Map<*, *>?): WeekSlice = WeekSlice(
        production_kW = m.series("production_kW"),
        consumption_kW = m.series("consumption_kW"),
        flows = m.children("flows").map(::weekFlow).toTypedArray(),
    )

    private fun weekFlow(m: Map<*, *>): WeekFlow = WeekFlow(
        category = m.str("category") ?: "",
        series_kW = m.series("series_kW") ?: emptyArray(),
    )

    /**
     * One coop member. `label` falls back to the id here as well as on the serializer side: the DTO promises
     * the frontend a non-blank legend name, and a promise that only one of two writers keeps is not a promise.
     */
    private fun memberSlices(m: Map<*, *>?): MemberSlices {
        val id = m.str("id") ?: ""
        return MemberSlices(
            id = id,
            label = m.str("label")?.takeIf { it.isNotBlank() } ?: id,
            summerWeek = weekSlice(m.child("summerWeek")),
            winterWeek = weekSlice(m.child("winterWeek")),
        )
    }

    private fun sankey(m: Map<*, *>?): SankeyTotals = SankeyTotals(
        selfConsumed_MWh = m.num("selfConsumed_MWh"),
        importElectricity_MWh = m.num("importElectricity_MWh"),
        importMethane_MWh = m.num("importMethane_MWh"),
        importPetroleum_MWh = m.num("importPetroleum_MWh"),
        importHeat_MWh = m.num("importHeat_MWh"),
        importHydrogen_MWh = m.num("importHydrogen_MWh"),
        exportElectricity_MWh = m.num("exportElectricity_MWh"),
        exportHydrogen_MWh = m.num("exportHydrogen_MWh"),
    )

    private fun curve(m: Map<*, *>?): DurationCurve = DurationCurve(
        kW = m.series("kW"),
        hours = m.num("hours") ?: 0.0,
    )

    private fun netLoad(m: Map<*, *>?): NetLoad = NetLoad(
        total = curve(m?.child("total")),
        summer = curve(m?.child("summer")),
        winter = curve(m?.child("winter")),
        daytime = curve(m?.child("daytime")),
        nighttime = curve(m?.child("nighttime")),
        weekday = curve(m?.child("weekday")),
        weekend = curve(m?.child("weekend")),
        contractedDeliveryCapacity_kW = m.num("contractedDeliveryCapacity_kW"),
        contractedFeedinCapacity_kW = m.num("contractedFeedinCapacity_kW"),
        deliveryCapacityKnown = m.bool("deliveryCapacityKnown") ?: false,
        feedinCapacityKnown = m.bool("feedinCapacityKnown") ?: false,
        peakDelivery_kW = m.num("peakDelivery_kW"),
        peakFeedin_kW = m.num("peakFeedin_kW"),
        growthFactor_fr = m.num("growthFactor_fr"),
        requiredBatteryCapacity_kWh = m.num("requiredBatteryCapacity_kWh"),
    )

    private fun batteryWeek(m: Map<*, *>?): BatteryWeek? = m?.let {
        BatteryWeek(
            label = it.str("label"),
            weekStart_h = it.num("weekStart_h"),
            soc_fr = it.series("soc_fr"),
            balance_kW = it.series("balance_kW"),
            deliveryCapacity_kW = it.series("deliveryCapacity_kW"),
            feedinCapacity_kW = it.series("feedinCapacity_kW"),
        )
    }

    private fun batteries(m: Map<*, *>): Batteries = Batteries(
        capacity_MWh = m.num("capacity_MWh"),
        socYear_fr = m.series("socYear_fr"),
        socResolution_h = m.num("socResolution_h"),
        cyclesTotal = m.num("cyclesTotal"),
        cyclesSummerWeek = m.num("cyclesSummerWeek"),
        cyclesWinterWeek = m.num("cyclesWinterWeek"),
        lifetime_yr = m.num("lifetime_yr"),
        summerWeek = batteryWeek(m.child("summerWeek")),
        winterWeek = batteryWeek(m.child("winterWeek")),
    )

    private fun co2(m: Map<*, *>): Co2Totals = Co2Totals(
        carriers = m.children("carriers").map {
            Co2Carrier(
                carrier = it.str("carrier") ?: "",
                monthly_kg = it.series("monthly_kg"),
                total_kg = it.num("total_kg"),
            )
        }.toTypedArray(),
    )

    private fun energyCosts(m: Map<*, *>): EnergyCosts = EnergyCosts(
        carriers = m.children("carriers").map {
            EnergyCostCarrier(
                carrier = it.str("carrier") ?: "",
                monthlyImport_eur = it.series("monthlyImport_eur"),
                monthlyExport_eur = it.series("monthlyExport_eur"),
                totalImport_eur = it.num("totalImport_eur"),
                totalExport_eur = it.num("totalExport_eur"),
            )
        }.toTypedArray(),
    )

    private fun capexOpex(m: Map<*, *>): CapexOpex = CapexOpex(
        assets = m.children("assets").map {
            CapexOpexAsset(
                asset = it.str("asset") ?: "",
                count = it.num("count"),
                capacity_kW = it.num("capacity_kW"),
                lifetime_yr = it.num("lifetime_yr"),
                capex_eurpyr = it.num("capex_eurpyr"),
                opex_eurpyr = it.num("opex_eurpyr"),
            )
        }.toTypedArray(),
    )

    private fun connectionCosts(m: Map<*, *>): ConnectionCosts = ConnectionCosts(
        physical_eurpyr = m.num("physical_eurpyr"),
        contract_eurpyr = m.num("contract_eurpyr"),
        transport_eur = m.num("transport_eur"),
        peak_eur = m.num("peak_eur"),
        total_eur = m.num("total_eur"),
        monthlyPhysical_eur = m.num("monthlyPhysical_eur"),
        monthlyContract_eur = m.num("monthlyContract_eur"),
        monthlyTransport_eur = m.series("monthlyTransport_eur"),
        monthlyPeak_eur = m.series("monthlyPeak_eur"),
    )

    private fun totalCosts(m: Map<*, *>): TotalCosts = TotalCosts(
        energy_eurpyr = m.num("energy_eurpyr"),
        connection_eurpyr = m.num("connection_eurpyr"),
        capexOpex_eurpyr = m.num("capexOpex_eurpyr"),
        total_eurpyr = m.num("total_eurpyr"),
    )

    private fun costs(m: Map<*, *>): Costs = Costs(
        tariffsAvailable = m.bool("tariffsAvailable") ?: false,
        energy = m.child("energy")?.let(::energyCosts),
        capexOpex = m.child("capexOpex")?.let(::capexOpex),
        // GRIDCONNECTION scope only; absent everywhere else, where the scope block says so in notApplicable.
        connection = m.child("connection")?.let(::connectionCosts),
        total = m.child("total")?.let(::totalCosts),
    )

    private fun assetFlow(m: Map<*, *>): AssetFlow = AssetFlow(
        category = m.str("category") ?: "",
        integral_MWh = m.num("integral_MWh"),
        series_kW = m.series("series_kW") ?: emptyArray(),
        resolution_h = m.num("resolution_h"),
        full = m.bool("full") ?: false,
    )

    private fun gto(m: Map<*, *>): GtoTotals = GtoTotals(
        hasOriginalRun = m.bool("hasOriginalRun") ?: false,
        scope = m.str("scope") ?: "",
        memberCount = m.int("memberCount") ?: 0,
        gtoDelivery_kW = m.num("gtoDelivery_kW"),
        gtoFeedin_kW = m.num("gtoFeedin_kW"),
        peakIndividualDelivery_kW = m.num("peakIndividualDelivery_kW"),
        peakIndividualFeedin_kW = m.num("peakIndividualFeedin_kW"),
        peakCollectiveDelivery_kW = m.num("peakCollectiveDelivery_kW"),
        peakCollectiveFeedin_kW = m.num("peakCollectiveFeedin_kW"),
        contractedDelivery_kW = m.num("contractedDelivery_kW"),
        contractedFeedin_kW = m.num("contractedFeedin_kW"),
    )

    private fun simultaneity(m: Map<*, *>): SimultaneityTotals = SimultaneityTotals(
        productionTotal_MWh = m.num("productionTotal_MWh"),
        import_MWh = m.num("import_MWh"),
        export_MWh = m.num("export_MWh"),
        totalCustomerDelivery_MWh = m.num("totalCustomerDelivery_MWh"),
        batteryPresent = m.bool("batteryPresent") ?: false,
    )

    private fun gridConnection(m: Map<*, *>): GridConnectionSummary = GridConnectionSummary(
        id = m.str("id") ?: "",
        scope = m.str("scope") ?: "",
        active = m.bool("active") ?: false,
        type = m.str("type"),
        produced_MWh = m.num("produced_MWh"),
        consumed_MWh = m.num("consumed_MWh"),
        import_MWh = m.num("import_MWh"),
        export_MWh = m.num("export_MWh"),
        peakDelivery_kW = m.num("peakDelivery_kW"),
        peakFeedin_kW = m.num("peakFeedin_kW"),
    )

    // ---- total readers -----------------------------------------------------------------------------------
    // The payload is Map<String,Object> built by hand, so every value is Any?. These keep the mapping above
    // free of casts and make "key absent" and "key present but null" the same, non-fatal thing.

    private fun Map<*, *>?.child(key: String): Map<*, *>? = this?.get(key) as? Map<*, *>

    private fun Map<*, *>?.children(key: String): List<Map<*, *>> =
        (this?.get(key) as? List<*>)?.filterIsInstance<Map<*, *>>() ?: emptyList()

    private fun Map<*, *>?.str(key: String): String? = this?.get(key) as? String

    private fun Map<*, *>?.bool(key: String): Boolean? = this?.get(key) as? Boolean

    private fun Map<*, *>?.int(key: String): Int? = (this?.get(key) as? Number)?.toInt()

    /** Non-finite reads as absent — the same contract `RapidRunSerializer.putD` already applies to scalars. */
    private fun Map<*, *>?.num(key: String): Double? =
        (this?.get(key) as? Number)?.toDouble()?.takeIf { it.isFinite() }

    private fun Map<*, *>?.series(key: String): Array<Double>? = when (val v = this?.get(key)) {
        is DoubleArray -> v.toTypedArray()
        is List<*> -> Array(v.size) { i -> (v[i] as? Number)?.toDouble() ?: 0.0 }
        else -> null
    }
}
