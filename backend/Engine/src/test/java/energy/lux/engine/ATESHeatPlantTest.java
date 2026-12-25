package energy.lux.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.dataclasses.AssetsMetaData;
import energy.lux.engine.dataclasses.TimeParameters;
import energy.lux.engine.dataclasses.TimeVariables;
import energy.lux.engine.energyassets.EAConversionGasBurner;
import energy.lux.engine.energyassets.EAStorageHeatATES;
import energy.lux.engine.gridconnections.GCDistrictHeating;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.HeatingManagementDistrictHeatingATES;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_HeatNodeType;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * A heat plant fed by an ATES (WKO in Dutch; EAStorageHeatATES, run by HeatingManagementDistrictHeatingATES): it
 * gives the heat network what it asks for, takes in what the network has to spare, books both under their own asset
 * flow categories, and stops the run when it cannot follow the network.
 */
public class ATESHeatPlantTest {
    private static final TimeParameters TIME_PARAMETERS = new TimeParameters(0.25, 2023, 0.0, 24.0, 26, 2);
    private static final double TOLERANCE = 1e-6;

    /** A plant with an ATES on a heat network with one house, whose heat demand the tests set directly. */
    private record Network(EnergyModel energyModel, TimeVariables timeVariables, GCHouse house, GCDistrictHeating plant) {
        void houseAsks(double heat_kW) {
            house.currentBalanceFlowsMap_kW.put(OL_EnergyCarriers.HEAT, heat_kW);
            plant.currentAssetFlowsMap_kW.clear();
        }
    }

    @Test
    void theAtesGivesWhatTheNetworkAsksAndBooksItAsHeatOutOfTheAtes() {
        Network net = network();
        EAStorageHeatATES ates = new EAStorageHeatATES(net.plant(), 1000.0, 10_000.0, 15.0, 1.0, TIME_PARAMETERS);
        var management = management(net.plant());

        net.houseAsks(500.0);
        management.manageHeating(net.timeVariables());
        assertEquals(-500.0, ates.getLastFlows().get(OL_EnergyCarriers.HEAT), TOLERANCE);
        assertEquals(500.0, net.plant().currentAssetFlowsMap_kW.get(OL_AssetFlowCategories.heatOutOfATES_kW), TOLERANCE);
        assertEquals(0.0, net.plant().currentAssetFlowsMap_kW.get(OL_AssetFlowCategories.heatIntoATES_kW), TOLERANCE);
        // A quarter of an hour at 500 kW.
        assertEquals(10_000.0 - 125.0, ates.getRemainingHeatStorageHeat_kWh(), TOLERANCE);

        // Without demand it does nothing.
        net.houseAsks(0.0);
        management.manageHeating(net.timeVariables());
        assertEquals(0.0, ates.getLastFlows().get(OL_EnergyCarriers.HEAT), TOLERANCE);
        assertEquals(10_000.0 - 125.0, ates.getRemainingHeatStorageHeat_kWh(), TOLERANCE);
    }

    @Test
    void theAtesTakesInWhatTheNetworkHasToSpare() {
        Network net = network();
        EAStorageHeatATES ates = new EAStorageHeatATES(net.plant(), 1000.0, 10_000.0, 15.0, 0.5, TIME_PARAMETERS);
        var management = management(net.plant());

        net.houseAsks(-200.0);
        management.manageHeating(net.timeVariables());
        assertEquals(200.0, ates.getLastFlows().get(OL_EnergyCarriers.HEAT), TOLERANCE);
        assertEquals(200.0, net.plant().currentAssetFlowsMap_kW.get(OL_AssetFlowCategories.heatIntoATES_kW), TOLERANCE);
        assertEquals(0.0, net.plant().currentAssetFlowsMap_kW.get(OL_AssetFlowCategories.heatOutOfATES_kW), TOLERANCE);
        assertEquals(5_000.0 + 50.0, ates.getRemainingHeatStorageHeat_kWh(), TOLERANCE);
    }

