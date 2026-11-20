package energy.lux.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.energyassets.J_EAConversionIronPowderBurner;
import energy.lux.engine.gridconnections.GCDistrictHeating;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingManagementDistrictHeating;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_GridNodeType;
import energy.lux.engine.optionlists.OL_HeatNodeType;
import org.junit.jupiter.api.Test;

/**
 * A heat plant with an iron powder burner, run by the standard heat plant management: the burner follows what
 * the heat network asks for, and below its minimum it still burns at its minimum.
 */
public class IronPowderBurnerHeatPlantTest {
    private static final J_TimeParameters TIME_PARAMS = new J_TimeParameters(0.25, 2023, 0.0, 24.0, 26, 2);
    private static final double TOL = 1e-6;

    @Test
    void theBurnerFollowsTheHeatNetworkAndKeepsToItsMinimum() {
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
        plant.p_gridConnectionID = "PLANT";
        plant.p_parentNodeHeatID = "H0";
        plant.p_parentNodeHeat = root;
        plant.v_isActive = true;
        root.f_connectToChild(plant);
        // 1000 kW of heat, 90% efficient, never burning below a fifth of its full power.
        J_EAConversionIronPowderBurner burner =
                new J_EAConversionIronPowderBurner(plant, 1000.0, 0.9, 0.2, TIME_PARAMS, 90.0);
        J_HeatingManagementDistrictHeating management =
                new J_HeatingManagementDistrictHeating(
                        plant,
                        TIME_PARAMS,
                        OL_GridConnectionHeatingType.IRON_POWDER_BURNER
        );
        // Above its minimum it makes what the network asks for.
        house.fm_currentBalanceFlows_kW.put(OL_EnergyCarriers.HEAT, 500.0);
        management.manageHeating(tv);
        assertEquals(-500.0, burner.getLastFlows().get(OL_EnergyCarriers.HEAT), TOL);
        assertEquals(500.0 / 0.9, burner.getLastFlows().get(OL_EnergyCarriers.IRON_POWDER), TOL);
        // Below its minimum of 200 kW it still burns for 200 kW, and delivers the 100 kW that is asked for.
        house.fm_currentBalanceFlows_kW.put(OL_EnergyCarriers.HEAT, 100.0);
        management.manageHeating(tv);
        assertEquals(-100.0, burner.getLastFlows().get(OL_EnergyCarriers.HEAT), TOL);
        assertEquals(200.0 / 0.9, burner.getLastFlows().get(OL_EnergyCarriers.IRON_POWDER), TOL);
        // Without demand it is off.
        house.fm_currentBalanceFlows_kW.put(OL_EnergyCarriers.HEAT, 0.0);
        management.manageHeating(tv);
        assertEquals(0.0, burner.getLastFlows().get(OL_EnergyCarriers.IRON_POWDER), TOL);
        // More than it can make stops the run, as for the other burners.
        house.fm_currentBalanceFlows_kW.put(OL_EnergyCarriers.HEAT, 1200.0);
        assertThrows(RuntimeException.class, () -> management.manageHeating(tv));
    }

    private static GridNode heatNode(EnergyModel em, String id, OL_HeatNodeType heatNodeType, GridNode parent) {
        GridNode gn = em.add_pop_gridNodes();
        gn.energyModel = em;
        gn.onCreate();
        gn.p_gridNodeID = id;
        gn.p_energyCarrier = OL_EnergyCarriers.HEAT;
        gn.p_nodeType = OL_GridNodeType.MT;
        gn.p_heatNodeType = heatNodeType;
        if (parent != null) {
            gn.p_parentNodeID = parent.p_gridNodeID;
            parent.f_connectToChild(gn);
        }
        return gn;
    }
}
