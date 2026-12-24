package energy.lux.esdl;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.datastructures.ZeroAccumulator;
import energy.lux.engine.gridconnections.GCEnergyProduction;
import energy.lux.engine.gridconnections.GCGridBattery;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridNodeProfileLoaderType;
import energy.lux.engine.optionlists.OL_GridNodeType;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The electricity grid of a model as the ESDL file shows it, read from a model whose year has been simulated: every
 * electricity grid node from the top down, with its capacity, the load it carried in every time step, and the totals
 * of the grid connections on it.
 */
final class EsdlGrid {
    /**
     * One grid node, with the totals of the grid connections on it and the nodes below it.
     */
    static final class Node {
        final String id;
        final OL_GridNodeType type;
        final double capacity_kW;
        final double latitude;
        final double longitude;
        /**
         * What the node carried in every time step: taken from the node above it, minus what it fed back.
         */
        final double[] load_kW;
        /**
         * The totals of the active grid connections on this node; null when it has none.
         */
        final Connections connections;
        final List<Node> children = new ArrayList<>();

        private Node(GridNode node, double[] load_kW, Connections connections) {
            this.id = node.p_gridNodeID;
            this.type = node.p_nodeType;
            this.capacity_kW = node.p_capacity_kW;
            this.latitude = node.p_latitude;
            this.longitude = node.p_longitude;
            this.load_kW = load_kW;
            this.connections = connections;
        }

        /**
         * The id in the file: TNO's tools do not take dots in ids.
         */
        String esdlId() {
            return EsdlGrid.esdlId(id);
        }

        /**
         * What is on and below this node, added up in every time step from the time series in the file: what the
         * grid connections on it use and store, minus what they produce, and what is below the nodes under it.
         */
        double[] loadOfAssets_kW() {
            double[] sum = new double[load_kW.length];
            if (connections != null) {
                for (int t = 0; t < sum.length; t++) {
                    sum[t] += connections.use_kW[t] + connections.heating_kW[t] - connections.solar_kW[t] - connections.wind_kW[t]
                            + connections.battery_kW[t];
                }
            }
            for (Node child : children) {
                add(sum, child.loadOfAssets_kW());
            }
            return sum;
        }

        /**
         * This node and every node below it, from the top down.
         */
        List<Node> withNodesBelow() {
            List<Node> nodes = new ArrayList<>(List.of(this));
            for (Node child : children) {
                nodes.addAll(child.withNodesBelow());
            }
            return nodes;
        }
    }

    /**
     * What the active grid connections on a node use, produce and store in every time step, and the heat that their
     * buildings need. Grid batteries are kept apart; everything else counts in the use, the use for heating, the solar
     * and wind production and the heat demand.
     */
    record Connections(
            int count,
            //How the load of the node was measured, or null when it was not
            OL_GridNodeProfileLoaderType measuredLoad,
            int homes,
            int companies,
            int gridBatteries,
            //Solar parks and wind farms
            int productionSites,
            //The power of the panels on the connections. Those on the measurement point of a measured load count only
            //where they are the panels below the node; a measured net load has none of its own
            double solarPower_kWp,
            double windPower_kW,
            double batteryCapacity_kWh,
            double batteryPower_kW,
            double[] use_kW,
            double[] heating_kW,
            double[] solar_kW,
            double[] wind_kW,
            double[] battery_kW,
            double[] heat_kW
    ) {
        /**
         * Whether the node has connections other than grid batteries and production sites: buildings, chargers, a heat
         * station or a measured load. Such a node always gets the use, the use for heating, the solar panels and the heat
         * demand, also where one of them is zero, so all of them have the same four. A node with only production sites
         * or grid batteries gets only what carries something.
         */
        boolean hasBuildingsOrOthers() {
            return count > gridBatteries + productionSites;
        }

        boolean hasUse() {
            return hasBuildingsOrOthers() || anyNonZero(use_kW);
        }

        boolean hasUseForHeating() {
            return hasBuildingsOrOthers() || anyNonZero(heating_kW);
        }

        boolean hasSolar() {
            return hasBuildingsOrOthers() || solarPower_kWp > 0 || anyNonZero(solar_kW);
        }

        boolean hasHeat() {
            return hasBuildingsOrOthers() || anyNonZero(heat_kW);
        }

        boolean hasWind() {
            return windPower_kW > 0 || anyNonZero(wind_kW);
        }

        boolean hasGridBatteries() {
            return gridBatteries > 0;
        }
    }

    final List<Node> roots;
    final int steps;

