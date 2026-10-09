package energy.lux.uiservices.charts;

import energy.lux.dto.SankeyDto;
import energy.lux.dto.SankeyFlowDto;
import energy.lux.dto.SankeyNodeDto;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The numbers of the Sankey chart, the picture of the energy flows: where the energy of a scope comes from in
 * a year and where it goes. The chart draws a bar for every source and every use, and a flow from a source to
 * the use it feeds. Worked out on every request, nothing is kept.
 */
public final class SankeyChart {
    /**
     * A flow smaller than this is not drawn, so a carrier the scope does not use leaves no bar behind.
     */
    private static final double SMALLEST_FLOW_MWH = 0.001;

    private static final String OWN_GENERATION = "OWN_GENERATION";
    private static final String CONSUMPTION = "CONSUMPTION";
    private static final String IMPORT = "IMPORT_";
    private static final String EXPORT = "EXPORT_";

    /**
     * The order in which the chart lists the bars: first where the energy comes from, then where it goes.
     */
    private static final List<String> NODE_ORDER = List.of(
            OWN_GENERATION,
            importOf(OL_EnergyCarriers.ELECTRICITY),
            importOf(OL_EnergyCarriers.METHANE),
            importOf(OL_EnergyCarriers.PETROLEUM_FUEL),
            importOf(OL_EnergyCarriers.HEAT),
            importOf(OL_EnergyCarriers.HYDROGEN),
            CONSUMPTION,
            exportOf(OL_EnergyCarriers.ELECTRICITY),
            exportOf(OL_EnergyCarriers.HYDROGEN)
    );

    private SankeyChart() {
    }

    /**
     * The chart of a scope with year results of its own: the area, a connection or a group of connections.
     */
    public static SankeyDto of(J_RapidRunData rapidRunData) {
        double selfConsumed_MWh = rapidRunData.getTotalEnergySelfConsumed_MWh();
        double importElectricity_MWh = imported_MWh(rapidRunData, OL_EnergyCarriers.ELECTRICITY);
        double importMethane_MWh = imported_MWh(rapidRunData, OL_EnergyCarriers.METHANE);
        double importPetroleum_MWh = imported_MWh(rapidRunData, OL_EnergyCarriers.PETROLEUM_FUEL);
        double importHeat_MWh = imported_MWh(rapidRunData, OL_EnergyCarriers.HEAT);
        double importHydrogen_MWh = imported_MWh(rapidRunData, OL_EnergyCarriers.HYDROGEN);
        double exportElectricity_MWh = exported_MWh(rapidRunData, OL_EnergyCarriers.ELECTRICITY);
        double exportHydrogen_MWh = exported_MWh(rapidRunData, OL_EnergyCarriers.HYDROGEN);

        // What the scope generates itself is used by the scope or fed back in. The rest of what it uses is
        // taken from the grid.
        List<SankeyFlowDto> flows = new ArrayList<>();
        addFlow(flows, OWN_GENERATION, CONSUMPTION, selfConsumed_MWh);
        addFlow(flows, importOf(OL_EnergyCarriers.ELECTRICITY), CONSUMPTION, importElectricity_MWh);
        addFlow(flows, importOf(OL_EnergyCarriers.METHANE), CONSUMPTION, importMethane_MWh);
        addFlow(flows, importOf(OL_EnergyCarriers.PETROLEUM_FUEL), CONSUMPTION, importPetroleum_MWh);
        addFlow(flows, importOf(OL_EnergyCarriers.HEAT), CONSUMPTION, importHeat_MWh);
        addFlow(flows, importOf(OL_EnergyCarriers.HYDROGEN), CONSUMPTION, importHydrogen_MWh);
        addFlow(flows, OWN_GENERATION, exportOf(OL_EnergyCarriers.ELECTRICITY), exportElectricity_MWh);
        addFlow(flows, OWN_GENERATION, exportOf(OL_EnergyCarriers.HYDROGEN), exportHydrogen_MWh);

        return new SankeyDto(
                finiteOrNull(selfConsumed_MWh),
                finiteOrNull(importElectricity_MWh),
                finiteOrNull(importMethane_MWh),
                finiteOrNull(importPetroleum_MWh),
                finiteOrNull(importHeat_MWh),
                finiteOrNull(importHydrogen_MWh),
                finiteOrNull(exportElectricity_MWh),
                finiteOrNull(exportHydrogen_MWh),
                flows,
                nodesOf(flows)
        );
    }

    /**
     * What the scope takes from the grid of a carrier in a year. Zero for a carrier it does not use.
     */
    private static double imported_MWh(J_RapidRunData rapidRunData, OL_EnergyCarriers carrier) {
        if (!rapidRunData.activeConsumptionEnergyCarriers.contains(carrier)) {
            return 0;
        }
        return rapidRunData.getTotalImport_MWh(carrier);
    }

    /**
     * What the scope feeds back in of a carrier in a year. Zero for a carrier it does not produce.
     */
    private static double exported_MWh(J_RapidRunData rapidRunData, OL_EnergyCarriers carrier) {
        if (!rapidRunData.activeProductionEnergyCarriers.contains(carrier)) {
            return 0;
        }
        return rapidRunData.getTotalExport_MWh(carrier);
    }

    private static void addFlow(List<SankeyFlowDto> flows, String source, String target, double value_MWh) {
        if (value_MWh > SMALLEST_FLOW_MWH) {
            flows.add(new SankeyFlowDto(source, target, value_MWh));
        }
    }

    /**
     * Every bar that has a flow, with the sum of its flows.
     */
    private static List<SankeyNodeDto> nodesOf(List<SankeyFlowDto> flows) {
        Map<String, Double> totals_MWh = new HashMap<>();
        for (SankeyFlowDto flow : flows) {
            totals_MWh.merge(flow.getSource(), flow.getValue_MWh(), Double::sum);
            totals_MWh.merge(flow.getTarget(), flow.getValue_MWh(), Double::sum);
        }
        List<SankeyNodeDto> nodes = new ArrayList<>();
        for (String node : NODE_ORDER) {
            Double total_MWh = totals_MWh.get(node);
            if (total_MWh != null) {
                nodes.add(new SankeyNodeDto(node, total_MWh));
            }
        }
        return nodes;
    }

    private static String importOf(OL_EnergyCarriers carrier) {
        return IMPORT + carrier;
    }

    private static String exportOf(OL_EnergyCarriers carrier) {
        return EXPORT + carrier;
    }

    private static Double finiteOrNull(double value) {
        return Double.isFinite(value) ? value : null;
    }
}
