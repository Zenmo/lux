package energy.lux.service

import energy.lux.dto.*
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Validates strongly typed mapping from [ResultsResponse] -> [ResultsData].
 */
class ResultsDataMapperTest {

    private fun fullPayload(): ResultsResponse = ResultsResponse(
        engineVersion = "zero-headless-phase2",
        timeParameters = TimeParametersDto(
            timeStep_h = 0.25, runStartTime_h = 0.0, runEndTime_h = 8760.0, steps = 35040,
        ),
        kpis = ResultsKpisDto(
            totalElectricityConsumed_MWh = 1234.5,
            totalElectricityProduced_MWh = 678.9,
            collectiveSelfConsumption_fr = 0.42,
            modelSelfSufficiency_fr = null,
        ),
        yearBalance_kW = listOf(10.0, -5.0, 0.0),
        summerWeek = WeekSliceDto(production_kW = listOf(1.0, 2.0), consumption_kW = null),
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
        batteries = BatteriesDto(
            capacity_MWh = 2.5,
            cyclesTotal = 120.0,
            lifetime_yr = null,
            summerWeek = BatteryWeekDto(label = "piekweek", soc_fr = listOf(0.5)),
            winterWeek = null,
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
            AssetFlowDto(category = "pvProductionElectric_kW", integral_MWh = 678.9),
            AssetFlowDto(category = "evChargingPower_kW", integral_MWh = 12.0),
        ),
        gto = GtoDto(scope = "MODEL", memberCount = 7, gtoDelivery_kW = 900.0),
        gelijktijdigheid = GelijktijdigheidDto(import_MWh = 500.0, batteryPresent = true),
        gridConnections = listOf(
            ResultsGridConnectionDto(id = "GC-1", scope = "GRIDCONNECTION", active = true, type = "Company", peakDelivery_kW = 42.0),
            ResultsGridConnectionDto(id = "GC-2", scope = "GRIDCONNECTION", active = false),
        ),
    )

    @Test
    fun mapsEveryBlockOfAFullPayload() {
        val r = ResultsDataMapper.toResultsData(fullPayload(), "Custom", gcScope())

        assertEquals("Custom", r.scenario)
        assertEquals("zero-headless-phase2", r.engineVersion)
        assertEquals(35040, r.timeParameters.steps)
        assertEquals(0.25, r.timeParameters.timeStep_h)
        assertEquals(1234.5, r.kpis.totalElectricityConsumed_MWh)
        assertNull(r.kpis.modelSelfSufficiency_fr)
        assertEquals(listOf(10.0, -5.0, 0.0), r.yearBalance_kW.toList())
        assertEquals(listOf(1.0, 2.0), r.summerWeek.production_kW?.toList())
        assertNull(r.summerWeek.consumption_kW)
        assertEquals(100.0, r.sankey.selfConsumed_MWh)
        assertEquals(listOf(9.0, 1.0, -2.0), r.netLoad.total.kW?.toList())
        assertEquals(8759.75, r.netLoad.total.hours)
        assertEquals(400.0, r.netLoad.contractedDeliveryCapacity_kW)
        assertTrue(r.netLoad.deliveryCapacityKnown)
        assertFalse(r.netLoad.feedinCapacityKnown)
        assertEquals(2.5, r.batteries?.capacity_MWh)
        assertEquals("piekweek", r.batteries?.summerWeek?.label)
        assertNull(r.batteries?.winterWeek)
        assertEquals("ELECTRICITY", r.co2?.carriers?.single()?.carrier)
        assertEquals(3.0, r.co2?.carriers?.single()?.total_kg)
        assertTrue(r.costs?.tariffsAvailable == true)
        assertEquals(7.0, r.costs?.energy?.carriers?.single()?.totalImport_eur)
        assertEquals("SOLAR_PANELS", r.costs?.capexOpex?.assets?.single()?.asset)
        assertEquals(2, r.assetFlows.size)
        assertEquals("pvProductionElectric_kW", r.assetFlows[0].category)
        assertEquals(7, r.gto?.memberCount)
        assertTrue(r.gelijktijdigheid?.batteryPresent == true)
        assertEquals(listOf("GC-1", "GC-2"), r.gridConnections.map { it.id })
        assertEquals(42.0, r.gridConnections[0].peakDelivery_kW)
        assertNull(r.gridConnections[1].peakDelivery_kW)
    }

    @Test
    fun absentBlocksBecomeNullsAndDefaultsRatherThanFailures() {
        val r = ResultsDataMapper.toResultsData(ResultsResponse(), "Huidige situatie", ResultsScope())

        assertEquals("Huidige situatie", r.scenario)
        assertEquals(0, r.yearBalance_kW.size)
        assertEquals(0, r.gridConnections.size)
        assertEquals(0, r.assetFlows.size)
        assertNull(r.batteries)
        assertNull(r.co2)
        assertNull(r.costs)
        assertNull(r.gto)
        assertNull(r.gelijktijdigheid)
        assertNull(r.kpis.totalElectricityConsumed_MWh)
        assertNull(r.netLoad.total.kW)
        assertEquals(0.0, r.netLoad.total.hours)
        assertEquals(0.25, r.timeParameters.timeStep_h) // the engine's own step, not 0
    }

    @Test
    fun theScopeBlockTravelsWithThePayload() {
        val r = ResultsDataMapper.toResultsData(fullPayload(), "Custom", gcScope())

        assertEquals(ResultsScope.GC, r.scope.kind)
        assertEquals("GC-1", r.scope.id)
        assertEquals(listOf("GC-1"), r.scope.memberIds.toList())
        // A single connection cannot answer GTO, and carries no connection table.
        assertEquals(listOf("gto", "gridConnections"), r.scope.notApplicable.toList())
    }

    @Test
    fun theConnectionOnlyCostPairRidesOnTheSameCostBlock() {
        val r = ResultsDataMapper.toResultsData(fullPayload(), "Custom", gcScope())

        assertEquals(1000.0, r.costs?.connection?.total_eur)
        assertEquals(listOf(25.0, 25.0), r.costs?.connection?.monthlyTransport_eur?.toList())
        assertEquals(1010.0, r.costs?.total?.total_eurpyr)
        // and the two blocks every scope has are still there beside them
        assertEquals(7.0, r.costs?.energy?.carriers?.single()?.totalImport_eur)
        assertEquals("SOLAR_PANELS", r.costs?.capexOpex?.assets?.single()?.asset)
    }

    @Test
    fun anAreaPayloadCarriesNoConnectionCostPair() {
        val r = ResultsDataMapper.toResultsData(
            fullPayload().copy(costs = ModelCostsDto(tariffsAvailable = true)),
            "Custom",
            ResultsScope(),
        )

        assertEquals(ResultsScope.MODEL, r.scope.kind)
        assertNull(r.costs?.connection)
        assertNull(r.costs?.total)
    }

    private fun gcScope() = ResultsScope(
        kind = ResultsScope.GC,
        id = "GC-1",
        label = "GC-1",
        memberIds = arrayOf("GC-1"),
        notApplicable = arrayOf("gto", "gridConnections"),
    )
}
