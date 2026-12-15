package energy.lux.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.dataclasses.J_AssetsMetaData;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.energyassets.J_EAConversionGasBurner;
import energy.lux.engine.energyassets.J_EAStorageHeatWKO;
import energy.lux.engine.gridconnections.GCDistrictHeating;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementDistrictHeatingWKO;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_HeatNodeType;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * A heat plant fed by a WKO (J_EAStorageHeatWKO, run by J_HeatingManagementDistrictHeatingWKO): it gives the heat
 * network what it asks for, takes in what the network has to spare, books both under their own asset flow categories,
 * and stops the run when it cannot follow the network.
 */
public class WKOHeatPlantTest {
    private static final J_TimeParameters TIME_PARAMS = new J_TimeParameters(0.25, 2023, 0.0, 24.0, 26, 2);
    private static final double TOL = 1e-6;

    /** A plant with a WKO on a heat network with one house, whose heat demand the tests set directly. */
    private record Network(EnergyModel em, J_TimeVariables tv, GCHouse house, GCDistrictHeating plant) {
        void houseAsks(double heat_kW) {
            house.fm_currentBalanceFlows_kW.put(OL_EnergyCarriers.HEAT, heat_kW);
            plant.fm_currentAssetFlows_kW.clear();
        }
    }

    @Test
    void theWkoGivesWhatTheNetworkAsksAndBooksItAsHeatOutOfTheWko() {
        Network net = network();
        J_EAStorageHeatWKO wko = new J_EAStorageHeatWKO(net.plant(), 1000.0, 10_000.0, 15.0, 1.0, TIME_PARAMS);
        var management = management(net.plant());

        net.houseAsks(500.0);
        management.manageHeating(net.tv());
        assertEquals(-500.0, wko.getLastFlows().get(OL_EnergyCarriers.HEAT), TOL);
        assertEquals(500.0, net.plant().fm_currentAssetFlows_kW.get(OL_AssetFlowCategories.heatOutOfWKO_kW), TOL);
        assertEquals(0.0, net.plant().fm_currentAssetFlows_kW.get(OL_AssetFlowCategories.heatIntoWKO_kW), TOL);
        // A quarter of an hour at 500 kW.
        assertEquals(10_000.0 - 125.0, wko.getRemainingHeatStorageHeat_kWh(), TOL);

        // Without demand it does nothing.
        net.houseAsks(0.0);
        management.manageHeating(net.tv());
        assertEquals(0.0, wko.getLastFlows().get(OL_EnergyCarriers.HEAT), TOL);
        assertEquals(10_000.0 - 125.0, wko.getRemainingHeatStorageHeat_kWh(), TOL);
    }

    @Test
    void theWkoTakesInWhatTheNetworkHasToSpare() {
        Network net = network();
        J_EAStorageHeatWKO wko = new J_EAStorageHeatWKO(net.plant(), 1000.0, 10_000.0, 15.0, 0.5, TIME_PARAMS);
        var management = management(net.plant());

        net.houseAsks(-200.0);
        management.manageHeating(net.tv());
        assertEquals(200.0, wko.getLastFlows().get(OL_EnergyCarriers.HEAT), TOL);
        assertEquals(200.0, net.plant().fm_currentAssetFlows_kW.get(OL_AssetFlowCategories.heatIntoWKO_kW), TOL);
        assertEquals(0.0, net.plant().fm_currentAssetFlows_kW.get(OL_AssetFlowCategories.heatOutOfWKO_kW), TOL);
        assertEquals(5_000.0 + 50.0, wko.getRemainingHeatStorageHeat_kWh(), TOL);
    }

    @Test
    void theRunStopsWhenTheWkoCannotFollowTheNetwork() {
        // More power than the WKO has.
        Network tooMuch = network();
        new J_EAStorageHeatWKO(tooMuch.plant(), 1000.0, 10_000.0, 15.0, 1.0, TIME_PARAMS);
        var tooMuchManagement = management(tooMuch.plant());
        tooMuch.houseAsks(1200.0);
        assertThrows(RuntimeException.class, () -> tooMuchManagement.manageHeating(tooMuch.tv()));

        // Run empty: 500 kW for a quarter of an hour is 125 kWh, the WKO holds 100.
        Network empty = network();
        new J_EAStorageHeatWKO(empty.plant(), 1000.0, 100.0, 15.0, 1.0, TIME_PARAMS);
        var emptyManagement = management(empty.plant());
        empty.houseAsks(500.0);
        RuntimeException ranEmpty = assertThrows(RuntimeException.class, () -> emptyManagement.manageHeating(empty.tv()));
        assertTrue(ranEmpty.getMessage().contains("empty"), ranEmpty.getMessage());

        // Full, while the network has heat to spare.
        Network full = network();
        new J_EAStorageHeatWKO(full.plant(), 1000.0, 10_000.0, 15.0, 1.0, TIME_PARAMS);
        var fullManagement = management(full.plant());
        full.houseAsks(-200.0);
        RuntimeException ranFull = assertThrows(RuntimeException.class, () -> fullManagement.manageHeating(full.tv()));
        assertTrue(ranFull.getMessage().contains("full"), ranFull.getMessage());
    }

    @Test
    void theManagementWantsAWkoAndNoOtherHeatSource() {
        Network noWko = network();
        var noWkoManagement = management(noWko.plant());
        noWko.houseAsks(100.0);
        assertThrows(RuntimeException.class, () -> noWkoManagement.manageHeating(noWko.tv()));

        Network withBurner = network();
        new J_EAStorageHeatWKO(withBurner.plant(), 1000.0, 10_000.0, 15.0, 1.0, TIME_PARAMS);
        new J_EAConversionGasBurner(withBurner.plant(), 500.0, 0.9, TIME_PARAMS, 70.0);
        var withBurnerManagement = management(withBurner.plant());
        withBurner.houseAsks(100.0);
        assertThrows(RuntimeException.class, () -> withBurnerManagement.manageHeating(withBurner.tv()));

        assertThrows(RuntimeException.class, () -> new J_HeatingManagementDistrictHeatingWKO(
                withBurner.plant(), TIME_PARAMS, OL_GridConnectionHeatingType.GAS_BURNER));
    }

