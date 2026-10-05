package energy.lux.service

import energy.lux.dto.*
import energy.lux.engine.dataclasses.J_AssetsMetaData
import energy.lux.engine.dataclasses.J_RapidRunData
import energy.lux.engine.dataclasses.J_TimeParameters
import energy.lux.engine.optionlists.OL_AssetFlowCategories
import energy.lux.engine.optionlists.OL_EnergyCarriers
import energy.lux.mapper.ResultsBuilder
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Validates strongly typed mapping from [ResultsResponse] -> [ResultsData].
 */
class ResultsDataMapperTest {

    private val SCENARIO_UUID = "11111111-1111-1111-1111-111111111111"

    private fun fullPayload(): ResultsResponse = ResultsResponse(
        engineVersion = "zero-headless-phase2",
        timeParameters = TimeParametersDto(
            timeStep_h = 0.25, runStartTime_h = 0.0, runEndTime_h = 8760.0, steps = 35040, startYear = 2023,
        ),
        kpis = ResultsKpisDto(
            totalElectricityConsumed_MWh = 1234.5,
            totalElectricityProduced_MWh = 678.9,
            collectiveSelfConsumption_fr = 0.42,
            modelSelfSufficiency_fr = null,
        ),
        yearBalance_kW = listOf(10.0, -5.0, 0.0),
        yearBalanceDaily_kW = listOf(2.5, -1.0),
        summerWeek = WeekSliceDto(
            production_kW = listOf(1.0, 2.0),
            consumption_kW = null,
            flows = listOf(
                WeekFlowDto(category = "pvProductionElectric_kW", series_kW = listOf(1.0, 2.0))
            ),
        ),
        winterWeek = WeekSliceDto(production_kW = null, consumption_kW = listOf(3.0)),
        sankey = SankeyDto(selfConsumed_MWh = 100.0, importElectricity_MWh = 50.0),
        netLoad = NetLoadDto(
            total = LoadCurveDto(kW = listOf(9.0, 1.0, -2.0), hours = 8759.75),
            winter = LoadCurveDto(kW = listOf(8.0), hours = 167.75),
            contractedDeliveryCapacity_kW = 400.0,
            deliveryCapacityKnown = true,
            feedinCapacityKnown = false,
            peakDelivery_kW = 9.0,
        ),
        co2 = Co2Dto(
            carriers = listOf(Co2CarrierDto(carrier = "ELECTRICITY", monthly_kg = listOf(1.0, 2.0), total_kg = 3.0)),
        ),
        costs = ModelCostsDto(
            tariffsAvailable = true,
            energy = EnergyCostsDto(
                carriers = listOf(
                    EnergyCostCarrierDto(carrier = "ELECTRICITY", monthlyImport_eur = listOf(7.0), totalImport_eur = 7.0),
                ),
            ),
            capexOpex = CapexOpexDto(
                assets = listOf(CapexOpexAssetDto(asset = "SOLAR_PANELS", count = 3.0, capex_eurpyr = 11.0)),
            ),
            connection = ConnectionCostsDto(total_eur = 1000.0, monthlyTransport_eur = listOf(25.0, 25.0)),
            total = TotalCostsDto(total_eurpyr = 1010.0),
        ),
        assetFlows = listOf(
            AssetFlowDto(
                category = "pvProductionElectric_kW",
                integral_MWh = 678.9,
                series_kW = listOf(10.0, 20.0),
                resolution_h = 0.25,
                full = true,
                dailySeries_kW = listOf(15.0),
            ),
            AssetFlowDto(category = "evChargingPower_kW", integral_MWh = 12.0),
        ),
        carrierBalances = listOf(
            CarrierBalanceDto(carrier = "ELECTRICITY", series_kW = listOf(10.0, -5.0, 0.0), resolution_h = 0.25),
            CarrierBalanceDto(carrier = "METHANE", series_kW = listOf(3.0), resolution_h = 24.0),
        ),
        gridConnections = listOf(
            ResultsGridConnectionDto(id = "GC-1", scope = "GRIDCONNECTION", active = true, type = "Company", peakDelivery_kW = 42.0),
            ResultsGridConnectionDto(id = "GC-2", scope = "GRIDCONNECTION", active = false),
        ),
    )

