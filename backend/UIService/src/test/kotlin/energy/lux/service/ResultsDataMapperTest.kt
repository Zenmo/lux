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
 * Validates strongly typed mapping from [ResultsBuilder] blocks to [ResultsData].
 */
class ResultsDataMapperTest {

    private val SCENARIO_UUID = "11111111-1111-1111-1111-111111111111"

    private fun mapFullPayload(
        scope: ResultsScope = gcScope(),
        scenarioUUID: String? = SCENARIO_UUID,
        costs: ModelCostsDto? = ModelCostsDto(
            tariffsAvailable = true,
            currentSituation = CurrentSituation.COMPARED,
            energy = EnergyCosts(
                vat_fr = 0.21,
                carriers = arrayOf(
                    EnergyCostCarrier(
                        carrier = "ELECTRICITY",
                        amounts = EnergyCostAmounts(
                            monthlyImportCosts_eur = arrayOf(7.0),
                            monthlyExportRevenue_eur = arrayOf(2.0),
                            currentSituationImportCosts_eur = 9.0,
                            currentSituationExportRevenue_eur = 1.0,
                        ),
                    ),
                ),
            ),
            capexOpex = CapexOpex(
                assets = arrayOf(
                    CapexOpexAsset(
                        asset = CapexOpexAssetType.PHOTOVOLTAIC,
                        count = 3.0,
                        lifetime_yr = 25.0,
                        investment_eur = 275.0,
                        opexPerYear_eurpyr = 4.0,
                        currentSituationInvestment_eur = 100.0,
                        currentSituationOpexPerYear_eurpyr = 4.0,
                    ),
                ),
                savingOnEnergyAndConnection_eurpyr = 25.0,
            ),
            connection = ConnectionCosts(
                billing = ConnectionCostBilling.LARGE_CONNECTION,
                parts = arrayOf(
                    ConnectionCostPartAmounts(
                        part = ConnectionCostPart.TRANSPORT,
                        monthly_eur = arrayOf(25.0, 25.0),
                        currentSituation_eur = 60.0,
                    ),
                ),
                basis = ConnectionCostBasis(offtake_kWh = 2000.0, transportPrice_eurpkWh = 0.025),
            ),
        ),
        groupContract: GroupContract? = null,
    ): ResultsData = ResultsDataMapper.toResultsData(
        scope = scope,
        scenarioUUID = scenarioUUID,
        engineVersion = "zero-headless-phase2",
        timeParameters = TimeParametersDto(
            timeStep_h = 0.25, runStartTime_h = 0.0, runEndTime_h = 8760.0, steps = 35040, startYear = 2023,
        ),
        kpis = ResultsKpis(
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
        sankey = SankeyDto(
            flows = listOf(
                SankeyFlow(source = SankeyNodeId.OWN_GENERATION, target = SankeyNodeId.CONSUMPTION, value_MWh = 100.0),
                SankeyFlow(source = SankeyNodeId.IMPORT_ELECTRICITY, target = SankeyNodeId.CONSUMPTION, value_MWh = 50.0),
                SankeyFlow(source = SankeyNodeId.OWN_GENERATION, target = SankeyNodeId.EXPORT_ELECTRICITY, value_MWh = 25.0),
            ),
        ),
        netLoad = NetLoadGrowthPotentialDto(
            loadDurationCurveCharts = listOf(
                LoadDurationCurveChartDto(
                    periodGrouped = LoadDurationCurvePeriodGrouped.YEAR,
                    curves = listOf(
                        LoadDurationCurveDto(
                            period = LoadDurationCurvePeriod.TOTAL,
                            kW = listOf(9.0, 1.0, -2.0),
                            hours = 8759.75,
                            time_h = listOf(0.0, 4380.0, 8759.75),
                            peakDelivery_kW = 9.0,
                            peakFeedin_kW = 2.0,
                        ),
                    ),
                    peakDelivery_kW = 9.0,
                    deliveryLimitUsed_pct = 2.25,
                    overDeliveryLimit_h = 0.0,
                    axisEnd_h = 8760.0,
                ),
                LoadDurationCurveChartDto(
                    periodGrouped = LoadDurationCurvePeriodGrouped.SEASON,
                    curves = listOf(
                        LoadDurationCurveDto(period = LoadDurationCurvePeriod.WINTER, kW = listOf(8.0), hours = 167.75),
                    ),
                ),
            ),
            contractedDeliveryCapacity_kW = 400.0,
            deliveryCapacityKnown = true,
            feedinCapacityKnown = false,
            peakDelivery_kW = 9.0,
        ),
        co2 = Co2Dto(
            carriers = listOf(
                Co2CarrierDto(carrier = "ELECTRICITY", monthly_kg = listOf(1.0, 2.0), total_kg = 3.0, share_pct = 100.0),
            ),
            monthly_kg = listOf(1.0, 2.0),
            total_kg = 3.0,
        ),
        costs = costs,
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
        gridConnections = arrayOf(
            GridConnectionSummary(
                id = "GC-1",
                name = "Demo bedrijf D",
                scope = "GRIDCONNECTION",
                active = true,
                type = "GCUtility",
                detailed = true,
                vehicleCount = 4,
                evCount = 2,
                produced_MWh = 12.0,
                consumed_MWh = 34.0,
                import_MWh = 25.0,
                export_MWh = 3.0,
                peakDelivery_kW = 42.0,
                peakFeedin_kW = 11.0,
            ),
            GridConnectionSummary(id = "GC-2", scope = "GRIDCONNECTION", active = false),
        ),
        gridNodes = arrayOf(
            GridNodeSummary(
                id = "GN-1",
                parentId = "SUBMV-1",
                type = "MVLV",
                carrier = "ELECTRICITY",
                capacity_kW = 630.0,
                import_MWh = 500.0,
                export_MWh = 120.0,
                excessImport_MWh = 5.0,
                excessExport_MWh = 0.0,
                peakLoad_kW = 580.0,
                peakFeedin_kW = -210.0,
            ),
        ),
        groupContract = groupContract,
    )

    @Test
    fun mapsEveryBlockOfAFullPayload() {
        val results = mapFullPayload()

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
        assertEquals(
            listOf(
                SankeyFlow(source = SankeyNodeId.OWN_GENERATION, target = SankeyNodeId.CONSUMPTION, value_MWh = 100.0),
                SankeyFlow(source = SankeyNodeId.IMPORT_ELECTRICITY, target = SankeyNodeId.CONSUMPTION, value_MWh = 50.0),
                SankeyFlow(source = SankeyNodeId.OWN_GENERATION, target = SankeyNodeId.EXPORT_ELECTRICITY, value_MWh = 25.0),
            ),
            results.sankey.flows.toList(),
        )
        // The bars and the year totals follow from the flows.
        assertEquals(
            listOf(
                SankeyNode(node = SankeyNodeId.OWN_GENERATION, total_MWh = 125.0),
                SankeyNode(node = SankeyNodeId.IMPORT_ELECTRICITY, total_MWh = 50.0),
                SankeyNode(node = SankeyNodeId.CONSUMPTION, total_MWh = 150.0),
                SankeyNode(node = SankeyNodeId.EXPORT_ELECTRICITY, total_MWh = 25.0),
            ),
            results.sankey.nodes.toList(),
        )
        assertEquals(100.0, results.sankey.selfConsumed_MWh)
        assertEquals(50.0, results.sankey.importElectricity_MWh)
        assertEquals(25.0, results.sankey.exportElectricity_MWh)
        assertNull(results.sankey.importMethane_MWh)
        assertEquals(
            listOf(LoadDurationCurvePeriodGrouped.YEAR, LoadDurationCurvePeriodGrouped.SEASON),
            results.netLoad.loadDurationCurveCharts.map { it.periodGrouped },
        )
        val year = results.netLoad.loadDurationCurveCharts[0]
        val total = year.curves.single()
        assertEquals(LoadDurationCurvePeriod.TOTAL, total.period)
        assertEquals(listOf(9.0, 1.0, -2.0), total.kW?.toList())
        assertEquals(8759.75, total.hours)
        assertEquals(listOf(0.0, 4380.0, 8759.75), total.time_h?.toList())
        assertEquals(9.0, total.peakDelivery_kW)
        assertEquals(2.0, total.peakFeedin_kW)
        assertEquals(9.0, year.peakDelivery_kW)
        assertEquals(2.25, year.deliveryLimitUsed_pct)
        assertEquals(0.0, year.overDeliveryLimit_h)
        assertEquals(8760.0, year.axisEnd_h)
        val season = results.netLoad.loadDurationCurveCharts[1]
        assertEquals(LoadDurationCurvePeriod.WINTER, season.curves.single().period)
        assertNull(season.peakDelivery_kW)
        assertEquals(400.0, results.netLoad.contractedDeliveryCapacity_kW)
        assertTrue(results.netLoad.deliveryCapacityKnown)
        assertFalse(results.netLoad.feedinCapacityKnown)
        assertEquals("ELECTRICITY", results.co2?.carriers?.single()?.carrier)
        assertEquals(listOf(1.0, 2.0), results.co2?.carriers?.single()?.monthly_kg?.toList())
        assertEquals(3.0, results.co2?.carriers?.single()?.total_kg)
        assertEquals(100.0, results.co2?.carriers?.single()?.share_pct)
        assertEquals(listOf(1.0, 2.0), results.co2?.monthly_kg?.toList())
        assertEquals(3.0, results.co2?.total_kg)
        assertTrue(results.costs?.tariffsAvailable == true)
        assertEquals(CurrentSituation.COMPARED, results.costs?.currentSituation)
        assertEquals(0.21, results.costs?.energy?.vat_fr)
        val energyCosts = results.costs?.energy?.variant(EnergyCostVat.EXCLUDING_VAT)
        val electricityCosts = energyCosts?.carriers?.single()
        assertEquals("ELECTRICITY", electricityCosts?.carrier)
        assertEquals(listOf(7.0), electricityCosts?.amounts?.monthlyImportCosts_eur?.toList())
        assertEquals(listOf(2.0), electricityCosts?.amounts?.monthlyExportRevenue_eur?.toList())
        assertEquals(listOf(5.0), electricityCosts?.amounts?.monthlyNetCosts_eur?.toList())
        assertEquals(7.0, electricityCosts?.amounts?.importCosts?.scenario_eur)
        assertEquals(9.0, electricityCosts?.amounts?.importCosts?.currentSituation_eur)
        assertEquals(-2.0, electricityCosts?.amounts?.importCosts?.change_eur)
        assertEquals(true, electricityCosts?.amounts?.importCosts?.changeIsFavourable)
        assertEquals(5.0, energyCosts?.allCarriers?.netCosts?.scenario_eur)
        val capexOpex = results.costs?.capexOpex
        val solarPanels = capexOpex?.assets?.single()
        assertEquals(CapexOpexAssetType.PHOTOVOLTAIC, solarPanels?.asset)
        assertEquals(3.0, solarPanels?.count)
        assertEquals(25.0, solarPanels?.amounts?.lifetime_yr)
        assertEquals(275.0, solarPanels?.amounts?.investment?.scenario_eur)
        assertEquals(100.0, solarPanels?.amounts?.investment?.currentSituation_eur)
        assertEquals(175.0, solarPanels?.amounts?.investment?.change_eur)
        assertNull(solarPanels?.amounts?.investment?.changeIsFavourable)
        assertEquals(listOf(275.0, 4.0), solarPanels?.amounts?.yearlyCosts_eur?.take(2))
        assertEquals(listOf(275.0, 279.0), solarPanels?.amounts?.cumulativeCosts_eur?.take(2))
        val ticked = arrayOf(CapexOpexAssetType.PHOTOVOLTAIC)
        assertEquals(20.0, capexOpex?.tickedAssets(ticked)?.lifetime_yr)
        assertEquals(15.0, capexOpex?.tickedAssets(ticked)?.costsPerYear_eurpyr)
        val payback = capexOpex?.payback(ticked)
        assertEquals(175.0, payback?.addedInvestment_eur)
        assertEquals(25.0, payback?.savingPerYear_eurpyr)
        assertEquals(7.0, payback?.paybackTime_yr)
        assertEquals(25.0 / 175.0, payback?.returnPerYear_fr)
        assertEquals(listOf(0.0, 25.0), payback?.cumulativeSaving_eur?.take(2))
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
        assertEquals("Demo bedrijf D", results.gridConnections[0].name)
        assertEquals("GCUtility", results.gridConnections[0].type)
        assertEquals(true, results.gridConnections[0].detailed)
        assertEquals(4, results.gridConnections[0].vehicleCount)
        assertEquals(2, results.gridConnections[0].evCount)
        assertEquals(12.0, results.gridConnections[0].produced_MWh)
        assertEquals(34.0, results.gridConnections[0].consumed_MWh)
        assertEquals(25.0, results.gridConnections[0].import_MWh)
        assertEquals(3.0, results.gridConnections[0].export_MWh)
        assertEquals(42.0, results.gridConnections[0].peakDelivery_kW)
        assertEquals(11.0, results.gridConnections[0].peakFeedin_kW)
        assertNull(results.gridConnections[1].name)
        assertNull(results.gridConnections[1].peakDelivery_kW)
        val gridNode = results.gridNodes.single()
        assertEquals("GN-1", gridNode.id)
        assertEquals("SUBMV-1", gridNode.parentId)
        assertEquals("MVLV", gridNode.type)
        assertEquals("ELECTRICITY", gridNode.carrier)
        assertEquals(630.0, gridNode.capacity_kW)
        assertEquals(500.0, gridNode.import_MWh)
        assertEquals(120.0, gridNode.export_MWh)
        assertEquals(5.0, gridNode.excessImport_MWh)
        assertEquals(0.0, gridNode.excessExport_MWh)
        assertEquals(580.0, gridNode.peakLoad_kW)
        assertEquals(-210.0, gridNode.peakFeedin_kW)
    }

    @Test
    fun absentBlocksBecomeNullsAndDefaultsRatherThanFailures() {
        val results = ResultsDataMapper.toResultsData(scope = ResultsScope.ModelScope(), scenarioUUID = null)

        assertNull(results.scenarioUUID)
        assertEquals(0, results.yearBalance_kW.size)
        assertEquals(0, results.yearBalanceDaily_kW.size)
        assertEquals(0, results.gridConnections.size)
        assertEquals(0, results.gridNodes.size)
        assertEquals(0, results.assetFlows.size)
        assertEquals(0, results.carrierBalances.size)
        assertEquals(0, results.sankey.flows.size)
        assertEquals(0, results.sankey.nodes.size)
        assertNull(results.timeParameters.startYear)
        assertNull(results.co2)
        assertNull(results.costs)
        assertNull(results.kpis.totalElectricityConsumed_MWh)
        assertEquals(0, results.netLoad.loadDurationCurveCharts.size)
        assertEquals(0.25, results.timeParameters.timeStep_h) // the engine's own step, not 0
    }

    @Test
    fun theScopeBlockTravelsWithThePayload() {
        val results = mapFullPayload()

        assertEquals("GC-1", assertInstanceOf(ResultsScope.ConnectionScope::class.java, results.scope).id)
        // A single connection carries no connection table, no node list, and no group contract.
        assertEquals(listOf("gridConnections", "gridNodes", "buildings", "groupContract"), results.scope.notApplicable.toList())
    }

    @Test
    fun theGroupContractTravelsWithAGroupsPayload() {
        val groupContract = GroupContract(
            delivery = GroupContractDirection(
                scenario = GroupContractValues(groupContractCapacity_kW = 540.0, collectivePeak_kW = 610.0),
                currentSituation = GroupContractValues(groupContractCapacity_kW = 620.0),
            ),
            feedin = GroupContractDirection(scenario = GroupContractValues(cumulativeIndividualPeak_kW = 90.0)),
        )
        val scope = ResultsScope.CoopScope(id = "PAND-9", memberIds = arrayOf("A", "B"))

        val results = mapFullPayload(scope = scope, groupContract = groupContract)

        assertFalse(results.scope.notApplicable.contains("groupContract"))
        assertEquals(540.0, results.groupContract?.delivery?.scenario?.groupContractCapacity_kW)
        assertEquals(610.0, results.groupContract?.delivery?.scenario?.collectivePeak_kW)
        assertEquals(620.0, results.groupContract?.delivery?.currentSituation?.groupContractCapacity_kW)
        assertEquals(90.0, results.groupContract?.feedin?.scenario?.cumulativeIndividualPeak_kW)
        // No current situation for feed-in was given, so none is served.
        assertNull(results.groupContract?.feedin?.currentSituation)
        // Every other selection carries no group contract.
        assertNull(mapFullPayload().groupContract)
    }

    @Test
    fun onlyTheGroupOfAnEnergyHubHasConnectionAndTotalCosts() {
        val group = ResultsScope.CoopScope(id = "PAND-9", memberIds = arrayOf("A", "B"))
        val energyHub = ResultsScope.CoopScope(id = "HUB-1", memberIds = arrayOf("A", "B"), energyHub = true)

        assertTrue(group.notApplicable.contains("connectionCosts"))
        assertTrue(group.notApplicable.contains("totalCosts"))
        assertFalse(energyHub.notApplicable.contains("connectionCosts"))
        assertFalse(energyHub.notApplicable.contains("totalCosts"))
    }

    @Test
    fun theConnectionOnlyCostPairRidesOnTheSameCostBlock() {
        val results = mapFullPayload()

        val connection = results.costs?.connection
        assertEquals(ConnectionCostBilling.LARGE_CONNECTION, connection?.billing)
        assertEquals(50.0, connection?.total?.scenario_eur)
        assertEquals(60.0, connection?.total?.currentSituation_eur)
        val transport = connection?.parts?.single()
        assertEquals(ConnectionCostPart.TRANSPORT, transport?.part)
        assertEquals(50.0, transport?.amount?.scenario_eur)
        assertEquals(60.0, transport?.amount?.currentSituation_eur)
        assertEquals(-10.0, transport?.amount?.change_eur)
        assertEquals(true, transport?.amount?.changeIsFavourable)
        assertEquals(listOf(25.0, 25.0), transport?.monthly_eur?.toList())
        assertEquals(2000.0, connection?.basis?.offtake_kWh)
        assertEquals(0.025, connection?.basis?.transportPrice_eurpkWh)
        assertNull(connection?.basis?.memberCount)
        assertNull(connection?.withoutGroupContract_eur)
        // The total costs follow from the other three: energy without btw, the connection and the ticked assets.
        val total = results.costs?.total(arrayOf(CapexOpexAssetType.PHOTOVOLTAIC))
        assertEquals(
            listOf(TotalCostPart.ENERGY, TotalCostPart.CONNECTION, TotalCostPart.CAPEX_AND_OPEX),
            total?.parts?.map { it.part },
        )
        assertEquals(5.0, total?.parts?.get(0)?.amount?.scenario_eur)
        assertEquals(8.0, total?.parts?.get(0)?.amount?.currentSituation_eur)
        assertEquals(50.0, total?.parts?.get(1)?.amount?.scenario_eur)
        assertEquals(15.0, total?.parts?.get(2)?.amount?.scenario_eur)
        assertEquals(8.0, total?.parts?.get(2)?.amount?.currentSituation_eur)
        assertEquals(70.0, total?.total?.scenario_eur)
        assertEquals(76.0, total?.total?.currentSituation_eur)
        assertEquals(true, total?.total?.changeIsFavourable)
        // and the two blocks every scope has are still there beside them
        assertEquals(7.0, results.costs?.energy?.carriers?.single()?.amounts?.importCosts?.scenario_eur)
        assertEquals(CapexOpexAssetType.PHOTOVOLTAIC, results.costs?.capexOpex?.assets?.single()?.asset)
    }

    @Test
    fun anAreaPayloadCarriesNoConnectionCostPair() {
        val results = mapFullPayload(
            scope = ResultsScope.ModelScope(),
            scenarioUUID = "Custom",
            costs = ModelCostsDto(tariffsAvailable = true),
        )

        assertInstanceOf(ResultsScope.ModelScope::class.java, results.scope)
        assertNull(results.costs?.connection)
        assertNull(results.costs?.total(CapexOpexAssetType.entries.toTypedArray()))
        assertEquals(CurrentSituation.NOT_KEPT, results.costs?.currentSituation)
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

        val resultsData = ResultsDataMapper.toResultsData(
            scope = ResultsScope.ModelScope(),
            scenarioUUID = "Custom",
            assetFlows = flowsDto,
            summerWeek = summerDto,
        )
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

    private fun gcScope() = ResultsScope.ConnectionScope(id = "GC-1")
}