    @Test
    void bothCategoriesAreActiveAndTheWkoHasItsOwnAssetType() {
        Network net = network();
        new J_EAStorageHeatWKO(net.plant(), 1000.0, 10_000.0, 15.0, 1.0, TIME_PARAMS);

        // Like the batteries: the asset names one category, the other comes along.
        assertTrue(net.plant().v_liveData.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.heatIntoWKO_kW));
        assertTrue(net.plant().v_liveData.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.heatOutOfWKO_kW));
        J_AssetsMetaData updated = new J_AssetsMetaData();
        updated.updateActiveAssetData(new ArrayList<GridConnection>(List.of(net.plant())));
        assertTrue(updated.activeAssetFlows.contains(OL_AssetFlowCategories.heatIntoWKO_kW));
        assertTrue(updated.activeAssetFlows.contains(OL_AssetFlowCategories.heatOutOfWKO_kW));

        // Not a heat buffer: the cost chart prices STORAGE_HEAT by the kWh, and a WKO is far bigger.
        J_AssetsMetaData saved = new J_AssetsMetaData();
        saved.saveActiveAssetAndCapacities(new ArrayList<GridConnection>(List.of(net.plant())));
        assertFalse(saved.getActiveAssets().contains(OL_EnergyAssetType.STORAGE_HEAT));
        assertEquals(1000.0, saved.getActiveAssetCapacity_kW(OL_EnergyAssetType.STORAGE_HEAT_WKO), TOL);
        assertEquals(10_000.0, saved.getActiveAssetStorageCapacity_kWh(OL_EnergyAssetType.STORAGE_HEAT_WKO), 1e-6);
    }

    @Test
    void theWkoStartsAgainFromItsInitialStateOfChargeAfterAReset() {
        Network net = network();
        J_EAStorageHeatWKO wko = new J_EAStorageHeatWKO(net.plant(), 1000.0, 10_000.0, 15.0, 1.0, TIME_PARAMS);
        var management = management(net.plant());
        net.houseAsks(800.0);
        management.manageHeating(net.tv());
        assertEquals(10_000.0 - 200.0, wko.getRemainingHeatStorageHeat_kWh(), TOL);

        wko.storeStatesAndReset();
        assertEquals(1.0, wko.getCurrentStateOfCharge_fr(), TOL);
        wko.restoreStates();
        assertEquals(10_000.0 - 200.0, wko.getRemainingHeatStorageHeat_kWh(), TOL);
    }

    @Test
    void theConstructorRejectsImpossibleSizes() {
        Network net = network();
        assertThrows(IllegalArgumentException.class, () -> new J_EAStorageHeatWKO(net.plant(), 0.0, 10_000.0, 15.0, 1.0, TIME_PARAMS));
        assertThrows(IllegalArgumentException.class, () -> new J_EAStorageHeatWKO(net.plant(), 1000.0, 0.0, 15.0, 1.0, TIME_PARAMS));
        assertThrows(IllegalArgumentException.class, () -> new J_EAStorageHeatWKO(net.plant(), 1000.0, 10_000.0, 15.0, 1.5, TIME_PARAMS));
        assertThrows(IllegalArgumentException.class, () -> new J_EAStorageHeatWKO(net.plant(), 1000.0, 10_000.0, 15.0, Double.NaN, TIME_PARAMS));
    }

    private static J_HeatingManagementDistrictHeatingWKO management(GCDistrictHeating plant) {
        return new J_HeatingManagementDistrictHeatingWKO(plant, TIME_PARAMS, OL_GridConnectionHeatingType.WKO);
    }

    private static Network network() {
        EnergyModel em = new EnergyModel();
        em.p_timeParameters = TIME_PARAMS;
        J_TimeVariables tv = new J_TimeVariables(0, TIME_PARAMS);
        em.p_timeVariables = tv;
        em.b_isInitialized = true;

        GridNode root = heatNode(em, "H0", OL_HeatNodeType.ROOT, null);
        GridNode street = heatNode(em, "H1", OL_HeatNodeType.DISTRIBUTION, root);

        GCHouse house = em.add_Houses();
        house.energyModel = em;
        house.onCreate();
        house.v_isActive = true;
        house.p_parentNodeHeatID = "H1";
        house.p_parentNodeHeat = street;
        street.f_connectToChild(house);

        GCDistrictHeating plant = em.add_DistrictHeatingSystems();
        plant.energyModel = em;
        plant.onCreate();
        plant.p_gridConnectionID = "WKO_PLANT";
        plant.p_parentNodeHeatID = "H0";
        plant.p_parentNodeHeat = root;
        plant.v_isActive = true;
        root.f_connectToChild(plant);
        return new Network(em, tv, house, plant);
    }

    private static GridNode heatNode(EnergyModel em, String id, OL_HeatNodeType heatNodeType, GridNode parent) {
        GridNode gn = em.add_pop_gridNodes();
        gn.energyModel = em;
        gn.onCreate();
        gn.p_gridNodeID = id;
        gn.p_energyCarrier = OL_EnergyCarriers.HEAT;
        gn.p_heatNodeType = heatNodeType;
        if (parent != null) {
            gn.p_parentNodeID = parent.p_gridNodeID;
            parent.f_connectToChild(gn);
        }
        return gn;
    }
}