    @Test
    fun mapsEveryBlockOfAFullPayload() {
        val results = ResultsDataMapper.toResultsData(fullPayload(), SCENARIO_UUID, gcScope())

        assertEquals(SCENARIO_UUID, results.scenarioUUID)
        assertEquals("zero-headless-phase2", results.engineVersion)
        assertEquals(35040, results.timeParameters.steps)
        assertEquals(0.25, results.timeParameters.timeStep_h)
        assertEquals(2023, results.timeParameters.startYear)
        assertEquals(1234.5, results.kpis.totalElectricityConsumed_MWh)
        assertNull(results.kpis.modelSelfSufficiency_fr)
        assertEquals(listOf(10.0, -5.0, 0.0), results.yearBalance_kW.toList())
        assertEquals(listOf(2.5, -1.0), results.yearBalanceDaily_kW.toList())
        assertEquals(listOf(1.0, 2.0), results.summerWeek.production_kW?.toList())
        assertNull(results.summerWeek.consumption_kW)
        assertEquals(100.0, results.sankey.selfConsumed_MWh)
        assertEquals(listOf(9.0, 1.0, -2.0), results.netLoad.total.kW?.toList())
        assertEquals(8759.75, results.netLoad.total.hours)
        assertEquals(400.0, results.netLoad.contractedDeliveryCapacity_kW)
        assertTrue(results.netLoad.deliveryCapacityKnown)
        assertFalse(results.netLoad.feedinCapacityKnown)
        assertEquals("ELECTRICITY", results.co2?.carriers?.single()?.carrier)
        assertEquals(3.0, results.co2?.carriers?.single()?.total_kg)
        assertTrue(results.costs?.tariffsAvailable == true)
        assertEquals(7.0, results.costs?.energy?.carriers?.single()?.totalImport_eur)
        assertEquals("SOLAR_PANELS", results.costs?.capexOpex?.assets?.single()?.asset)
        assertEquals(listOf(1.0, 2.0), results.summerWeek.flows.single().series_kW.toList())
        assertEquals("pvProductionElectric_kW", results.summerWeek.flows.single().category)
        assertEquals(2, results.assetFlows.size)
        assertEquals("pvProductionElectric_kW", results.assetFlows[0].category)
        assertEquals(listOf(10.0, 20.0), results.assetFlows[0].series_kW.toList())
        assertEquals(0.25, results.assetFlows[0].resolution_h)
        assertTrue(results.assetFlows[0].full)
        assertEquals(listOf(15.0), results.assetFlows[0].dailySeries_kW.toList())
        assertEquals(0, results.assetFlows[1].series_kW.size)
        assertFalse(results.assetFlows[1].full)
        assertEquals(0, results.assetFlows[1].dailySeries_kW.size)
        assertEquals(listOf("ELECTRICITY", "METHANE"), results.carrierBalances.map { it.carrier })
        assertEquals(listOf(10.0, -5.0, 0.0), results.carrierBalances[0].series_kW.toList())
        assertEquals(0.25, results.carrierBalances[0].resolution_h)
        assertEquals(24.0, results.carrierBalances[1].resolution_h)
        assertEquals(listOf("GC-1", "GC-2"), results.gridConnections.map { it.id })
        assertEquals(42.0, results.gridConnections[0].peakDelivery_kW)
        assertNull(results.gridConnections[1].peakDelivery_kW)
    }

    @Test
    fun absentBlocksBecomeNullsAndDefaultsRatherThanFailures() {
        val results = ResultsDataMapper.toResultsData(ResultsResponse(), null, ResultsScope.ModelScope())

        assertNull(results.scenarioUUID)
        assertEquals(0, results.yearBalance_kW.size)
        assertEquals(0, results.yearBalanceDaily_kW.size)
        assertEquals(0, results.gridConnections.size)
        assertEquals(0, results.assetFlows.size)
        assertEquals(0, results.carrierBalances.size)
        assertNull(results.timeParameters.startYear)
        assertNull(results.co2)
        assertNull(results.costs)
        assertNull(results.kpis.totalElectricityConsumed_MWh)
        assertNull(results.netLoad.total.kW)
        assertEquals(0.0, results.netLoad.total.hours)
        assertEquals(0.25, results.timeParameters.timeStep_h) // the engine's own step, not 0
    }