    @Test
    void theRunStopsWhenTheAtesCannotFollowTheNetwork() {
        // More power than the ATES has.
        Network tooMuch = network();
        new EAStorageHeatATES(tooMuch.plant(), 1000.0, 10_000.0, 15.0, 1.0, TIME_PARAMETERS);
        var tooMuchManagement = management(tooMuch.plant());
        tooMuch.houseAsks(1200.0);
        assertThrows(RuntimeException.class, () -> tooMuchManagement.manageHeating(tooMuch.timeVariables()));

        // Run empty: 500 kW for a quarter of an hour is 125 kWh, the ATES holds 100.
        Network empty = network();
        new EAStorageHeatATES(empty.plant(), 1000.0, 100.0, 15.0, 1.0, TIME_PARAMETERS);
        var emptyManagement = management(empty.plant());
        empty.houseAsks(500.0);
        RuntimeException ranEmpty = assertThrows(RuntimeException.class, () -> emptyManagement.manageHeating(empty.timeVariables()));
        assertTrue(ranEmpty.getMessage().contains("empty"), ranEmpty.getMessage());

        // Full, while the network has heat to spare.
        Network full = network();
        new EAStorageHeatATES(full.plant(), 1000.0, 10_000.0, 15.0, 1.0, TIME_PARAMETERS);
        var fullManagement = management(full.plant());
        full.houseAsks(-200.0);
        RuntimeException ranFull = assertThrows(RuntimeException.class, () -> fullManagement.manageHeating(full.timeVariables()));
        assertTrue(ranFull.getMessage().contains("full"), ranFull.getMessage());
    }

    @Test
    void theManagementWantsAnAtesAndNoOtherHeatSource() {
        Network noAtes = network();
        var noAtesManagement = management(noAtes.plant());
        noAtes.houseAsks(100.0);
        assertThrows(RuntimeException.class, () -> noAtesManagement.manageHeating(noAtes.timeVariables()));

        Network withBurner = network();
        new EAStorageHeatATES(withBurner.plant(), 1000.0, 10_000.0, 15.0, 1.0, TIME_PARAMETERS);
        new EAConversionGasBurner(withBurner.plant(), 500.0, 0.9, TIME_PARAMETERS, 70.0);
        var withBurnerManagement = management(withBurner.plant());
        withBurner.houseAsks(100.0);
        assertThrows(RuntimeException.class, () -> withBurnerManagement.manageHeating(withBurner.timeVariables()));

        assertThrows(RuntimeException.class, () -> new HeatingManagementDistrictHeatingATES(
                withBurner.plant(), TIME_PARAMETERS, OL_GridConnectionHeatingType.GAS_BURNER));
    }

