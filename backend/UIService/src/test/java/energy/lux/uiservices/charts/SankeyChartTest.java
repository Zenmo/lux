package energy.lux.uiservices.charts;

import static org.junit.jupiter.api.Assertions.assertEquals;

import energy.lux.dto.SankeyFlow;
import energy.lux.dto.SankeyNode;
import energy.lux.dto.SankeyNodeId;
import energy.lux.dto.SankeyTotals;
import energy.lux.engine.dataclasses.AssetsMetaData;
import energy.lux.engine.dataclasses.RapidRunData;
import energy.lux.engine.dataclasses.TimeParameters;
import energy.lux.engine.datastructures.Accumulator;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyCarriers;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The Sankey chart on made-up year results: one week, with a fixed amount per day and per carrier.
 * No model is loaded, so this runs in milliseconds.
 */
public class SankeyChartTest {

    private static final double ROUNDING = 1e-9;

    @Test
    void aScopeThatGeneratesUsesAndFeedsBackInGetsAllItsFlowsAndBars() {
        RapidRunData yearResults = yearResults(
                EnumSet.of(OL_EnergyCarriers.ELECTRICITY, OL_EnergyCarriers.METHANE),
                EnumSet.of(OL_EnergyCarriers.ELECTRICITY, OL_EnergyCarriers.METHANE),
                EnumSet.of(OL_EnergyCarriers.ELECTRICITY)
        );
        // Day one takes 2.4 MWh of electricity and 0.24 MWh of gas, day two feeds 1.2 MWh of electricity back.
        Accumulator electricity = balanceOf(yearResults, OL_EnergyCarriers.ELECTRICITY);
        addDay(electricity, 100);
        addDay(electricity, -50);
        addDay(balanceOf(yearResults, OL_EnergyCarriers.METHANE), 10);
        // The scope uses 4.8 MWh, so 2.16 MWh of it is its own generation.
        addDay(yearResults.dailyAverageFinalEnergyConsumptionAccumulator_kW, 200);

        SankeyTotals chart = chartOf(yearResults);

        assertEquals(
                List.of(
                        "OWN_GENERATION > CONSUMPTION",
                        "IMPORT_ELECTRICITY > CONSUMPTION",
                        "IMPORT_METHANE > CONSUMPTION",
                        "OWN_GENERATION > EXPORT_ELECTRICITY"
                ),
                flowsOf(chart)
        );
        assertFlows(chart, 2.16, 2.4, 0.24, 1.2);
        assertEquals(
                List.of(
                        SankeyNodeId.OWN_GENERATION,
                        SankeyNodeId.IMPORT_ELECTRICITY,
                        SankeyNodeId.IMPORT_METHANE,
                        SankeyNodeId.CONSUMPTION,
                        SankeyNodeId.EXPORT_ELECTRICITY
                ),
                barsOf(chart)
        );
        assertNodes(chart, 2.16 + 1.2, 2.4, 0.24, 2.16 + 2.4 + 0.24, 1.2);
    }

    @Test
    void aFlowUnderOneKilowattHourIsLeftOutAndSoIsItsBar() {
        RapidRunData yearResults = yearResults(
                EnumSet.of(OL_EnergyCarriers.ELECTRICITY, OL_EnergyCarriers.METHANE),
                EnumSet.of(OL_EnergyCarriers.ELECTRICITY, OL_EnergyCarriers.METHANE),
                EnumSet.of(OL_EnergyCarriers.ELECTRICITY)
        );
        addDay(balanceOf(yearResults, OL_EnergyCarriers.ELECTRICITY), 100);
        // Half a kilowatt hour of gas in the whole run.
        addHour(balanceOf(yearResults, OL_EnergyCarriers.METHANE), 0.5);
        addDay(yearResults.dailyAverageFinalEnergyConsumptionAccumulator_kW, 100);
        addHour(yearResults.dailyAverageFinalEnergyConsumptionAccumulator_kW, 0.5);

        SankeyTotals chart = chartOf(yearResults);

        assertEquals(List.of("IMPORT_ELECTRICITY > CONSUMPTION"), flowsOf(chart));
        assertEquals(List.of(SankeyNodeId.IMPORT_ELECTRICITY, SankeyNodeId.CONSUMPTION), barsOf(chart));
        assertNodes(chart, 2.4, 2.4);
    }

    /**
     * Hydrogen is produced here and not used. What the balance shows as taken does not count as import, and
     * neither does a carrier the scope does not have at all.
     */
    @Test
    void aCarrierTheScopeDoesNotUseIsNotTakenFromTheGrid() {
        RapidRunData yearResults = yearResults(
                EnumSet.of(OL_EnergyCarriers.ELECTRICITY, OL_EnergyCarriers.HYDROGEN),
                EnumSet.of(OL_EnergyCarriers.ELECTRICITY),
                EnumSet.of(OL_EnergyCarriers.ELECTRICITY, OL_EnergyCarriers.HYDROGEN)
        );
        addDay(balanceOf(yearResults, OL_EnergyCarriers.ELECTRICITY), 100);
        Accumulator hydrogen = balanceOf(yearResults, OL_EnergyCarriers.HYDROGEN);
        addDay(hydrogen, 5);
        addDay(hydrogen, -30);
        addDay(yearResults.dailyAverageFinalEnergyConsumptionAccumulator_kW, 100);

        SankeyTotals chart = chartOf(yearResults);

        assertEquals(0.72, flowValue(chart, SankeyNodeId.OWN_GENERATION, SankeyNodeId.EXPORT_HYDROGEN), ROUNDING);
        assertEquals(
                List.of("IMPORT_ELECTRICITY > CONSUMPTION", "OWN_GENERATION > EXPORT_HYDROGEN"),
                flowsOf(chart)
        );
        assertFlows(chart, 2.4, 0.72);
        assertEquals(
                List.of(
                        SankeyNodeId.OWN_GENERATION,
                        SankeyNodeId.IMPORT_ELECTRICITY,
                        SankeyNodeId.CONSUMPTION,
                        SankeyNodeId.EXPORT_HYDROGEN
                ),
                barsOf(chart)
        );
        assertNodes(chart, 0.72, 2.4, 2.4, 0.72);
    }