    @Test
    fun theScopeBlockTravelsWithThePayload() {
        val results = ResultsDataMapper.toResultsData(fullPayload(), SCENARIO_UUID, gcScope())

        assertEquals("GC-1", assertInstanceOf(ResultsScope.ConnectionScope::class.java, results.scope).id)
        // A single connection carries no connection table.
        assertEquals(listOf("gridConnections"), results.scope.notApplicable.toList())
    }

    @Test
    fun theConnectionOnlyCostPairRidesOnTheSameCostBlock() {
        val results = ResultsDataMapper.toResultsData(fullPayload(), SCENARIO_UUID, gcScope())

        assertEquals(1000.0, results.costs?.connection?.total_eur)
        assertEquals(listOf(25.0, 25.0), results.costs?.connection?.monthlyTransport_eur?.toList())
        assertEquals(1010.0, results.costs?.total?.total_eurpyr)
        // and the two blocks every scope has are still there beside them
        assertEquals(7.0, results.costs?.energy?.carriers?.single()?.totalImport_eur)
        assertEquals("SOLAR_PANELS", results.costs?.capexOpex?.assets?.single()?.asset)
    }

    @Test
    fun anAreaPayloadCarriesNoConnectionCostPair() {
        val results = ResultsDataMapper.toResultsData(
            fullPayload().copy(costs = ModelCostsDto(tariffsAvailable = true)),
            "Custom",
            ResultsScope.ModelScope(),
        )

        assertInstanceOf(ResultsScope.ModelScope::class.java, results.scope)
        assertNull(results.costs?.connection)
        assertNull(results.costs?.total)
    }

    @Test
    fun mapsRealRapidRunAssetFlowsTimeSeriesAndWeekFlows() {
        val timeParameters = J_TimeParameters(1.0, 2023, 0.0, 168.0, 26, 2)
        val rapidRunData = J_RapidRunData(timeParameters, true)
        rapidRunData.assetsMetaData = J_AssetsMetaData()
        rapidRunData.initializeAccumulators(
            java.util.EnumSet.of(OL_EnergyCarriers.ELECTRICITY),
            java.util.EnumSet.of(OL_EnergyCarriers.ELECTRICITY),
            java.util.EnumSet.of(OL_EnergyCarriers.ELECTRICITY),
            java.util.EnumSet.of(OL_AssetFlowCategories.pvProductionElectric_kW),
        )
        val flowAcc = rapidRunData.am_assetFlowsAccumulators_kW.get(OL_AssetFlowCategories.pvProductionElectric_kW)
        flowAcc.setTimeStep_h(1.0)
        flowAcc.addStep(100.0)
        flowAcc.addStep(200.0)

        val summerAcc = rapidRunData.am_assetFlowsSummerWeek_kW.get(OL_AssetFlowCategories.pvProductionElectric_kW)
        summerAcc.setTimeStep_h(1.0)
        summerAcc.addStep(50.0)

        val builder = ResultsBuilder()
        val flowsDto = builder.assetFlowsDto(rapidRunData, timeParameters)
        assertEquals(1, flowsDto.size)
        assertEquals(168, flowsDto[0].series_kW?.size)
        assertEquals(100.0, flowsDto[0].series_kW?.get(0))
        assertEquals(200.0, flowsDto[0].series_kW?.get(1))
        assertEquals(1.0, flowsDto[0].resolution_h)
        assertEquals(true, flowsDto[0].full)

        val summerDto = builder.weekSliceDto(
            rapidRunData.am_summerWeekProductionAccumulators_kW,
            rapidRunData.am_summerWeekConsumptionAccumulators_kW,
            rapidRunData.am_assetFlowsSummerWeek_kW,
            rapidRunData,
        )
        assertEquals(1, summerDto.flows.size)
        assertEquals(168, summerDto.flows[0].series_kW?.size)
        assertEquals(50.0, summerDto.flows[0].series_kW?.get(0))

        val resultsResponse = ResultsResponse(
            assetFlows = flowsDto,
            summerWeek = summerDto,
        )
        val resultsData = ResultsDataMapper.toResultsData(resultsResponse, "Custom", ResultsScope.ModelScope())
        assertEquals(1, resultsData.assetFlows.size)
        assertEquals(168, resultsData.assetFlows[0].series_kW.size)
        assertEquals(100.0, resultsData.assetFlows[0].series_kW[0])
        assertEquals(1.0, resultsData.assetFlows[0].resolution_h)
        assertTrue(resultsData.assetFlows[0].full)

        assertEquals(1, resultsData.summerWeek.flows.size)
        assertEquals(168, resultsData.summerWeek.flows[0].series_kW.size)
        assertEquals(50.0, resultsData.summerWeek.flows[0].series_kW[0])
    }