    private EsdlGrid(List<Node> roots, int steps) {
        this.roots = roots;
        this.steps = steps;
    }

    /**
     * Every grid node, every root followed by the nodes below it, from the top down.
     */
    List<Node> nodes() {
        List<Node> nodes = new ArrayList<>();
        for (Node root : roots) {
            nodes.addAll(root.withNodesBelow());
        }
        return nodes;
    }

    /**
     * Reads the electricity grid from a model whose year has been simulated. The roots are the electricity nodes without
     * a parent among them. The nodes keep the order in which the model loaded them.
     */
    static EsdlGrid of(EnergyModel energyModel) {
        int steps = steps(energyModel);
        List<GridNode> electricityNodes = energyModel.pop_gridNodes
            .stream()
            .filter(node -> node.p_energyCarrier == OL_EnergyCarriers.ELECTRICITY)
            .toList();
        if (electricityNodes.isEmpty()) {
            throw new IllegalStateException("The model has no electricity grid");
        }
        Map<GridNode, Integer> order = new HashMap<>();
        Set<String> ids = new HashSet<>();
        Set<String> esdlIds = new HashSet<>();
        for (GridNode node : electricityNodes) {
            order.put(node, order.size());
            ids.add(node.p_gridNodeID);
            if (!esdlIds.add(esdlId(node.p_gridNodeID))) {
                throw new IllegalStateException(
                        "Two grid nodes get the same id in the file: " + esdlId(node.p_gridNodeID)
                );
            }
        }
        List<Node> roots = new ArrayList<>();
        for (GridNode node : electricityNodes) {
            if (node.p_parentNodeID == null || !ids.contains(node.p_parentNodeID)) {
                roots.add(node(node, steps, order));
            }
        }
        return new EsdlGrid(roots, steps);
    }

    private static Node node(GridNode gridNode, int steps, Map<GridNode, Integer> order) {
        Node node =
                new Node(
                        gridNode,
                        series(gridNode.acc_annualElectricityBalance_kW, steps),
                        connections(gridNode, steps)
        );
        List<GridNode> children = new ArrayList<>(gridNode.c_connectedGridNodes);
        children.removeIf(child -> child.p_energyCarrier != OL_EnergyCarriers.ELECTRICITY);
        children.sort(Comparator.comparingInt(child -> order.getOrDefault(child, Integer.MAX_VALUE)));
        for (GridNode child : children) {
            node.children.add(node(child, steps, order));
        }
        return node;
    }