    /**
     * Iron powder that the scope burns is taken from outside, like gas.
     */
    @Test
    void ironPowderTheScopeBurnsIsTakenFromOutside() {
        RapidRunData yearResults = yearResults(
                EnumSet.of(OL_EnergyCarriers.ELECTRICITY, OL_EnergyCarriers.IRON_POWDER),
                EnumSet.of(OL_EnergyCarriers.ELECTRICITY, OL_EnergyCarriers.IRON_POWDER),
                EnumSet.of(OL_EnergyCarriers.ELECTRICITY)
        );
        addDay(balanceOf(yearResults, OL_EnergyCarriers.ELECTRICITY), 100);
        addDay(balanceOf(yearResults, OL_EnergyCarriers.IRON_POWDER), 50);
        addDay(yearResults.dailyAverageFinalEnergyConsumptionAccumulator_kW, 150);

        SankeyTotals chart = chartOf(yearResults);

        assertEquals(
                List.of("IMPORT_ELECTRICITY > CONSUMPTION", "IMPORT_IRON_POWDER > CONSUMPTION"),
                flowsOf(chart)
        );
        assertFlows(chart, 2.4, 1.2);
        assertEquals(
                List.of(SankeyNodeId.IMPORT_ELECTRICITY, SankeyNodeId.IMPORT_IRON_POWDER, SankeyNodeId.CONSUMPTION),
                barsOf(chart)
        );
        assertNodes(chart, 2.4, 1.2, 3.6);
    }

    private static RapidRunData yearResults(
            EnumSet<OL_EnergyCarriers> carriers,
            EnumSet<OL_EnergyCarriers> usedCarriers,
            EnumSet<OL_EnergyCarriers> producedCarriers
    ) {
        RapidRunData yearResults = new RapidRunData(new TimeParameters(1.0, 2023, 0.0, 168.0, 26, 2), true);
        yearResults.assetsMetaData = new AssetsMetaData();
        yearResults.initializeAccumulators(
                carriers,
                usedCarriers,
                producedCarriers,
                EnumSet.of(OL_AssetFlowCategories.pvProductionElectric_kW)
        );
        return yearResults;
    }

    private static Accumulator balanceOf(RapidRunData yearResults, OL_EnergyCarriers carrier) {
        return yearResults.totalBalanceAccumulators_kW.get(carrier);
    }

    private static void addDay(Accumulator accumulator, double power_kW) {
        for (int hour = 0; hour < 24; hour++) {
            addHour(accumulator, power_kW);
        }
    }

    private static void addHour(Accumulator accumulator, double power_kW) {
        accumulator.setTimeStep_h(1.0);
        accumulator.addStep(power_kW);
    }

    /** The chart as the results carry it: its flows, and the bars and year totals that follow from them. */
    private static SankeyTotals chartOf(RapidRunData yearResults) {
        return new SankeyTotals(SankeyChart.of(yearResults).getFlows().toArray(new SankeyFlow[0]));
    }

    private static List<String> flowsOf(SankeyTotals chart) {
        return Arrays.stream(chart.getFlows()).map(flow -> flow.getSource() + " > " + flow.getTarget()).toList();
    }

    private static double flowValue(SankeyTotals chart, SankeyNodeId source, SankeyNodeId target) {
        return Arrays.stream(chart.getFlows())
                .filter(flow -> flow.getSource() == source && flow.getTarget() == target)
                .findFirst()
                .orElseThrow()
                .getValue_MWh();
    }

    private static List<SankeyNodeId> barsOf(SankeyTotals chart) {
        return Arrays.stream(chart.getNodes()).map(SankeyNode::getNode).toList();
    }

    private static void assertFlows(SankeyTotals chart, double... expected_MWh) {
        SankeyFlow[] flows = chart.getFlows();
        assertEquals(expected_MWh.length, flows.length);
        for (int index = 0; index < expected_MWh.length; index++) {
            SankeyFlow flow = flows[index];
            assertEquals(expected_MWh[index], flow.getValue_MWh(), ROUNDING, flow.getSource() + " > " + flow.getTarget());
        }
    }

    private static void assertNodes(SankeyTotals chart, double... expected_MWh) {
        SankeyNode[] nodes = chart.getNodes();
        assertEquals(expected_MWh.length, nodes.length);
        for (int index = 0; index < expected_MWh.length; index++) {
            assertEquals(expected_MWh[index], nodes[index].getTotal_MWh(), ROUNDING, nodes[index].getNode().name());
        }
    }
}
