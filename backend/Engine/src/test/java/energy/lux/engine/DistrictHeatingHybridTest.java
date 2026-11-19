package energy.lux.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.dataclasses.J_ScenarioMetaData;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.energyassets.J_EAConversionGasBurner;
import energy.lux.engine.energyassets.J_EAConversionHeatPump;
import energy.lux.engine.gridconnections.GCDistrictHeating;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingFunctionLibrary;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementDistrictHeatingHybridHeatPump;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementSimple;
import energy.lux.engine.optionlists.OL_AmbientTempType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_GridNodeType;
import energy.lux.engine.optionlists.OL_HeatNodeType;
import energy.lux.engine.utils.GISUtil;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Tests for hybrid heat pump district heating management, heat-node loss gating,
 * and dynamic heat-node attach/detach lifecycle on building connections.
 */
public class DistrictHeatingHybridTest {

    private static final J_TimeParameters TIME_PARAMS = new J_TimeParameters(0.25, 2023, 0.0, 24.0, 26, 2);

    private static GridNode heatNode(
            EnergyModel em,
            String id,
            OL_HeatNodeType heatNodeType,
            GridNode parent,
            double lat,
            double lon
    ) {
        GridNode gn = em.add_pop_gridNodes();
        gn.energyModel = em;
        gn.onCreate();
        gn.p_gridNodeID = id;
        gn.p_energyCarrier = OL_EnergyCarriers.HEAT;
        gn.p_nodeType = OL_GridNodeType.MT;
        gn.p_heatNodeType = heatNodeType;
        gn.p_latitude = lat;
        gn.p_longitude = lon;
        if (parent != null) {
            gn.p_parentNodeID = parent.p_gridNodeID;
            parent.f_connectToChild(gn);
        }
        return gn;
    }

    @Test
    void heatNodeTransportLossAndBalanceSkipEmptyChildNodes() {
        EnergyModel em = new EnergyModel();
        em.p_timeParameters = TIME_PARAMS;
        em.b_isInitialized = true;

        GridNode h0 = heatNode(em, "H0", OL_HeatNodeType.ROOT, null, 0.0, 0.0);
        GridNode h1 = heatNode(em, "H1", OL_HeatNodeType.TRANSPORT, h0, 52.264, 6.133);
        h1.p_heatLossFactorTransport_kWpm = 0.03;

        GridNode h2 = heatNode(em, "H2", OL_HeatNodeType.DISTRIBUTION, h1, 52.265, 6.134);
        h2.p_heatLossFactorDistribution_kW = 0.2;

        GridNode h3Empty = heatNode(em, "H3", OL_HeatNodeType.DISTRIBUTION, h1, 52.270, 6.140);
        h3Empty.p_heatLossFactorDistribution_kW = 0.2;

        GCDistrictHeating dh = em.add_DistrictHeatingSystems();
        dh.energyModel = em;
        dh.onCreate();
        dh.p_gridConnectionID = "GC_DH";
        dh.p_parentNodeHeatID = "H0";
        dh.p_parentNodeHeat = h0;
        dh.v_isActive = true;
        h0.f_connectToChild(dh);

        GCHouse house = em.add_Houses();
        house.energyModel = em;
        house.onCreate();
        house.p_gridConnectionID = "H_1";
        house.v_isActive = true;
        house.p_parentNodeHeatID = "H2";
        house.p_parentNodeHeat = h2;
        h2.f_connectToChild(house);
        house.fm_currentBalanceFlows_kW.put(OL_EnergyCarriers.HEAT, 10.0);

        h2.f_sumLoads();
        h3Empty.f_sumLoads();
        h1.f_sumLoads();

        double expectedTransportH2 =
                GISUtil.calculateManhattanDistance_m(h1.p_latitude, h1.p_longitude, h2.p_latitude, h2.p_longitude)
                        * h1.p_heatLossFactorTransport_kWpm;
        double expectedTotal = 10.0 + h2.p_heatLossFactorDistribution_kW + expectedTransportH2;

        // Empty H3 must contribute neither distribution loss nor transport loss.
        assertEquals(expectedTotal, h1.v_currentLoad_kW, 1e-6);
        assertEquals(expectedTotal, J_HeatingFunctionLibrary.calculateCurrentHeatBalanceOnHeatGrid_kW(dh), 1e-6);
        assertEquals(0.0, h3Empty.v_currentLoad_kW, 1e-9);
    }

