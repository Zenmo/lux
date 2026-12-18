package energy.lux.esdl;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.esdl.EsdlGrid.Connections;
import energy.lux.esdl.EsdlGrid.Node;
import esdl.AbstractConductor;
import esdl.Asset;
import esdl.Bus;
import esdl.Consumer;
import esdl.EConnection;
import esdl.EnergyAsset;
import esdl.EnergySystem;
import esdl.GenericProfile;
import esdl.HeatCommodity;
import esdl.HeatingDemand;
import esdl.InPort;
import esdl.MultiplierEnum;
import esdl.OutPort;
import esdl.PhysicalQuantityEnum;
import esdl.Port;
import esdl.Producer;
import esdl.QuantityAndUnitReference;
import esdl.QuantityAndUnitType;
import esdl.Storage;
import esdl.TimeSeriesProfile;
import esdl.Transformer;
import esdl.Transport;
import esdl.UnitEnum;
import org.eclipse.emf.common.util.TreeIterator;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.util.EcoreUtil;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The checks of an export. Before the file is written: every grid node carries what the grid connections on and below
 * it add up to, and the roots carry the whole area. After: the file read back keeps to what TNO's tools ask, holds every
 * time series of the model with its yearly energy, and every grid node in it adds up to the load of the model.
 */
final class EsdlChecks {
    //A difference in load that is only the way the sums were added up
    private static final double LOAD_TOLERANCE_KW = 0.001;
    //A file holds every value rounded to the watt, so a grid node in a file may differ from the model by half a watt for
    //every time series below it, and the yearly energy of a time series by a few kWh
    private static final double ROUNDING_KW = 0.0005;
    private static final double ENERGY_TOLERANCE_MWH = 0.01;

    private EsdlChecks() {
    }

    //---- Checks of the model ----
    /**
     * Every grid node carried in the model, in every time step, what the assets on and below it in the file add up to.
     */
    static void checkNodes(EsdlGrid grid) {
        for (Node node : grid.nodes()) {
            double difference = EsdlGrid.largestDifference(node.load_kW, node.loadOfAssets_kW());
            if (difference > LOAD_TOLERANCE_KW) {
                throw new IllegalStateException(
                        "What is on and below grid node "
                        + node.id
                        + " differs up to "
                        + difference
                        + " kW from the load that it carried in the model"
                );
            }
        }
    }

