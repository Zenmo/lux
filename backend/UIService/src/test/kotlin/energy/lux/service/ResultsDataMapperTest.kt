package energy.lux.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import energy.lux.dto.ResultsScope
import org.junit.jupiter.api.Test

/**
 * The mapper is the seam between the untyped `RapidRunSerializer` payload and the typed wire contract, so it
 * is tested against a hand-built payload of the same shape rather than against a loaded model: these are the
 * cases a real dataset does not reliably produce (an absent block, a null scalar, a `double[]` series).
 */
class ResultsDataMapperTest {

    private fun fullPayload(): Map<String, Any?> = mapOf(
        "engineVersion" to "zero-headless-phase2",
        "timeParameters" to mapOf(
            "timeStep_h" to 0.25, "runStartTime_h" to 0.0, "runEndTime_h" to 8760.0, "steps" to 35040,
        ),
        "kpis" to mapOf(
            "totalElectricityConsumed_MWh" to 1234.5,
            "totalElectricityProduced_MWh" to 678.9,
            "collectiveSelfConsumption_fr" to 0.42,
            "modelSelfSufficiency_fr" to null, // putD emits null for a non-finite KPI
        ),
        "yearBalance_kW" to doubleArrayOf(10.0, -5.0, 0.0),
        "summerWeek" to mapOf("production_kW" to doubleArrayOf(1.0, 2.0), "consumption_kW" to null),
        "winterWeek" to mapOf("production_kW" to null, "consumption_kW" to doubleArrayOf(3.0)),
        "sankey" to mapOf("selfConsumed_MWh" to 100.0, "importElectricity_MWh" to 50.0),
        "netLoad" to mapOf(
            "total" to mapOf("kW" to doubleArrayOf(9.0, 1.0, -2.0), "hours" to 8759.75),
            "winter" to mapOf("kW" to doubleArrayOf(8.0), "hours" to 167.75),
            "contractedDeliveryCapacity_kW" to 400.0,
            "deliveryCapacityKnown" to true,
            "feedinCapacityKnown" to false,
            "peakDelivery_kW" to 9.0,
        ),
        "batteries" to mapOf(
            "capacity_MWh" to 2.5,
            "cyclesTotal" to 120.0,
            "lifetime_yr" to null,
            "summerWeek" to mapOf("label" to "piekweek", "soc_fr" to doubleArrayOf(0.5)),
            "winterWeek" to null,
        ),
        "co2" to mapOf(
            "carriers" to listOf(mapOf("carrier" to "ELECTRICITY", "monthly_kg" to doubleArrayOf(1.0, 2.0), "total_kg" to 3.0)),
        ),
        "costs" to mapOf(
            "tariffsAvailable" to true,
            "energy" to mapOf(
                "carriers" to listOf(
                    mapOf("carrier" to "ELECTRICITY", "monthlyImport_eur" to doubleArrayOf(7.0), "totalImport_eur" to 7.0),
                ),
            ),
            "capexOpex" to mapOf(
                "assets" to listOf(mapOf("asset" to "SOLAR_PANELS", "count" to 3.0, "capex_eurpyr" to 11.0)),
            ),
            "connection" to mapOf("total_eur" to 1000.0, "monthlyTransport_eur" to doubleArrayOf(25.0, 25.0)),
            "total" to mapOf("total_eurpyr" to 1010.0),
        ),
        "assetFlows" to listOf(
            mapOf("category" to "pvProductionElectric_kW", "integral_MWh" to 678.9),
            mapOf("category" to "evChargingPower_kW", "integral_MWh" to 12.0),
        ),
        "gto" to mapOf("scope" to "MODEL", "memberCount" to 7, "gtoDelivery_kW" to 900.0),
        "gelijktijdigheid" to mapOf("import_MWh" to 500.0, "batteryPresent" to true),
        "gridConnections" to listOf(
            mapOf("id" to "GC-1", "scope" to "GRIDCONNECTION", "active" to true, "type" to "Company", "peakDelivery_kW" to 42.0),
            mapOf("id" to "GC-2", "scope" to "GRIDCONNECTION", "active" to false),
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
        val r = ResultsDataMapper.toResultsData(emptyMap<String, Any?>(), "Huidige situatie", ResultsScope())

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
    fun nonFiniteScalarsReadAsAbsent() {
        val payload = mapOf(
            "kpis" to mapOf(
                "collectiveSelfConsumption_fr" to Double.NaN,
                "modelSelfSufficiency_fr" to Double.POSITIVE_INFINITY,
                "totalElectricityConsumed_MWh" to 5.0,
            ),
        )

        val r = ResultsDataMapper.toResultsData(payload, "x", ResultsScope())

        assertNull(r.kpis.collectiveSelfConsumption_fr)
        assertNull(r.kpis.modelSelfSufficiency_fr)
        assertEquals(5.0, r.kpis.totalElectricityConsumed_MWh)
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
        val payload = fullPayload().toMutableMap()
        payload["costs"] = mapOf("tariffsAvailable" to true) // what modelCostsOf emits: no connection/total

        val r = ResultsDataMapper.toResultsData(payload, "Custom", ResultsScope())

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
