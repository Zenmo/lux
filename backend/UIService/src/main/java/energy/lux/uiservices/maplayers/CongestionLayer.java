package energy.lux.uiservices.maplayers;

import energy.lux.engine.GridNode;
import energy.lux.engine.datastructures.ZeroAccumulator;
import energy.lux.engine.gis.GIS_Building;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import java.util.function.Function;

/**
 * The congestion map layer: how heavily a grid node was loaded in the year that was run, as a share of its
 * capacity, for taking power from the grid and for feeding it in.
 */
public final class CongestionLayer {

    private CongestionLayer() {
    }

    /**
     * The highest power taken through the node in the year, as a share of its capacity. Empty when the node
     * has no capacity.
     */
    public static Double offtakeLoadOf(GridNode gridNode) {
        Double capacity_kW = capacityOf(gridNode);
        if (capacity_kW == null) {
            return null;
        }
        ZeroAccumulator balance = balanceOf(gridNode);
        double highest_kW = balance == null ? 0.0 : finiteOrZero(balance.getMaxPower_kW());
        return Math.max(highest_kW, 0.0) / capacity_kW;
    }

    /**
     * The highest power fed in through the node in the year, as a share of its capacity. Empty when the node
     * has no capacity.
     */
    public static Double feedinLoadOf(GridNode gridNode) {
        Double capacity_kW = capacityOf(gridNode);
        if (capacity_kW == null) {
            return null;
        }
        ZeroAccumulator balance = balanceOf(gridNode);
        double lowest_kW = balance == null ? 0.0 : finiteOrZero(balance.getMinPower_kW());
        return Math.max(-lowest_kW, 0.0) / capacity_kW;
    }

    /**
     * A building takes the highest offtake share of the grid nodes its connections hang from, so the
     * busiest one shows.
     */
    public static Double offtakeLoadOf(GIS_Building building) {
        return highestOf(building, CongestionLayer::offtakeLoadOf);
    }

    /**
     * A building takes the highest feed-in share of the grid nodes its connections hang from.
     */
    public static Double feedinLoadOf(GIS_Building building) {
        return highestOf(building, CongestionLayer::feedinLoadOf);
    }

    private static Double highestOf(GIS_Building building, Function<GridNode, Double> loadOf) {
        Double highest = null;
        for (GridConnection gridConnection : building.c_containedGridConnections) {
            if (!gridConnection.v_isActive || gridConnection.p_parentNodeElectric == null) {
                continue;
            }
            Double load = loadOf.apply(gridConnection.p_parentNodeElectric);
            if (load != null && (highest == null || load > highest)) {
                highest = load;
            }
        }
        return highest;
    }

    private static Double capacityOf(GridNode gridNode) {
        double capacity_kW = gridNode.p_capacity_kW;
        return Double.isFinite(capacity_kW) && capacity_kW > 0 ? capacity_kW : null;
    }

    /**
     * The node's own year balance for its carrier: a heat node keeps a heat balance, every other node an
     * electricity balance. Null before the first year run.
     */
    private static ZeroAccumulator balanceOf(GridNode gridNode) {
        return gridNode.p_energyCarrier == OL_EnergyCarriers.HEAT
                ? gridNode.acc_annualHeatBalance_kW
                : gridNode.acc_annualElectricityBalance_kW;
    }

    private static double finiteOrZero(double power_kW) {
        return Double.isFinite(power_kW) ? power_kW : 0.0;
    }
}
