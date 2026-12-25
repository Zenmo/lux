package energy.lux.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.dataclasses.ConnectionScenarioMetaData;
import energy.lux.engine.dataclasses.TimeParameters;
import energy.lux.engine.dataclasses.TimeVariables;
import energy.lux.engine.energyassets.EAConversionGasBurner;
import energy.lux.engine.energyassets.EAConversionHeatPump;
import energy.lux.engine.gridconnections.GCDistrictHeating;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.HeatingFunctionLibrary;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.HeatingManagementDistrictHeatingHybridHeatPump;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.HeatingManagementSimple;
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

    private static final TimeParameters TIME_PARAMETERS = new TimeParameters(0.25, 2023, 0.0, 24.0, 26, 2);

    private static GridNode heatNode(
            EnergyModel energyModel,
            String id,
            OL_HeatNodeType heatNodeType,
            GridNode parent,
            double latitude,
            double longitude
    ) {
        GridNode gn = energyModel.addGridNode();
        gn.energyModel = energyModel;
        gn.onCreate();
        gn.gridNodeID = id;
        gn.energyCarrier = OL_EnergyCarriers.HEAT;
        gn.heatNodeType = heatNodeType;
        gn.latitude = latitude;
        gn.longitude = longitude;
        if (parent != null) {
            gn.parentNodeID = parent.gridNodeID;
            parent.connectToChild(gn);
        }
        return gn;
    }

    @Test
    void heatNodeTransportLossAndBalanceSkipEmptyChildNodes() {
        EnergyModel energyModel = new EnergyModel();
        energyModel.timeParameters = TIME_PARAMETERS;
        energyModel.isInitialized = true;

        GridNode h0 = heatNode(energyModel, "H0", OL_HeatNodeType.ROOT, null, 0.0, 0.0);
        GridNode h1 = heatNode(energyModel, "H1", OL_HeatNodeType.TRANSPORT, h0, 52.264, 6.133);
        h1.heatLossFactorTransport_kWpm = 0.03;

        GridNode h2 = heatNode(energyModel, "H2", OL_HeatNodeType.DISTRIBUTION, h1, 52.265, 6.134);
        h2.heatLossFactorDistribution_kW = 0.2;

        GridNode h3Empty = heatNode(energyModel, "H3", OL_HeatNodeType.DISTRIBUTION, h1, 52.270, 6.140);
        h3Empty.heatLossFactorDistribution_kW = 0.2;

        GCDistrictHeating districtHeating = energyModel.addDistrictHeatingSystem();
        districtHeating.energyModel = energyModel;
        districtHeating.onCreate();
        districtHeating.gridConnectionID = "GC_DH";
        districtHeating.parentNodeHeatID = "H0";
        districtHeating.parentNodeHeat = h0;
        districtHeating.isActive = true;
        h0.connectToChild(districtHeating);

        GCHouse house = energyModel.addHouse();
        house.energyModel = energyModel;
        house.onCreate();
        house.gridConnectionID = "H_1";
        house.isActive = true;
        house.parentNodeHeatID = "H2";
        house.parentNodeHeat = h2;
        h2.connectToChild(house);
        house.currentBalanceFlowsMap_kW.put(OL_EnergyCarriers.HEAT, 10.0);

        h2.sumLoads();
        h3Empty.sumLoads();
        h1.sumLoads();

        double expectedTransportH2 =
                GISUtil.calculateManhattanDistance_m(h1.latitude, h1.longitude, h2.latitude, h2.longitude)
                        * h1.heatLossFactorTransport_kWpm;
        double expectedTotal = 10.0 + h2.heatLossFactorDistribution_kW + expectedTransportH2;

        // Empty H3 must contribute neither distribution loss nor transport loss.
        assertEquals(expectedTotal, h1.currentLoad_kW, 1e-6);
        assertEquals(expectedTotal, HeatingFunctionLibrary.calculateCurrentHeatBalanceOnHeatGrid_kW(districtHeating), 1e-6);
        assertEquals(0.0, h3Empty.currentLoad_kW, 1e-9);
    }

    @Test
    void hybridHeatPumpBalancesWithCoefficientOfPerformanceThresholdAndThrowsOnShortfall() {
        EnergyModel energyModel = new EnergyModel();
        energyModel.timeParameters = TIME_PARAMETERS;
        TimeVariables timeVariables = new TimeVariables(0, TIME_PARAMETERS);
        energyModel.timeVariables = timeVariables;
        energyModel.isInitialized = true;

        GridNode h0 = heatNode(energyModel, "H0", OL_HeatNodeType.ROOT, null, 0.0, 0.0);
        GridNode h1 = heatNode(energyModel, "H1", OL_HeatNodeType.TRANSPORT, h0, 52.264, 6.133);
        GridNode h2 = heatNode(energyModel, "H2", OL_HeatNodeType.DISTRIBUTION, h1, 52.265, 6.134);

        GCHouse house = energyModel.addHouse();
        house.energyModel = energyModel;
        house.onCreate();
        house.isActive = true;
        house.parentNodeHeatID = "H2";
        house.parentNodeHeat = h2;
        h2.connectToChild(house);
        house.currentBalanceFlowsMap_kW.put(OL_EnergyCarriers.HEAT, 100.0);
        h2.sumLoads();
        h1.sumLoads();

        // Subtest 1: COP > 3.0 -> heat pump runs first, gas burner covers peak.
        GCDistrictHeating districtHeatingHighCoefficientOfPerformance = energyModel.addDistrictHeatingSystem();
        districtHeatingHighCoefficientOfPerformance.energyModel = energyModel;
        districtHeatingHighCoefficientOfPerformance.onCreate();
        districtHeatingHighCoefficientOfPerformance.gridConnectionID = "DH_HIGH";
        districtHeatingHighCoefficientOfPerformance.parentNodeHeatID = "H0";
        districtHeatingHighCoefficientOfPerformance.parentNodeHeat = h0;
        districtHeatingHighCoefficientOfPerformance.isActive = true;
        h0.connectToChild(districtHeatingHighCoefficientOfPerformance);

        EAConversionHeatPump heatpumpHigh = new EAConversionHeatPump(
                districtHeatingHighCoefficientOfPerformance, 10.0, 0.5, TIME_PARAMETERS, 40.0, 10.0, 0.0, 1.0, OL_AmbientTempType.FIXED);
        heatpumpHigh.updateAmbientTemperature(10.0);
        EAConversionGasBurner burner = new EAConversionGasBurner(districtHeatingHighCoefficientOfPerformance, 500.0, 0.9, TIME_PARAMETERS, 70.0);
        var managementHigh = new HeatingManagementDistrictHeatingHybridHeatPump(
                districtHeatingHighCoefficientOfPerformance, TIME_PARAMETERS, OL_GridConnectionHeatingType.HYBRID_HEATPUMP);
        managementHigh.manageHeating(timeVariables);

        double heatpumpHeatHigh = heatpumpHigh.getLastFlows().get(OL_EnergyCarriers.HEAT);
        double burnerHeatHigh = burner.getLastFlows().get(OL_EnergyCarriers.HEAT);
        assertTrue(heatpumpHigh.getCoefficientOfPerformance() > 3.0, "Expected COP > 3.0 at a temperature difference of 30");
        assertTrue(heatpumpHeatHigh < 0.0, "Heat pump should supply heat (negative balance flow) when COP > 3.0");
        assertEquals(-100.0, heatpumpHeatHigh + burnerHeatHigh, 1e-6);

        // Subtest 2: COP <= 3.0 -> heat pump stays off, gas burner supplies 100%.
        GCDistrictHeating districtHeatingLowCoefficientOfPerformance = energyModel.addDistrictHeatingSystem();
        districtHeatingLowCoefficientOfPerformance.energyModel = energyModel;
        districtHeatingLowCoefficientOfPerformance.onCreate();
        districtHeatingLowCoefficientOfPerformance.gridConnectionID = "DH_LOW";
        districtHeatingLowCoefficientOfPerformance.parentNodeHeatID = "H0";
        districtHeatingLowCoefficientOfPerformance.parentNodeHeat = h0;
        districtHeatingLowCoefficientOfPerformance.isActive = true;

        EAConversionHeatPump heatpumpLow = new EAConversionHeatPump(
                districtHeatingLowCoefficientOfPerformance, 10.0, 0.5, TIME_PARAMETERS, 60.0, 10.0, 0.0, 1.0, OL_AmbientTempType.FIXED);
        heatpumpLow.updateAmbientTemperature(10.0);
        EAConversionGasBurner burnerLow = new EAConversionGasBurner(districtHeatingLowCoefficientOfPerformance, 500.0, 0.9, TIME_PARAMETERS, 70.0);
        var managementLow = new HeatingManagementDistrictHeatingHybridHeatPump(
                districtHeatingLowCoefficientOfPerformance, TIME_PARAMETERS, OL_GridConnectionHeatingType.HYBRID_HEATPUMP);
        managementLow.manageHeating(timeVariables);

        assertTrue(heatpumpLow.getCoefficientOfPerformance() <= 3.0, "Expected COP <= 3.0 at a temperature difference of 50");
        assertEquals(0.0, heatpumpLow.getLastFlows().get(OL_EnergyCarriers.HEAT), 1e-9);
        assertEquals(-100.0, burnerLow.getLastFlows().get(OL_EnergyCarriers.HEAT), 1e-6);

        // Subtest 3: Total demand exceeding combined capacity throws.
        house.currentBalanceFlowsMap_kW.put(OL_EnergyCarriers.HEAT, 1000.0);
        assertThrows(RuntimeException.class, () -> managementLow.manageHeating(timeVariables));
    }

    @Test
    void gridConnectionHeatNodeConnectDisconnectAndInitialHeatingType() {
        EnergyModel energyModel = new EnergyModel();
        energyModel.timeParameters = TIME_PARAMETERS;
        TimeVariables timeVariables = new TimeVariables(0, TIME_PARAMETERS);

        GridNode h2 = heatNode(energyModel, "H2", OL_HeatNodeType.DISTRIBUTION, null, 52.265, 6.134);

        GridNode e1 = energyModel.addGridNode();
        e1.energyModel = energyModel;
        e1.onCreate();
        e1.gridNodeID = "E1";
        e1.energyCarrier = OL_EnergyCarriers.ELECTRICITY;
        e1.nodeType = OL_GridNodeType.MVLV;

        GCHouse house = energyModel.addHouse();
        house.energyModel = energyModel;
        house.onCreate();
        house.gridConnectionID = "HOUSE_1";
        house.parentNodeElectricID = "E1";
        house.scenarioMetaData.heatNodeID = "H2";
        house.scenarioMetaData.initialHeatingType = OL_GridConnectionHeatingType.GAS_BURNER;
        house.isActive = true;
        house.setHeatingManagement(
                new HeatingManagementSimple(house, TIME_PARAMETERS, OL_GridConnectionHeatingType.GAS_BURNER));

        house.initialize(TIME_PARAMETERS, timeVariables);

        assertSame(e1, house.parentNodeElectric);
        assertNull(house.parentNodeHeat, "Non-DH building must stay detached from heat node at startup");
        assertNull(house.parentNodeHeatID, "parentNodeHeatID must stay null when detached");
        assertTrue(h2.connectedGridConnections.isEmpty());
        assertEquals("H2", house.scenarioMetaData.heatNodeID, "Heat node ID must remain remembered in scenario metadata");

        house.connectToHeatGridNode(house.scenarioMetaData.heatNodeID);
        assertSame(h2, house.parentNodeHeat);
        assertEquals("H2", house.parentNodeHeatID);
        assertTrue(h2.connectedGridConnections.contains(house));

        house.disconnectFromHeatGridNode();
        assertNull(house.parentNodeHeat);
        assertNull(house.parentNodeHeatID);
        assertTrue(h2.connectedGridConnections.isEmpty());
        assertEquals("H2", house.scenarioMetaData.heatNodeID);

        GridNode h3 = heatNode(energyModel, "H3", OL_HeatNodeType.DISTRIBUTION, null, 52.266, 6.135);
        house.connectToHeatGridNode(h3);
        assertSame(h3, house.parentNodeHeat);
        assertEquals("H3", house.parentNodeHeatID);
        assertTrue(h3.connectedGridConnections.contains(house));
        assertThrows(RuntimeException.class, () -> house.connectToHeatGridNode("UNKNOWN_HEAT_NODE"));
        assertThrows(RuntimeException.class, () -> house.connectToHeatGridNode("E1"));
        assertThrows(RuntimeException.class, () -> house.connectToHeatGridNode(e1));
        assertSame(h3, house.parentNodeHeat, "Failed heat-node connection must preserve existing heat node");
        assertEquals("H3", house.parentNodeHeatID, "Failed heat-node connection must preserve existing heatNodeID");
        assertTrue(h3.connectedGridConnections.contains(house));
        house.disconnectFromHeatGridNode();
        assertThrows(RuntimeException.class, () -> house.connectToHeatGridNode());

        ConnectionScenarioMetaData meta = new ConnectionScenarioMetaData(house);
        meta.initialHeatingType = OL_GridConnectionHeatingType.HYBRID_HEATPUMP;
        meta.heatNodeID = "H2";
        meta.initialPV_kW = 4.0;
        ConnectionScenarioMetaData cloned = meta.getClone();
        assertEquals(OL_GridConnectionHeatingType.HYBRID_HEATPUMP, cloned.initialHeatingType);
        assertEquals("H2", cloned.heatNodeID);
        assertEquals(4.0, cloned.initialPV_kW, 1e-9);
    }
}
