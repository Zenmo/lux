package energy.lux.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import energy.lux.engine.dataclasses.AssetsMetaData;
import energy.lux.engine.dataclasses.TimeParameters;
import energy.lux.engine.dataclasses.TimeVariables;
import energy.lux.engine.energyassets.EAConversionIronPowderBurner;
import energy.lux.engine.gridconnections.GCDistrictHeating;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.HeatingManagementDistrictHeating;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_HeatNodeType;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * A heat plant with an iron powder burner, run by the standard heat plant management: the burner makes what
 * the heat network asks for, also when that is little. The year results count it like a gas burner.
 */
public class IronPowderBurnerHeatPlantTest {
    private static final TimeParameters TIME_PARAMETERS = new TimeParameters(0.25, 2023, 0.0, 24.0, 26, 2);
    private static final double TOLERANCE = 1e-6;

    @Test
    void theBurnerFollowsTheHeatNetwork() {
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
        plant.gridConnectionID = "PLANT";
        plant.parentNodeHeatID = "H0";
        plant.parentNodeHeat = root;
        plant.isActive = true;
        root.connectToChild(plant);
        // 1000 kW of heat, 90% efficient.
        EAConversionIronPowderBurner burner =
                new EAConversionIronPowderBurner(plant, 1000.0, 0.9, TIME_PARAMETERS, 90.0);
        HeatingManagementDistrictHeating management =
                new HeatingManagementDistrictHeating(
                        plant,
                        TIME_PARAMETERS,
                        OL_GridConnectionHeatingType.IRON_POWDER_BURNER
        );
        // It makes what the network asks for.
        house.currentBalanceFlowsMap_kW.put(OL_EnergyCarriers.HEAT, 500.0);
        management.manageHeating(timeVariables);
        assertEquals(-500.0, burner.getLastFlows().get(OL_EnergyCarriers.HEAT), TOLERANCE);
        assertEquals(500.0 / 0.9, burner.getLastFlows().get(OL_EnergyCarriers.IRON_POWDER), TOLERANCE);
        // Asked for little, it burns only for that.
        house.currentBalanceFlowsMap_kW.put(OL_EnergyCarriers.HEAT, 100.0);
        management.manageHeating(timeVariables);
        assertEquals(-100.0, burner.getLastFlows().get(OL_EnergyCarriers.HEAT), TOLERANCE);
        assertEquals(100.0 / 0.9, burner.getLastFlows().get(OL_EnergyCarriers.IRON_POWDER), TOLERANCE);
        // Without demand it is off.
        house.currentBalanceFlowsMap_kW.put(OL_EnergyCarriers.HEAT, 0.0);
        management.manageHeating(timeVariables);
        assertEquals(0.0, burner.getLastFlows().get(OL_EnergyCarriers.IRON_POWDER), TOLERANCE);
        // More than it can make stops the run, as for the other burners.
        house.currentBalanceFlowsMap_kW.put(OL_EnergyCarriers.HEAT, 1200.0);
        assertThrows(RuntimeException.class, () -> management.manageHeating(timeVariables));
    }

    @Test
    void theResultsCountTheBurnerByTheIronPowderItCanTakeIn() {
        EnergyModel energyModel = new EnergyModel();
        energyModel.timeParameters = TIME_PARAMETERS;
        energyModel.timeVariables = new TimeVariables(0, TIME_PARAMETERS);
        energyModel.isInitialized = true;
        GCDistrictHeating plant = energyModel.addDistrictHeatingSystem();
        plant.energyModel = energyModel;
        plant.onCreate();
        plant.isActive = true;
        new EAConversionIronPowderBurner(plant, 1000.0, 0.9, TIME_PARAMETERS, 90.0);

        AssetsMetaData assets = new AssetsMetaData();
        assets.saveActiveAssetAndCapacities(new ArrayList<GridConnection>(List.of(plant)));

        // Like the gas burner, its costs go by the power it can take in, so the cost chart shows it.
        assertTrue(assets.getActiveAssets().contains(OL_EnergyAssetType.IRON_POWDER_BURNER));
        assertEquals(1.0, assets.getNumberOfActiveAssets(OL_EnergyAssetType.IRON_POWDER_BURNER), TOLERANCE);
        assertEquals(1000.0 / 0.9, assets.getActiveAssetCapacity_kW(OL_EnergyAssetType.IRON_POWDER_BURNER), TOLERANCE);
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
