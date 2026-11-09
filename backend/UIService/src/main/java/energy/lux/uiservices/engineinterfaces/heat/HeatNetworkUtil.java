package energy.lux.uiservices.engineinterfaces.heat;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.energyassets.J_EAConversionGasBurner;
import energy.lux.engine.energyassets.J_EAConversionHeatDeliverySet;
import energy.lux.engine.energyassets.J_EAConversionHeatPump;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.optionlists.OL_AmbientTempType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import java.util.ArrayList;
import java.util.List;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static java.lang.Math.min;

/**
 * Puts all homes on a simple heat network, or takes them off it again.
 *
 * <p>There are two kinds of network. On the high-temperature (HT) network each home gets a heat delivery set. On
 * the low-temperature (LT) network each home gets a small heat pump that raises the network heat to a usable
 * temperature. When the model has no heat network yet, one is added. It has no heat source of its own, so the heat
 * the homes take from it counts as import.
 *
 * <p>Only active homes that have a heating system take part, the same homes the household heating sliders count.
 */
public class HeatNetworkUtil {
    // The small heat pump in a home on the LT network: a third of the home's peak heat demand, with a cap.
    private static final double LT_HEATPUMP_MAX_ELECTRIC_CAPACITY_KW = 1.0;
    private static final double LT_HEATPUMP_EFFICIENCY_FR = 0.5;
    private static final double LT_HEATPUMP_OUTPUT_TEMPERATURE_DEGC = 50.0;
    // The water in the LT network, which is where the heat pump takes its heat from.
    private static final double LT_NETWORK_TEMPERATURE_DEGC = 15.0;

    // Reader
    /**
     * 1 when every active home with a heating system is on this kind of heat network, otherwise 0.
     */
    public static double heatNetworkActive(List<GCHouse> houses, OL_GridConnectionHeatingType networkType) {
        return allHaveHeatingType(housesWithHeating(houses), networkType) ? 1 : 0;
    }

    // Effect
    /**
     * Puts every active home with a heating system on this kind of heat network, or takes them all off it and gives
     * each a gas boiler. Nothing changes when the homes already are where the value asks for: the "off" of a box that
     * is not ticked must not undo a heating slider that was moved just before it.
     */
    public static void setHeatNetwork(
            EnergyModel em,
            List<GCHouse> houses,
            OL_GridConnectionHeatingType networkType,
            boolean connect
    ) {
        List<GCHouse> heated = housesWithHeating(houses);
        if (heated.isEmpty() || connect == allHaveHeatingType(heated, networkType)) {
            return;
        }
        if (!connect) {
            heated.forEach(house -> backToGasBoiler(em, house));
            return;
        }
        GridNode network = heatNetwork(em);
        for (GCHouse house : heated) {
            if (networkType == OL_GridConnectionHeatingType.DISTRICTHEAT) {
                connectToHTNetwork(em, house, network);
            } else {
                connectToLTNetwork(em, house, network);
            }
        }
    }

    /**
     * What a household heating slider does: set the share of homes with this heating type. When all homes are on a
     * heat network, they first go back to a gas boiler. Otherwise the homes the slider does not switch would stay on
     * the network, where no slider shows them, and the homes it does switch would keep their link to the network.
     */
    public static void setHouseholdHeatingType_pct(
            EnergyModel em,
            List<GCHouse> houses,
            OL_GridConnectionHeatingType heatingType,
            double pct
    ) {
        List<GCHouse> heated = housesWithHeating(houses);
        if (allHaveHeatingType(heated, OL_GridConnectionHeatingType.DISTRICTHEAT)
                || allHaveHeatingType(heated, OL_GridConnectionHeatingType.LT_DISTRICTHEAT)) {
            heated.forEach(house -> backToGasBoiler(em, house));
        }
        HeatingSystemsUtil.setHeatingClamped(em, houses, em.orderedCollections.orderedHeatingHouses, heatingType, pct);
    }

    private static List<GCHouse> housesWithHeating(List<GCHouse> houses) {
        List<GCHouse> heated = new ArrayList<>();
        for (GCHouse house : houses) {
            if (house.f_isActive() && house.f_getCurrentHeatingType() != OL_GridConnectionHeatingType.NONE) {
                heated.add(house);
            }
        }
        return heated;
    }

    private static boolean allHaveHeatingType(List<GCHouse> heated, OL_GridConnectionHeatingType heatingType) {
        if (heated.isEmpty()) {
            return false;
        }
        for (GCHouse house : heated) {
            if (house.f_getCurrentHeatingType() != heatingType) {
                return false;
            }
        }
        return true;
    }

    private static void connectToHTNetwork(EnergyModel em, GCHouse house, GridNode network) {
        house.f_removeAllHeatingAssets();
        linkToNetwork(house, network);
        new J_EAConversionHeatDeliverySet(
                house,
                HeatingSystemsUtil.calculatePeakHeatDemand_kW(house),
                em.avgc_data.avgEfficiencyDistrictHeatingDeliverySet_fr(),
                em.p_timeParameters,
                em.avgc_data.avgOutputTemperatureDistrictHeatingDeliverySet_degC()
        );
        house.f_addHeatManagement(OL_GridConnectionHeatingType.DISTRICTHEAT, false);
    }

    private static void connectToLTNetwork(EnergyModel em, GCHouse house, GridNode network) {
        house.f_removeAllHeatingAssets();
        linkToNetwork(house, network);
        double electricCapacity_kW =
                min(HeatingSystemsUtil.calculatePeakHeatDemand_kW(house) / 3, LT_HEATPUMP_MAX_ELECTRIC_CAPACITY_KW);
        J_EAConversionHeatPump heatPump = new J_EAConversionHeatPump(
                house,
                electricCapacity_kW,
                LT_HEATPUMP_EFFICIENCY_FR,
                em.p_timeParameters,
                LT_HEATPUMP_OUTPUT_TEMPERATURE_DEGC,
                em.pp_ambientTemperature_degC.getCurrentValue(),
                0,
                1,
                OL_AmbientTempType.HEAT_GRID
        );
        // The network water keeps the same temperature all year, so the heat pump is set to it once, here.
        heatPump.updateParameters(LT_NETWORK_TEMPERATURE_DEGC, LT_HEATPUMP_OUTPUT_TEMPERATURE_DEGC);
        house.f_addHeatManagement(OL_GridConnectionHeatingType.LT_DISTRICTHEAT, false);
    }

    private static void backToGasBoiler(EnergyModel em, GCHouse house) {
        house.f_removeAllHeatingAssets();
        house.p_parentNodeHeat = null;
        house.p_parentNodeHeatID = null;
        new J_EAConversionGasBurner(
                house,
                HeatingSystemsUtil.calculatePeakHeatDemand_kW(house),
                em.avgc_data.avgEfficiencyGasBurner_fr(),
                em.p_timeParameters,
                em.avgc_data.avgOutputTemperatureGasBurner_degC()
        );
        house.f_addHeatManagement(OL_GridConnectionHeatingType.GAS_BURNER, false);
    }

    private static void linkToNetwork(GCHouse house, GridNode network) {
        house.p_parentNodeHeat = network;
        house.p_parentNodeHeatID = network.p_gridNodeID;
    }

    /**
     * The model's top-level heat network, or a new one when there is none yet.
     */
    private static GridNode heatNetwork(EnergyModel em) {
        GridNode network = findFirst(em.f_getRootGridNodes(), node -> node.p_energyCarrier == OL_EnergyCarriers.HEAT);
        return network != null ? network : HeatingSystemsUtil.createNewHeatGrid(em);
    }
}
