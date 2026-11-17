package energy.lux.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.J_ProfilePointer;
import energy.lux.engine.actors.ConnectionOwner;
import energy.lux.engine.dataclasses.J_AVGC_data;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.energyassets.J_EABuilding;
import energy.lux.engine.energyassets.J_EAConversionGasBurner;
import energy.lux.engine.energyassets.J_EAConversionHeatPump;
import energy.lux.engine.gridconnections.GCDistrictHeating;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.I_HeatingManagement;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementDistrictHeatingHybridHeatPump;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementGhost;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_GridNodeType;
import energy.lux.engine.optionlists.OL_GridOperator;
import energy.lux.engine.optionlists.OL_HeatNodeType;
import energy.lux.engine.optionlists.OL_ProfileUnits;
import energy.lux.loader.datareader.DataReader;
import energy.lux.loader.datarecords.DistrictHeatingNodeData;
import energy.lux.loader.datarecords.DistrictHeatingStationData;
import energy.lux.loader.gridconnectionbuilders.DistrictHeatingStationBuilder;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

/**
 * Tests for Loader district heating node heat-loss fields, station buffer fields,
 * CUSTOM station hook, and hybrid heat pump post-building auto-scaling.
 */
public class DistrictHeatingHybridAutoScaleTest {

    private static J_AVGC_data testAvgcData() {
        return J_AVGC_data.builder()
                .minHeatpumpElectricCapacity_kW(1.0)
                .minGasBurnerOutputCapacity_kW(5.0)
                .avgEfficiencyHeatpump_fr(0.5)
                .avgOutputTemperatureHybridHeatpump_degC(45.0)
                .avgEfficiencyGasBurner_fr(0.9)
                .avgOutputTemperatureGasBurner_degC(70.0)
                .avgEfficiencyDistrictHeatingDeliverySet_fr(0.8)
                .minDistrictHeatingDeliverySetOutputCapacity_kW(25.0)
                .build();
    }

    private static EnergyModel modelWithParams() {
        EnergyModel em = new EnergyModel();
        em.p_timeParameters = new J_TimeParameters(0.25, 2023, 0.0, 24.0, 26, 2);
        em.p_timeVariables = new J_TimeVariables(0, em.p_timeParameters);
        em.pp_ambientTemperature_degC = new J_ProfilePointer(
                "ambient", new double[] {10.0}, 1.0, 0.0, OL_ProfileUnits.TEMPERATURE_DEGC);
        return em;
    }