    @Test
    void hybridHeatPumpBalancesWithCopThresholdAndThrowsOnShortfall() {
        EnergyModel em = new EnergyModel();
        em.p_timeParameters = TIME_PARAMS;
        J_TimeVariables tv = new J_TimeVariables(0, TIME_PARAMS);
        em.p_timeVariables = tv;
        em.b_isInitialized = true;

        GridNode h0 = heatNode(em, "H0", OL_HeatNodeType.ROOT, null, 0.0, 0.0);
        GridNode h1 = heatNode(em, "H1", OL_HeatNodeType.TRANSPORT, h0, 52.264, 6.133);
        GridNode h2 = heatNode(em, "H2", OL_HeatNodeType.DISTRIBUTION, h1, 52.265, 6.134);

        GCHouse house = em.add_Houses();
        house.energyModel = em;
        house.onCreate();
        house.v_isActive = true;
        house.p_parentNodeHeatID = "H2";
        house.p_parentNodeHeat = h2;
        h2.f_connectToChild(house);
        house.fm_currentBalanceFlows_kW.put(OL_EnergyCarriers.HEAT, 100.0);
        h2.f_sumLoads();
        h1.f_sumLoads();

        // Subtest 1: COP > 3.0 -> heat pump runs first, gas burner covers peak.
        GCDistrictHeating dhHighCop = em.add_DistrictHeatingSystems();
        dhHighCop.energyModel = em;
        dhHighCop.onCreate();
        dhHighCop.p_gridConnectionID = "DH_HIGH";
        dhHighCop.p_parentNodeHeatID = "H0";
        dhHighCop.p_parentNodeHeat = h0;
        dhHighCop.v_isActive = true;
        h0.f_connectToChild(dhHighCop);

        J_EAConversionHeatPump hpHigh = new J_EAConversionHeatPump(
                dhHighCop, 10.0, 0.5, TIME_PARAMS, 40.0, 10.0, 0.0, 1.0, OL_AmbientTempType.FIXED);
        hpHigh.updateAmbientTemperature(10.0);
        J_EAConversionGasBurner burner = new J_EAConversionGasBurner(dhHighCop, 500.0, 0.9, TIME_PARAMS, 70.0);
        var mgmtHigh = new J_HeatingManagementDistrictHeatingHybridHeatPump(
                dhHighCop, TIME_PARAMS, OL_GridConnectionHeatingType.HYBRID_HEATPUMP);
        mgmtHigh.manageHeating(tv);

        double hpHeatHigh = hpHigh.getLastFlows().get(OL_EnergyCarriers.HEAT);
        double burnerHeatHigh = burner.getLastFlows().get(OL_EnergyCarriers.HEAT);
        assertTrue(hpHigh.getCOP() > 3.0, "Expected COP > 3.0 at deltaT=30");
        assertTrue(hpHeatHigh < 0.0, "Heat pump should supply heat (negative balance flow) when COP > 3.0");
        assertEquals(-100.0, hpHeatHigh + burnerHeatHigh, 1e-6);

        // Subtest 2: COP <= 3.0 -> heat pump stays off, gas burner supplies 100%.
        GCDistrictHeating dhLowCop = em.add_DistrictHeatingSystems();
        dhLowCop.energyModel = em;
        dhLowCop.onCreate();
        dhLowCop.p_gridConnectionID = "DH_LOW";
        dhLowCop.p_parentNodeHeatID = "H0";
        dhLowCop.p_parentNodeHeat = h0;
        dhLowCop.v_isActive = true;

        J_EAConversionHeatPump hpLow = new J_EAConversionHeatPump(
                dhLowCop, 10.0, 0.5, TIME_PARAMS, 60.0, 10.0, 0.0, 1.0, OL_AmbientTempType.FIXED);
        hpLow.updateAmbientTemperature(10.0);
        J_EAConversionGasBurner burnerLow = new J_EAConversionGasBurner(dhLowCop, 500.0, 0.9, TIME_PARAMS, 70.0);
        var mgmtLow = new J_HeatingManagementDistrictHeatingHybridHeatPump(
                dhLowCop, TIME_PARAMS, OL_GridConnectionHeatingType.HYBRID_HEATPUMP);
        mgmtLow.manageHeating(tv);

        assertTrue(hpLow.getCOP() <= 3.0, "Expected COP <= 3.0 at deltaT=50");
        assertEquals(0.0, hpLow.getLastFlows().get(OL_EnergyCarriers.HEAT), 1e-9);
        assertEquals(-100.0, burnerLow.getLastFlows().get(OL_EnergyCarriers.HEAT), 1e-6);

        // Subtest 3: Total demand exceeding combined capacity throws.
        house.fm_currentBalanceFlows_kW.put(OL_EnergyCarriers.HEAT, 1000.0);
        assertThrows(RuntimeException.class, () -> mgmtLow.manageHeating(tv));
    }