    /**
     * The totals of the active grid connections on a node, or null when it has none.
     */
    private static Connections connections(GridNode node, int steps) {
        double[] use = new double[steps];
        double[] heating = new double[steps];
        double[] solar = new double[steps];
        double[] wind = new double[steps];
        double[] battery = new double[steps];
        double[] heat = new double[steps];
        double solarPower_kWp = 0;
        double windPower_kW = 0;
        double batteryCapacity_kWh = 0;
        double batteryPower_kW = 0;
        int count = 0;
        int homes = 0;
        int companies = 0;
        int gridBatteries = 0;
        int productionSites = 0;
        //A measured load comes in as a grid connection of its own, with this id
        String measurementPoint = "GridNode " + node.p_gridNodeID + " profile GC";
        OL_GridNodeProfileLoaderType measuredLoad =
                node.p_profileType == OL_GridNodeProfileLoaderType.NO_PROFILE ? null : node.p_profileType;
        //The panels on that connection are the panels below the node when the load was measured with their production
        //cleaned out: the loader puts them there as one installation. With a measured net load, a panel there only plays
        //back the measured feed-in, with a power that is a guess, so it does not count.
        boolean panelsOnMeasurementPoint = measuredLoad == OL_GridNodeProfileLoaderType.PREPROCESSED_LOAD_ON_VIRTUAL_GC;
        for (GridConnection gc : node.c_connectedGridConnections) {
            if (!gc.v_isActive) {
                continue;
            }
            count++;
            J_RapidRunData year = gc.v_rapidRunData;
            if (year == null) {
                throw new IllegalStateException(
                        gc.p_gridConnectionID + " on " + node.p_gridNodeID + " has no results of the year"
                );
            }
            //Taken from the grid minus fed back: the use of everything on the connection minus its own production
            double[] net = series(year.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY), steps);
            if (gc instanceof GCGridBattery) {
                add(battery, net);
                gridBatteries++;
                batteryCapacity_kWh += year.assetsMetaData.getActiveAssetStorageCapacity_kWh(
                        OL_EnergyAssetType.STORAGE_ELECTRIC
                );
                if (gc.p_batteryAsset != null) {
                    batteryPower_kW += gc.p_batteryAsset.getCapacityElectric_kW();
                }
                continue;
            }
            double[] pv = flow(year, OL_AssetFlowCategories.pvProductionElectric_kW, steps);
            double[] windTurbines = flow(year, OL_AssetFlowCategories.windProductionElectric_kW, steps);
            double[] heatPumps = flow(year, OL_AssetFlowCategories.heatPumpElectricityConsumption_kW, steps);
            double[] heaters = flow(year, OL_AssetFlowCategories.electricHeaterElectricityConsumption_kW, steps);
            //The heat that the building takes in, whatever heats it, and its hot water
            double[] spaceHeating = flow(year, OL_AssetFlowCategories.spaceHeating_kW, steps);
            double[] hotWater = flow(year, OL_AssetFlowCategories.hotWaterConsumption_kW, steps);
            for (int t = 0; t < steps; t++) {
                double forHeating = heatPumps[t] + heaters[t];
                heating[t] += forHeating;
                solar[t] += pv[t];
                wind[t] += windTurbines[t];
                use[t] += net[t] + pv[t] + windTurbines[t] - forHeating;
                heat[t] += spaceHeating[t] + hotWater[t];
            }
            if (panelsOnMeasurementPoint || !measurementPoint.equals(gc.p_gridConnectionID)) {
                solarPower_kWp += year.assetsMetaData.getActiveAssetCapacity_kW(OL_EnergyAssetType.PHOTOVOLTAIC);
            }
            windPower_kW += year.assetsMetaData.getActiveAssetCapacity_kW(OL_EnergyAssetType.WINDMILL);
            if (gc instanceof GCHouse) {
                homes++;
            } else if (gc instanceof GCUtility) {
                companies++;
            } else if (gc instanceof GCEnergyProduction) {
                productionSites++;
            }
        }
        if (count == 0) {
            return null;
        }
        return new Connections(
                count,
                measuredLoad,
                homes,
                companies,
                gridBatteries,
                productionSites,
                solarPower_kWp,
                windPower_kW,
                batteryCapacity_kWh,
                batteryPower_kW,
                use,
                heating,
                solar,
                wind,
                battery,
                heat
        );
    }

    //---- Year series ----
    /**
     * The number of time steps in the simulated year.
     */
    static int steps(EnergyModel energyModel) {
        return (int) Math.round(
                energyModel.p_timeParameters.getRunDuration_h() / energyModel.p_timeParameters.getTimeStep_h()
        );
    }

    /**
     * The values of a year series, or zeros when the model did not keep it.
     */
    static double[] series(ZeroAccumulator accumulator, int steps) {
        if (accumulator == null) {
            return new double[steps];
        }
        double[] values = accumulator.getTimeSeries_kW();
        if (values.length != steps) {
            throw new IllegalStateException("A year series has " + values.length + " values instead of " + steps);
        }
        return values;
    }

    /**
     * The year series of one kind of device, or zeros when there is none.
     */
    static double[] flow(J_RapidRunData year, OL_AssetFlowCategories category, int steps) {
        return series(year.am_assetFlowsAccumulators_kW.get(category), steps);
    }

    static double sum_MWh(double[] power_kW, double timeStep_h) {
        double energy_kWh = 0;
        for (double value_kW : power_kW) {
            energy_kWh += value_kW * timeStep_h;
        }
        return energy_kWh / 1000;
    }

    static double max(double[] values) {
        double max = Double.NEGATIVE_INFINITY;
        for (double value : values) {
            max = Math.max(max, value);
        }
        return max;
    }

    static void add(double[] sum, double[] values) {
        for (int t = 0; t < sum.length; t++) {
            sum[t] += values[t];
        }
    }

    static boolean anyNonZero(double[] values) {
        for (double value : values) {
            if (value != 0) {
                return true;
            }
        }
        return false;
    }

    static double largestDifference(double[] a_kW, double[] b_kW) {
        double largest = 0;
        for (int t = 0; t < a_kW.length; t++) {
            largest = Math.max(largest, Math.abs(a_kW[t] - b_kW[t]));
        }
        return largest;
    }

    /**
     * An id that TNO's tools take: letters, digits, hyphens and underscores; anything else becomes an underscore.
     */
    static String esdlId(String id) {
        return id.replaceAll("[^A-Za-z0-9_-]", "_");
    }
}