    private static LoaderProjectSettings projectSettings(OL_GridOperator gridOperator) {
        return projectSettings(gridOperator, null, null);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static LoaderProjectSettings projectSettings(
            OL_GridOperator gridOperator,
            Double heatLossFactorDistribution_kW,
            Double heatLossFactorTransport_kWpm
    ) {
        LoaderProjectSettings.LoaderProjectSettingsBuilder builder =
                new LoaderProjectSettings.LoaderProjectSettingsBuilder() {
                    @Override
                    protected LoaderProjectSettings.LoaderProjectSettingsBuilder self() {
                        return this;
                    }

                    @Override
                    public LoaderProjectSettings build() {
                        return new LoaderProjectSettings(this) {};
                    }
                };
        builder.grid_operator(gridOperator);
        builder.has_congestion_pricing(false);
        builder.heat_loss_factor_distribution_kw(heatLossFactorDistribution_kW);
        builder.heat_loss_factor_transport_kwpm(heatLossFactorTransport_kWpm);
        return builder.build();
    }

    @Test
    void gridNodeBuilderSetsDistributionAndTransportHeatLosses() {
        DataReader dr = new DataReader();
        dr.c_districtHeatingNode_data.add(DistrictHeatingNodeData.builder()
                .gridnode_id("H0")
                .status(true)
                .type(OL_HeatNodeType.ROOT)
                .latitude(52.264)
                .longitude(6.133)
                .capacity_kw(100000.0)
                .show_on_map(false)
                .build());
        dr.c_districtHeatingNode_data.add(DistrictHeatingNodeData.builder()
                .gridnode_id("H1")
                .status(true)
                .type(OL_HeatNodeType.TRANSPORT)
                .parent_node_id("H0")
                .latitude(52.264)
                .longitude(6.133)
                .capacity_kw(100000.0)
                .build());
        dr.c_districtHeatingNode_data.add(DistrictHeatingNodeData.builder()
                .gridnode_id("H2")
                .status(true)
                .type(OL_HeatNodeType.DISTRIBUTION)
                .parent_node_id("H1")
                .latitude(52.265)
                .longitude(6.134)
                .capacity_kw(100000.0)
                .build());

        // Default project settings leave both heat-loss factors at 0.0.
        EnergyModel defaultModel = modelWithParams();
        LoaderProjectSettings defaultProject = projectSettings(OL_GridOperator.ENEXIS);
        GridNodeBuilder defaultBuilder = new GridNodeBuilder();
        defaultBuilder.createGridOperator(defaultProject, defaultModel);
        defaultBuilder.f_createGridNodes(dr, defaultProject, new EnergyAssetCreator(), new GISBuilder(), defaultModel);

        GridNode defaultH0 = defaultModel.pop_gridNodes.stream().filter(n -> "H0".equals(n.p_gridNodeID)).findFirst().orElseThrow();
        GridNode defaultH1 = defaultModel.pop_gridNodes.stream().filter(n -> "H1".equals(n.p_gridNodeID)).findFirst().orElseThrow();
        GridNode defaultH2 = defaultModel.pop_gridNodes.stream().filter(n -> "H2".equals(n.p_gridNodeID)).findFirst().orElseThrow();

        assertNotNull(defaultH0.gisObject);
        assertFalse(defaultH0.gisObject.p_showOnMap, "Node with show_on_map = false must mark GIS_Object hidden");
        assertNotNull(defaultH1.gisObject);
        assertTrue(defaultH1.gisObject.p_showOnMap);
        assertEquals(0.0, defaultH0.p_heatLossFactorDistribution_kW, 1e-9);
        assertEquals(0.0, defaultH0.p_heatLossFactorTransport_kWpm, 1e-9);
        assertEquals(0.0, defaultH1.p_heatLossFactorTransport_kWpm, 1e-9);
        assertEquals(0.0, defaultH2.p_heatLossFactorDistribution_kW, 1e-9);

        // Project-level overrides assign uniform values by OL_HeatNodeType without Excel columns.
        EnergyModel configuredModel = modelWithParams();
        LoaderProjectSettings configuredProject = projectSettings(OL_GridOperator.ENEXIS, 0.15, 0.0006);
        GridNodeBuilder configuredBuilder = new GridNodeBuilder();
        configuredBuilder.createGridOperator(configuredProject, configuredModel);
        configuredBuilder.f_createGridNodes(dr, configuredProject, new EnergyAssetCreator(), new GISBuilder(), configuredModel);

        GridNode h0 = configuredModel.pop_gridNodes.stream().filter(n -> "H0".equals(n.p_gridNodeID)).findFirst().orElseThrow();
        GridNode h1 = configuredModel.pop_gridNodes.stream().filter(n -> "H1".equals(n.p_gridNodeID)).findFirst().orElseThrow();
        GridNode h2 = configuredModel.pop_gridNodes.stream().filter(n -> "H2".equals(n.p_gridNodeID)).findFirst().orElseThrow();

        assertEquals(0.0, h0.p_heatLossFactorDistribution_kW, 1e-9);
        assertEquals(0.0, h0.p_heatLossFactorTransport_kWpm, 1e-9);
        assertEquals(0.0, h1.p_heatLossFactorDistribution_kW, 1e-9);
        assertEquals(0.0006, h1.p_heatLossFactorTransport_kWpm, 1e-9);
        assertEquals(0.15, h2.p_heatLossFactorDistribution_kW, 1e-9);
        assertEquals(0.0, h2.p_heatLossFactorTransport_kWpm, 1e-9);
    }

    @Test
    void autoScaleHybridDistrictHeatingStationAdjustsCapacitiesAndInvokesCustomHook() {
        EnergyModel em = modelWithParams();
        ConnectionOwner owner = em.add_pop_connectionOwners();
        owner.p_actorID = "WarmteStad";

        // Attach a house on H2 drawing 300 kW of space heating capacity (10000 W/K * 30 K / 1000).
        GridNode e1 = em.add_pop_gridNodes();
        e1.energyModel = em;
        e1.onCreate();
        e1.p_gridNodeID = "E1";
        e1.p_nodeType = OL_GridNodeType.MVLV;
        e1.p_energyCarrier = OL_EnergyCarriers.ELECTRICITY;

        GridNode h0 = em.add_pop_gridNodes();
        h0.energyModel = em;
        h0.onCreate();
        h0.p_gridNodeID = "H0";
        h0.p_energyCarrier = OL_EnergyCarriers.HEAT;

        GridNode h2 = em.add_pop_gridNodes();
        h2.energyModel = em;
        h2.onCreate();
        h2.p_gridNodeID = "H2";
        h2.p_energyCarrier = OL_EnergyCarriers.HEAT;
        h2.p_parentNodeID = "H0";
        h0.f_connectToChild(h2);

        GCHouse house = em.add_Houses();
        house.energyModel = em;
        house.onCreate();
        house.v_isActive = true;
        house.p_parentNodeElectricID = "E1";
        house.p_parentNodeHeatID = "H2";
        house.p_BuildingThermalAsset = new J_EABuilding(
                house, 300.0, 10000.0, em.p_timeParameters, 20.0, 1.0e7, 0.0);
        house.f_setHeatingManagement(new J_HeatingManagementGhost(
                house, em.p_timeParameters, OL_GridConnectionHeatingType.GAS_BURNER));

        GCHouse unheatedBuilding = em.add_Houses();
        unheatedBuilding.energyModel = em;
        unheatedBuilding.onCreate();
        unheatedBuilding.v_isActive = true;
        unheatedBuilding.p_parentNodeElectricID = "E1";
        unheatedBuilding.p_parentNodeHeatID = "H2";
        unheatedBuilding.p_BuildingThermalAsset = new J_EABuilding(
                unheatedBuilding, 100.0, 5000.0, em.p_timeParameters, 20.0, 1.0e7, 0.0);

        DistrictHeatingStationData hybridStation = DistrictHeatingStationData.builder()
                .gc_id("DH_HYBRID")
                .gc_name("Hybrid Station")
                .owner_id("WarmteStad")
                .gridnode_id("E1")
                .heatnode_id("H0")
                .heating_type(OL_GridConnectionHeatingType.HYBRID_HEATPUMP)
                .initially_active(true)
                .latitude(52.264)
                .longitude(6.133)
                .build();

        DistrictHeatingStationBuilder builder = new DistrictHeatingStationBuilder();
        builder.f_createDistrictHeatingStations(List.of(hybridStation), new GISBuilder(), testAvgcData(), em);
        GCDistrictHeating dh = em.DistrictHeatingSystems.get(0);
        house.f_initialize(em.p_timeParameters, em.p_timeVariables);
        unheatedBuilding.f_initialize(em.p_timeParameters, em.p_timeVariables);
        dh.f_initialize(em.p_timeParameters, em.p_timeVariables);
        em.b_isInitialized = true;
        builder.f_autoScaleHybridDistrictHeatingStations(List.of(hybridStation), em, testAvgcData());
        I_HeatingManagement hm = dh.p_energyManagement.getExternalAssetManagement(I_HeatingManagement.class);
        assertInstanceOf(J_HeatingManagementDistrictHeatingHybridHeatPump.class, hm);

        J_EAConversionHeatPump hp = dh.c_heatingAssets.stream()
                .filter(J_EAConversionHeatPump.class::isInstance)
                .map(J_EAConversionHeatPump.class::cast)
                .findFirst()
                .orElseThrow();
        J_EAConversionGasBurner burner = dh.c_heatingAssets.stream()
                .filter(J_EAConversionGasBurner.class::isInstance)
                .map(J_EAConversionGasBurner.class::cast)
                .findFirst()
                .orElseThrow();

        // Expect 300 kW peak scaled by the 2x delivery set factor and 0.8 efficiency (750 kW total).
        assertEquals(250.0, hp.getInputCapacity_kW(), 1e-6);
        assertEquals(750.0, burner.getOutputCapacity_kW(), 1e-6);

        // Verify CUSTOM hook invocation with optional heat storage.
        AtomicBoolean customCalled = new AtomicBoolean(false);
        DistrictHeatingStationBuilder customBuilder = new DistrictHeatingStationBuilder() {
            @Override
            protected void f_addCustomHeatingAssetsAndManagement(
                    GCDistrictHeating districtHeatingGC,
                    DistrictHeatingStationData dataStation,
                    J_AVGC_data avgcData,
                    EnergyModel energyModel
            ) {
                customCalled.set(true);
            }
        };
        DistrictHeatingStationData customStation = DistrictHeatingStationData.builder()
                .gc_id("DH_CUSTOM")
                .gc_name("Custom Station")
                .owner_id("WarmteStad")
                .heatnode_id("H0")
                .heating_type(OL_GridConnectionHeatingType.CUSTOM)
                .initially_active(false)
                .storage_power_kw(8000.0)
                .storage_capacity_kwh(120556.0)
                .latitude(52.264)
                .longitude(6.133)
                .build();
        customBuilder.f_createDistrictHeatingStations(List.of(customStation), new GISBuilder(), testAvgcData(), em);
        assertTrue(customCalled.get(), "CUSTOM heating_type must invoke f_addCustomHeatingAssetsAndManagement");
        assertEquals(8000.0, customStation.storage_power_kw(), 1e-9);
        assertEquals(120556.0, customStation.storage_capacity_kwh(), 1e-9);
    }
}