    @Test
    void bothCategoriesAreActiveAndTheAtesHasItsOwnAssetType() {
        Network net = network();
        new EAStorageHeatATES(net.plant(), 1000.0, 10_000.0, 15.0, 1.0, TIME_PARAMETERS);

        // Like the batteries: the asset names one category, the other comes along.
        assertTrue(net.plant().liveData.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.heatIntoATES_kW));
        assertTrue(net.plant().liveData.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.heatOutOfATES_kW));
        AssetsMetaData updated = new AssetsMetaData();
        updated.updateActiveAssetData(new ArrayList<GridConnection>(List.of(net.plant())));
        assertTrue(updated.activeAssetFlows.contains(OL_AssetFlowCategories.heatIntoATES_kW));
        assertTrue(updated.activeAssetFlows.contains(OL_AssetFlowCategories.heatOutOfATES_kW));

        // Not a heat buffer: the cost chart prices STORAGE_HEAT by the kWh, and an ATES is far bigger.
        AssetsMetaData saved = new AssetsMetaData();
        saved.saveActiveAssetAndCapacities(new ArrayList<GridConnection>(List.of(net.plant())));
        assertFalse(saved.getActiveAssets().contains(OL_EnergyAssetType.STORAGE_HEAT));
        assertEquals(1000.0, saved.getActiveAssetCapacity_kW(OL_EnergyAssetType.STORAGE_HEAT_ATES), TOLERANCE);
        assertEquals(10_000.0, saved.getActiveAssetStorageCapacity_kWh(OL_EnergyAssetType.STORAGE_HEAT_ATES), 1e-6);
    }

    @Test
    void theAtesStartsAgainFromItsInitialStateOfChargeAfterAReset() {
        Network net = network();
        EAStorageHeatATES ates = new EAStorageHeatATES(net.plant(), 1000.0, 10_000.0, 15.0, 1.0, TIME_PARAMETERS);
        var management = management(net.plant());
        net.houseAsks(800.0);
        management.manageHeating(net.timeVariables());
        assertEquals(10_000.0 - 200.0, ates.getRemainingHeatStorageHeat_kWh(), TOLERANCE);

        ates.storeStatesAndReset();
        assertEquals(1.0, ates.getCurrentStateOfCharge_fr(), TOLERANCE);
        ates.restoreStates();
        assertEquals(10_000.0 - 200.0, ates.getRemainingHeatStorageHeat_kWh(), TOLERANCE);
    }

    @Test
    void theConstructorRejectsImpossibleSizes() {
        Network net = network();
        assertThrows(IllegalArgumentException.class, () -> new EAStorageHeatATES(net.plant(), 0.0, 10_000.0, 15.0, 1.0, TIME_PARAMETERS));
        assertThrows(IllegalArgumentException.class, () -> new EAStorageHeatATES(net.plant(), 1000.0, 0.0, 15.0, 1.0, TIME_PARAMETERS));
        assertThrows(IllegalArgumentException.class, () -> new EAStorageHeatATES(net.plant(), 1000.0, 10_000.0, 15.0, 1.5, TIME_PARAMETERS));
        assertThrows(IllegalArgumentException.class, () -> new EAStorageHeatATES(net.plant(), 1000.0, 10_000.0, 15.0, Double.NaN, TIME_PARAMETERS));
    }

    private static HeatingManagementDistrictHeatingATES management(GCDistrictHeating plant) {
        return new HeatingManagementDistrictHeatingATES(plant, TIME_PARAMETERS, OL_GridConnectionHeatingType.ATES);
    }

    private static Network network() {
        EnergyModel energyModel = new EnergyModel();
        energyModel.timeParameters = TIME_PARAMETERS;
        TimeVariables timeVariables = new TimeVariables(0, TIME_PARAMETERS);
        energyModel.timeVariables = timeVariables;
        energyModel.isInitialized = true;

        GridNode root = heatNode(energyModel, "H0", OL_HeatNodeType.ROOT, null);
        GridNode street = heatNode(energyModel, "H1", OL_HeatNodeType.DISTRIBUTION, root);

        GCHouse house = energyModel.addHouse();
        house.energyModel = energyModel;
        house.onCreate();
        house.isActive = true;
        house.parentNodeHeatID = "H1";
        house.parentNodeHeat = street;
        street.connectToChild(house);

        GCDistrictHeating plant = energyModel.addDistrictHeatingSystem();
        plant.energyModel = energyModel;
        plant.onCreate();
        plant.gridConnectionID = "ATES_PLANT";
        plant.parentNodeHeatID = "H0";
        plant.parentNodeHeat = root;
        plant.isActive = true;
        root.connectToChild(plant);
        return new Network(energyModel, timeVariables, house, plant);
    }

    private static GridNode heatNode(EnergyModel energyModel, String id, OL_HeatNodeType heatNodeType, GridNode parent) {
        GridNode gn = energyModel.addGridNode();
        gn.energyModel = energyModel;
        gn.onCreate();
        gn.gridNodeID = id;
        gn.energyCarrier = OL_EnergyCarriers.HEAT;
        gn.heatNodeType = heatNodeType;
        if (parent != null) {
            gn.parentNodeID = parent.gridNodeID;
            parent.connectToChild(gn);
        }
        return gn;
    }
}