    @Test
    fun theEngineMakesTheDailyAverages() {
        val timeParameters = J_TimeParameters(1.0, 2023, 0.0, 168.0, 26, 2)
        val rapidRunData = J_RapidRunData(timeParameters, true)
        rapidRunData.assetsMetaData = J_AssetsMetaData()
        rapidRunData.initializeAccumulators(
            java.util.EnumSet.of(OL_EnergyCarriers.ELECTRICITY),
            java.util.EnumSet.of(OL_EnergyCarriers.ELECTRICITY),
            java.util.EnumSet.of(OL_EnergyCarriers.ELECTRICITY),
            java.util.EnumSet.of(OL_AssetFlowCategories.pvProductionElectric_kW),
        )
        val flowAcc = rapidRunData.am_assetFlowsAccumulators_kW.get(OL_AssetFlowCategories.pvProductionElectric_kW)
        flowAcc.setTimeStep_h(1.0)
        flowAcc.addStep(100.0)
        flowAcc.addStep(200.0)
        val balanceAcc = rapidRunData.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY)
        balanceAcc.setTimeStep_h(1.0)
        repeat(24) { balanceAcc.addStep(-48.0) }
        repeat(24) { balanceAcc.addStep(12.0) }

        val builder = ResultsBuilder()
        val flowDaily = builder.assetFlowsDto(rapidRunData, timeParameters).single().dailySeries_kW
        assertEquals(listOf(12.5, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0), flowDaily)
        assertEquals(listOf(-48.0, 12.0, 0.0, 0.0, 0.0, 0.0, 0.0), builder.yearBalanceDailyDto(rapidRunData))
        assertNull(builder.yearBalanceDailyDto(null))
    }

    /**
     * The two rules from the AnyLogic export: only carriers the run has, and HEAT only with district heat.
     *
     * `initializeAccumulators` builds every carrier at 24 h and then replaces ELECTRICITY's with a time-step
     * one, so quarter-hourly electricity beside daily-average gas is the normal case — and the case the
     * export splits into its two `Datum` blocks.
     */
    @Test
    fun carrierBalancesFollowTheActiveCarriersAndTheDistrictHeatRule() {
        val timeParameters = J_TimeParameters(1.0, 2023, 0.0, 168.0, 26, 2)
        val carriers = java.util.EnumSet.of(
            OL_EnergyCarriers.ELECTRICITY, OL_EnergyCarriers.METHANE, OL_EnergyCarriers.HEAT,
        )
        val builder = ResultsBuilder()

        val withoutDistrictHeat = J_RapidRunData(timeParameters, true).apply {
            assetsMetaData = J_AssetsMetaData()
            initializeAccumulators(
                carriers, carriers, java.util.EnumSet.of(OL_EnergyCarriers.ELECTRICITY),
                java.util.EnumSet.of(OL_AssetFlowCategories.pvProductionElectric_kW),
            )
        }
        val balances = builder.carrierBalancesDto(withoutDistrictHeat, timeParameters)

        // EC_ORDER minus HEAT: the accumulator exists, but without districtHeatDelivery_kW heat is not a
        // carrier the original offers.
        assertEquals(listOf("ELECTRICITY", "METHANE"), balances.map { it.carrier })
        assertEquals(168, balances[0].series_kW?.size)
        assertEquals(1.0, balances[0].resolution_h)
        assertEquals(7, balances[1].series_kW?.size)
        assertEquals(24.0, balances[1].resolution_h)

        val withDistrictHeat = J_RapidRunData(timeParameters, true).apply {
            assetsMetaData = J_AssetsMetaData()
            initializeAccumulators(
                carriers, carriers, java.util.EnumSet.of(OL_EnergyCarriers.ELECTRICITY),
                java.util.EnumSet.of(OL_AssetFlowCategories.districtHeatDelivery_kW),
            )
        }

        assertEquals(
            listOf("ELECTRICITY", "METHANE", "HEAT"),
            builder.carrierBalancesDto(withDistrictHeat, timeParameters).map { it.carrier },
        )
        assertEquals(0, builder.carrierBalancesDto(null, timeParameters).size)
    }

    /**
     * A run of four weeks in steps of an hour. Every device flow counts up from its own thousand, so each
     * hour of each device is recognisable. The balance is flat with one hour of highest offtake and one hour
     * of highest feed-in.
     */
    private fun fourWeeks(
        deliveryPeak_h: Int,
        feedinPeak_h: Int,
        fullProfile: Boolean = true,
    ): Pair<J_RapidRunData, J_TimeParameters> {
        val timeParameters = J_TimeParameters(1.0, 2023, 0.0, 672.0, 26, 2)
        val rapidRunData = J_RapidRunData(timeParameters, fullProfile)
        rapidRunData.assetsMetaData = J_AssetsMetaData()
        val electricity = java.util.EnumSet.of(OL_EnergyCarriers.ELECTRICITY)
        val firstValueOfFlow = linkedMapOf(
            OL_AssetFlowCategories.fixedConsumptionElectric_kW to 1000.0,
            OL_AssetFlowCategories.evChargingPower_kW to 2000.0,
            OL_AssetFlowCategories.pvProductionElectric_kW to 3000.0,
            OL_AssetFlowCategories.spaceHeating_kW to 4000.0,
        )
        rapidRunData.initializeAccumulators(
            electricity, electricity, electricity, java.util.EnumSet.copyOf(firstValueOfFlow.keys),
        )
        for ((flowCategory, firstValue) in firstValueOfFlow) {
            val flow = rapidRunData.am_assetFlowsAccumulators_kW.get(flowCategory)
            flow.setTimeStep_h(1.0)
            repeat(672) { hour -> flow.addStep(firstValue + hour) }
        }
        val balance = rapidRunData.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY)
        balance.setTimeStep_h(1.0)
        repeat(672) { hour ->
            balance.addStep(
                when (hour) {
                    deliveryPeak_h -> 100.0
                    feedinPeak_h -> -100.0
                    else -> 0.0
                },
            )
        }
        return rapidRunData to timeParameters
    }

    @Test
    fun thePeakWeeksAreCutOutOfTheYearData() {
        val (rapidRunData, timeParameters) = fourWeeks(deliveryPeak_h = 400, feedinPeak_h = 50)
        val builder = ResultsBuilder()

        val windows = builder.peakWindowsDto(rapidRunData)!!
        assertEquals(400.0 - 84.0, windows.deliveryWeekStart_h)
        assertEquals(400.0 - 12.0, windows.deliveryDayStart_h)
        // the highest feed-in is in the first 3.5 days, so its week is the first week of the run
        assertEquals(0.0, windows.feedinWeekStart_h)
        assertEquals(50.0 - 12.0, windows.feedinDayStart_h)

        val year = builder.assetFlowsDto(rapidRunData, timeParameters).associate { it.category to it.series_kW!! }
        val winter = builder.winterWeekDto(rapidRunData)
        val summer = builder.summerWeekDto(rapidRunData)
        assertEquals(year.keys.toList(), winter.flows.map { it.category })
        assertEquals(year.keys.toList(), summer.flows.map { it.category })
        for (flow in winter.flows) {
            assertEquals(year.getValue(flow.category).subList(316, 316 + 168), flow.series_kW)
        }
        for (flow in summer.flows) {
            assertEquals(year.getValue(flow.category).subList(0, 168), flow.series_kW)
        }

        // consumption is the base load plus the EV charging; production is the PV; heating is not electricity
        assertEquals(List(168) { (1000.0 + 316 + it) + (2000.0 + 316 + it) }, winter.consumption_kW)
        assertEquals(List(168) { 3000.0 + 316 + it }, winter.production_kW)
        assertEquals(List(168) { (1000.0 + it) + (2000.0 + it) }, summer.consumption_kW)
        assertEquals(List(168) { 3000.0 + it }, summer.production_kW)
    }

    @Test
    fun withoutAFullYearProfileTheWeeksAreTheEnginesFixedWeeks() {
        val (rapidRunData, _) = fourWeeks(deliveryPeak_h = 400, feedinPeak_h = 50, fullProfile = false)
        val fixedSummerWeek = rapidRunData.am_assetFlowsSummerWeek_kW.get(OL_AssetFlowCategories.pvProductionElectric_kW)
        fixedSummerWeek.setTimeStep_h(1.0)
        fixedSummerWeek.addStep(50.0)
        val builder = ResultsBuilder()

        val summerPv = builder.summerWeekDto(rapidRunData).flows.single { it.category == "pvProductionElectric_kW" }
        assertEquals(50.0, summerPv.series_kW?.get(0))
        // where the peaks of the balance are is still known
        assertEquals(400.0 - 84.0, builder.peakWindowsDto(rapidRunData)?.deliveryWeekStart_h)
    }

    @Test
    fun aConnectionOfAGroupGetsTheWeeksOfTheGroup() {
        val (group, _) = fourWeeks(deliveryPeak_h = 400, feedinPeak_h = 50)
        // the connection's own peaks are somewhere else
        val (member, _) = fourWeeks(deliveryPeak_h = 600, feedinPeak_h = 300)
        val builder = ResultsBuilder()

        val (summer, winter) = builder.memberWeeks(member, group)
        assertEquals(List(168) { 3000.0 + 316 + it }, winter.production_kW?.toList())
        assertEquals(List(168) { (1000.0 + 316 + it) + (2000.0 + 316 + it) }, winter.consumption_kW?.toList())
        assertEquals(List(168) { 3000.0 + it }, summer.production_kW?.toList())
        assertEquals(List(168) { (1000.0 + it) + (2000.0 + it) }, summer.consumption_kW?.toList())

        val (noSummer, noWinter) = builder.memberWeeks(null, group)
        assertNull(noSummer.consumption_kW)
        assertNull(noWinter.production_kW)
    }

    @Test
    fun thePeakWindowsReachTheResultsColumn() {
        val results = ResultsDataMapper.toResultsData(
            ResultsResponse(
                peakWindows = PeakWindowsDto(
                    deliveryWeekStart_h = 309.0,
                    deliveryDayStart_h = 381.0,
                    feedinWeekStart_h = 2040.5,
                    feedinDayStart_h = 2112.5,
                ),
            ),
            SCENARIO_UUID,
            ResultsScope.ModelScope(),
        )

        assertEquals(309.0, results.peakWindows?.deliveryWeekStart_h)
        assertEquals(381.0, results.peakWindows?.deliveryDayStart_h)
        assertEquals(2040.5, results.peakWindows?.feedinWeekStart_h)
        assertEquals(2112.5, results.peakWindows?.feedinDayStart_h)
        assertNull(ResultsDataMapper.toResultsData(ResultsResponse(), null, ResultsScope.ModelScope()).peakWindows)
    }

    private fun gcScope() = ResultsScope.ConnectionScope(id = "GC-1")
}