    /**
     * The roots together carry the whole electricity balance of the area: nothing takes or feeds in outside the grid.
     */
    static void checkRootsAreWholeArea(EnergyModel energyModel, EsdlGrid grid) {
        double[] wholeArea_kW = EsdlGrid.series(
                energyModel.v_rapidRunData.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY),
                grid.steps
        );
        double[] roots_kW = new double[grid.steps];
        for (Node root : grid.roots) {
            EsdlGrid.add(roots_kW, root.load_kW);
        }
        double difference = EsdlGrid.largestDifference(wholeArea_kW, roots_kW);
        if (difference > LOAD_TOLERANCE_KW) {
            throw new IllegalStateException(
                    "The top of the electricity grid differs up to "
                    + difference
                    + " kW from the electricity balance of the whole area: some grid connections are not on the grid"
            );
        }
    }

    //---- Checks of the file ----
    /**
     * Reads the file back and checks it against the model:
     * - it keeps to what TNO's tools ask;
     * - every time series has the yearly energy of the model, and none is missing or extra;
     * - every grid node in it carries the load of the model, added up from the time series on and below it.
     */
    static void checkReadBack(byte[] file, EsdlGrid grid, double timeStep_h) throws IOException {
        EnergySystem read = EsdlWriter.read(file);
        List<String> problems = problems(read);
        if (!problems.isEmpty()) {
            throw new IllegalStateException(
                    "The file does not keep to what TNO's tools ask: " + String.join("; ", problems)
            );
        }
        Map<String, EnergyAsset> assets = assets(read);

        Map<String, double[]> expected = new LinkedHashMap<>();
        for (Node node : grid.nodes()) {
            Connections connections = node.connections;
            if (connections == null) {
                continue;
            }
            String id = node.esdlId();
            if (connections.hasUse()) {
                expected.put(id + EsdlBuilder.USE, connections.use_kW());
            }
            if (connections.hasUseForHeating()) {
                expected.put(id + EsdlBuilder.USE_FOR_HEATING, connections.heating_kW());
            }
            if (connections.hasSolar()) {
                expected.put(id + EsdlBuilder.SOLAR, connections.solar_kW());
            }
            if (connections.hasHeat()) {
                expected.put(id + EsdlBuilder.HEAT, connections.heat_kW());
            }
            if (connections.hasWind()) {
                expected.put(id + EsdlBuilder.WIND, connections.wind_kW());
            }
            if (connections.hasGridBatteries()) {
                expected.put(id + EsdlBuilder.BATTERY, connections.battery_kW());
            }
        }
        int profiles = 0;
        for (EnergyAsset asset : assets.values()) {
            for (Port port : asset.getPort()) {
                double[] inFile = values(port);
                if (inFile == null) {
                    continue;
                }
                profiles++;
                double[] model = expected.get(asset.getId());
                if (model == null) {
                    throw new IllegalStateException(
                            "The file has a time series on " + asset.getId() + " that the model has not"
                    );
                }
                if (inFile.length != grid.steps) {
                    throw new IllegalStateException(
                            asset.getId() + " in the file has " + inFile.length + " values instead of " + grid.steps
                    );
                }
                double difference = Math.abs(EsdlGrid.sum_MWh(inFile, timeStep_h) - EsdlGrid.sum_MWh(model, timeStep_h));
                if (difference > ENERGY_TOLERANCE_MWH) {
                    throw new IllegalStateException(
                            asset.getId() + " in the file differs " + difference + " MWh a year from the model"
                    );
                }
            }
        }
        if (profiles != expected.size()) {
            throw new IllegalStateException("The file has " + profiles + " time series instead of " + expected.size());
        }

        for (Node node : grid.nodes()) {
            if (!(assets.get(node.esdlId()) instanceof Transport transport)) {
                throw new IllegalStateException("The file has no grid node " + node.esdlId());
            }
            LoadBelow loadBelow = loadBelow(transport, grid.steps);
            double difference = EsdlGrid.largestDifference(node.load_kW, loadBelow.load_kW());
            if (difference > loadBelow.profiles() * ROUNDING_KW + LOAD_TOLERANCE_KW) {
                throw new IllegalStateException(
                        node.esdlId() + " in the file adds up to a load that differs up to " + difference + " kW from the model"
                );
            }
        }
    }

    /**
     * The assets of a file by their id, in the order of the file.
     */
    static Map<String, EnergyAsset> assets(EnergySystem energySystem) {
        Map<String, EnergyAsset> assets = new LinkedHashMap<>();
        for (Asset asset : energySystem.getInstance().getFirst().getArea().getAsset()) {
            if (asset instanceof EnergyAsset energyAsset) {
                assets.put(asset.getId(), energyAsset);
            }
        }
        return assets;
    }

    /**
     * The values of the one time series of a port, or null when it has none.
     */
    static double[] values(Port port) {
        List<GenericProfile> profiles = port.getProfile();
        if (profiles.isEmpty()) {
            return null;
        }
        if (profiles.size() > 1 || !(profiles.getFirst() instanceof TimeSeriesProfile profile)) {
            throw new IllegalStateException("Port " + port.getId() + " should have one time series");
        }
        double[] values = new double[profile.getValues().size()];
        for (int t = 0; t < values.length; t++) {
            values[t] = profile.getValues().get(t);
        }
        return values;
    }

    /**
     * The values of the time series of an asset: on the in port of a demand or battery, on the out port of a producer.
     */
    static double[] values(EnergyAsset asset) {
        for (Port port : asset.getPort()) {
            double[] values = values(port);
            if (values != null) {
                return values;
            }
        }
        throw new IllegalStateException("Asset " + asset.getId() + " has no time series");
    }

    /**
     * The load of a grid node in a file, added up from the time series on and below it: what the demands and batteries
     * take, minus what the producers feed in, through every node below it. Also counts the time series.
     */
    record LoadBelow(double[] load_kW, int profiles) {}

    static LoadBelow loadBelow(Transport node, int steps) {
        double[] load = new double[steps];
        int profiles = 0;
        for (Port port : node.getPort()) {
            if (port instanceof OutPort out) {
                for (InPort in : out.getConnectedTo()) {
                    EnergyAsset below = in.getEnergyasset();
                    if (below instanceof Consumer || below instanceof Storage) {
                        EsdlGrid.add(load, values(in));
                        profiles++;
                    } else if (below instanceof Transport transport) {
                        LoadBelow loadBelow = loadBelow(transport, steps);
                        EsdlGrid.add(load, loadBelow.load_kW());
                        profiles += loadBelow.profiles();
                    } else {
                        throw new IllegalStateException(
                                below.getId() + " below " + node.getId() + " is neither a demand, a battery nor a grid node"
                        );
                    }
                }
            } else if (port instanceof InPort in) {
                for (OutPort out : in.getConnectedTo()) {
                    if (out.getEnergyasset() instanceof Producer) {
                        double[] production = values(out);
                        for (int t = 0; t < steps; t++) {
                            load[t] -= production[t];
                        }
                        profiles++;
                    }
                }
            }
        }
        return new LoadBelow(load, profiles);
    }

    /**
     * What TNO's tools ask of a file. Returns what is wrong, empty when nothing is.
     * - No id holds a dot.
     * - Grid nodes have no time series: the loads sit on the demands, producers and batteries only.
     * - Every heat demand has one heat port in and one out, both left unconnected.
     * - The power of every demand is at least the peak of its time series, and every time series is power in kW.
     */
    static List<String> problems(EnergySystem energySystem) {
        List<String> problems = new ArrayList<>();
        if (energySystem.getId().contains(".")) {
            problems.add("The id of the energy system holds a dot");
        }
        TreeIterator<EObject> contents = energySystem.eAllContents();
        while (contents.hasNext()) {
            EObject object = contents.next();
            String id = EcoreUtil.getID(object);
            if (id != null && id.contains(".")) {
                problems.add("The id " + id + " holds a dot");
            }
            if (object instanceof TimeSeriesProfile profile
                    && !(profile.getProfileQuantityAndUnit() instanceof QuantityAndUnitReference unit
                    && unit.getReference() instanceof QuantityAndUnitType type
                    && type.getPhysicalQuantity() == PhysicalQuantityEnum.POWER
                    && type.getMultiplier() == MultiplierEnum.KILO
                    && type.getUnit() == UnitEnum.WATT)) {
                problems.add("The time series " + profile.getId() + " is not power in kW");
            }
        }
        for (EnergyAsset asset : assets(energySystem).values()) {
            if (asset instanceof Transformer
                    || asset instanceof Bus
                    || asset instanceof AbstractConductor
                    || asset instanceof EConnection) {
                for (Port port : asset.getPort()) {
                    if (!port.getProfile().isEmpty()) {
                        problems.add("The grid node " + asset.getId() + " has a time series");
                    }
                }
            }
            if (asset instanceof HeatingDemand heatDemand) {
                long in = heatDemand
                    .getPort()
                    .stream()
                    .filter(port -> port instanceof InPort && port.getCarrier() instanceof HeatCommodity)
                    .count();
                long out = heatDemand
                    .getPort()
                    .stream()
                    .filter(port -> port instanceof OutPort && port.getCarrier() instanceof HeatCommodity)
                    .count();
                boolean connected = heatDemand
                    .getPort()
                    .stream()
                    .anyMatch(port -> port instanceof InPort inPort
                            ? !inPort.getConnectedTo().isEmpty()
                            : !((OutPort) port).getConnectedTo().isEmpty());
                if (heatDemand.getPort().size() != 2 || in != 1 || out != 1 || connected) {
                    problems.add(
                            "The heat demand " + asset.getId() + " should have one heat port in and one out, unconnected"
                    );
                }
            }
            if (asset instanceof Consumer demand) {
                double peak_W = EsdlGrid.max(values(asset)) * 1000;
                if (peak_W > 0 && demand.getPower() < peak_W - 1e-6) {
                    problems.add(
                            "The power of "
                            + asset.getId()
                            + " is "
                            + demand.getPower()
                            + " W, below the peak of its"
                            + " time series, "
                            + peak_W
                            + " W"
                    );
                }
            }
        }
        return problems;
    }
}