    @Test
    void gridConnectionHeatNodeConnectDisconnectAndInitialHeatingType() {
        EnergyModel em = new EnergyModel();
        em.p_timeParameters = TIME_PARAMS;
        J_TimeVariables tv = new J_TimeVariables(0, TIME_PARAMS);

        GridNode h2 = heatNode(em, "H2", OL_HeatNodeType.DISTRIBUTION, null, 52.265, 6.134);

        GridNode e1 = em.add_pop_gridNodes();
        e1.energyModel = em;
        e1.onCreate();
        e1.p_gridNodeID = "E1";
        e1.p_energyCarrier = OL_EnergyCarriers.ELECTRICITY;
        e1.p_nodeType = OL_GridNodeType.MVLV;

        GCHouse house = em.add_Houses();
        house.energyModel = em;
        house.onCreate();
        house.p_gridConnectionID = "HOUSE_1";
        house.p_parentNodeElectricID = "E1";
        house.v_scenarioMetaData.heatNodeID = "H2";
        house.v_scenarioMetaData.initialHeatingType = OL_GridConnectionHeatingType.GAS_BURNER;
        house.v_isActive = true;
        house.f_setHeatingManagement(
                new J_HeatingManagementSimple(house, TIME_PARAMS, OL_GridConnectionHeatingType.GAS_BURNER));

        house.f_initialize(TIME_PARAMS, tv);

        assertSame(e1, house.p_parentNodeElectric);
        assertNull(house.p_parentNodeHeat, "Non-DH building must stay detached from heat node at startup");
        assertNull(house.p_parentNodeHeatID, "p_parentNodeHeatID must stay null when detached");
        assertTrue(h2.c_connectedGridConnections.isEmpty());
        assertEquals("H2", house.v_scenarioMetaData.heatNodeID, "Heat node ID must remain remembered in scenario metadata");

        house.f_connectToHeatGridNode(house.v_scenarioMetaData.heatNodeID);
        assertSame(h2, house.p_parentNodeHeat);
        assertEquals("H2", house.p_parentNodeHeatID);
        assertTrue(h2.c_connectedGridConnections.contains(house));

        house.f_disconnectFromHeatGridNode();
        assertNull(house.p_parentNodeHeat);
        assertNull(house.p_parentNodeHeatID);
        assertTrue(h2.c_connectedGridConnections.isEmpty());
        assertEquals("H2", house.v_scenarioMetaData.heatNodeID);

        GridNode h3 = heatNode(em, "H3", OL_HeatNodeType.DISTRIBUTION, null, 52.266, 6.135);
        house.f_connectToHeatGridNode(h3);
        assertSame(h3, house.p_parentNodeHeat);
        assertEquals("H3", house.p_parentNodeHeatID);
        assertTrue(h3.c_connectedGridConnections.contains(house));
        assertThrows(RuntimeException.class, () -> house.f_connectToHeatGridNode("UNKNOWN_HEAT_NODE"));
        assertThrows(RuntimeException.class, () -> house.f_connectToHeatGridNode("E1"));
        assertThrows(RuntimeException.class, () -> house.f_connectToHeatGridNode(e1));
        assertSame(h3, house.p_parentNodeHeat, "Failed heat-node connection must preserve existing heat node");
        assertEquals("H3", house.p_parentNodeHeatID, "Failed heat-node connection must preserve existing heatNodeID");
        assertTrue(h3.c_connectedGridConnections.contains(house));
        house.f_disconnectFromHeatGridNode();
        assertThrows(RuntimeException.class, () -> house.f_connectToHeatGridNode());

        J_ScenarioMetaData meta = new J_ScenarioMetaData(house);
        meta.initialHeatingType = OL_GridConnectionHeatingType.HYBRID_HEATPUMP;
        meta.heatNodeID = "H2";
        meta.initialPV_kW = 4.0;
        J_ScenarioMetaData cloned = meta.getClone();
        assertEquals(OL_GridConnectionHeatingType.HYBRID_HEATPUMP, cloned.initialHeatingType);
        assertEquals("H2", cloned.heatNodeID);
        assertEquals(4.0, cloned.initialPV_kW, 1e-9);
    }
}
