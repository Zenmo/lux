package energy.lux.uiservices.charts;

import static org.junit.jupiter.api.Assertions.assertEquals;

import energy.lux.dto.SankeyDto;
import energy.lux.dto.SankeyFlowDto;
import energy.lux.dto.SankeyNodeDto;
import energy.lux.dto.SankeyNodeId;
import energy.lux.engine.dataclasses.J_AssetsMetaData;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.datastructures.ZeroAccumulator;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyCarriers;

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
        J_RapidRunData yearResults = yearResults(
                EnumSet.of(OL_EnergyCarriers.ELECTRICITY, OL_EnergyCarriers.METHANE),
                EnumSet.of(OL_EnergyCarriers.ELECTRICITY, OL_EnergyCarriers.METHANE),
                EnumSet.of(OL_EnergyCarriers.ELECTRICITY)
        );
        // Day one takes 2.4 MWh of electricity and 0.24 MWh of gas, day two feeds 1.2 MWh of electricity back.
        ZeroAccumulator electricity = balanceOf(yearResults, OL_EnergyCarriers.ELECTRICITY);
        addDay(electricity, 100);
        addDay(electricity, -50);
        addDay(balanceOf(yearResults, OL_EnergyCarriers.METHANE), 10);
        // The scope uses 4.8 MWh, so 2.16 MWh of it is its own generation.
        addDay(yearResults.acc_dailyAverageFinalEnergyConsumption_kW, 200);

        SankeyDto chart = SankeyChart.of(yearResults);

        assertEquals(
                List.of(
                        "OWN_GENERATION > CONSUMPTION",
                        "IMPORT_ELECTRICITY > CONSUMPTION",
                        "IMPORT_METHANE > CONSUMPTION",
                        "OWN_GENERATION > EXPORT_ELECTRICITY"
                ),
                chart.getFlows().stream().map(flow -> flow.getSource() + " > " + flow.getTarget()).toList()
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
                chart.getNodes().stream().map(SankeyNodeDto::getNode).toList()
        );
        assertNodes(chart, 2.16 + 1.2, 2.4, 0.24, 2.16 + 2.4 + 0.24, 1.2);
    }

    @Test
    void aFlowUnderOneKilowattHourIsLeftOutAndSoIsItsBar() {
        J_RapidRunData yearResults = yearResults(
                EnumSet.of(OL_EnergyCarriers.ELECTRICITY, OL_EnergyCarriers.METHANE),
                EnumSet.of(OL_EnergyCarriers.ELECTRICITY, OL_EnergyCarriers.METHANE),
                EnumSet.of(OL_EnergyCarriers.ELECTRICITY)
        );
        addDay(balanceOf(yearResults, OL_EnergyCarriers.ELECTRICITY), 100);
        // Half a kilowatt hour of gas in the whole run.
        addHour(balanceOf(yearResults, OL_EnergyCarriers.METHANE), 0.5);
        addDay(yearResults.acc_dailyAverageFinalEnergyConsumption_kW, 100);
        addHour(yearResults.acc_dailyAverageFinalEnergyConsumption_kW, 0.5);

        SankeyDto chart = SankeyChart.of(yearResults);

        assertEquals(0.0005, chart.getImportMethane_MWh(), ROUNDING);
        assertEquals(
                List.of("IMPORT_ELECTRICITY > CONSUMPTION"),
                chart.getFlows().stream().map(flow -> flow.getSource() + " > " + flow.getTarget()).toList()
        );
        assertEquals(
                List.of(SankeyNodeId.IMPORT_ELECTRICITY, SankeyNodeId.CONSUMPTION),
                chart.getNodes().stream().map(SankeyNodeDto::getNode).toList()
        );
        assertNodes(chart, 2.4, 2.4);
    }

    /**
     * Hydrogen is produced here and not used. What the balance shows as taken does not count as import, and a
     * carrier the scope does not have at all counts as zero.
     */
    @Test
    void aCarrierTheScopeDoesNotUseIsNotTakenFromTheGrid() {
        J_RapidRunData yearResults = yearResults(
                EnumSet.of(OL_EnergyCarriers.ELECTRICITY, OL_EnergyCarriers.HYDROGEN),
                EnumSet.of(OL_EnergyCarriers.ELECTRICITY),
                EnumSet.of(OL_EnergyCarriers.ELECTRICITY, OL_EnergyCarriers.HYDROGEN)
        );
        addDay(balanceOf(yearResults, OL_EnergyCarriers.ELECTRICITY), 100);
        ZeroAccumulator hydrogen = balanceOf(yearResults, OL_EnergyCarriers.HYDROGEN);
        addDay(hydrogen, 5);
        addDay(hydrogen, -30);
        addDay(yearResults.acc_dailyAverageFinalEnergyConsumption_kW, 100);

        SankeyDto chart = SankeyChart.of(yearResults);

        assertEquals(0.0, chart.getImportHydrogen_MWh());
        assertEquals(0.0, chart.getImportMethane_MWh());
        assertEquals(0.72, chart.getExportHydrogen_MWh(), ROUNDING);
        assertEquals(
                List.of("IMPORT_ELECTRICITY > CONSUMPTION", "OWN_GENERATION > EXPORT_HYDROGEN"),
                chart.getFlows().stream().map(flow -> flow.getSource() + " > " + flow.getTarget()).toList()
        );
        assertFlows(chart, 2.4, 0.72);
        assertEquals(
                List.of(
                        SankeyNodeId.OWN_GENERATION,
                        SankeyNodeId.IMPORT_ELECTRICITY,
                        SankeyNodeId.CONSUMPTION,
                        SankeyNodeId.EXPORT_HYDROGEN
                ),
                chart.getNodes().stream().map(SankeyNodeDto::getNode).toList()
        );
        assertNodes(chart, 0.72, 2.4, 2.4, 0.72);
    }

    private static J_RapidRunData yearResults(
            EnumSet<OL_EnergyCarriers> carriers,
            EnumSet<OL_EnergyCarriers> usedCarriers,
            EnumSet<OL_EnergyCarriers> producedCarriers
    ) {
        J_RapidRunData yearResults = new J_RapidRunData(new J_TimeParameters(1.0, 2023, 0.0, 168.0, 26, 2), true);
        yearResults.assetsMetaData = new J_AssetsMetaData();
        yearResults.initializeAccumulators(
                carriers,
                usedCarriers,
                producedCarriers,
                EnumSet.of(OL_AssetFlowCategories.pvProductionElectric_kW)
        );
        return yearResults;
    }

    private static ZeroAccumulator balanceOf(J_RapidRunData yearResults, OL_EnergyCarriers carrier) {
        return yearResults.am_totalBalanceAccumulators_kW.get(carrier);
    }

    private static void addDay(ZeroAccumulator accumulator, double power_kW) {
        for (int hour = 0; hour < 24; hour++) {
            addHour(accumulator, power_kW);
        }
    }

    private static void addHour(ZeroAccumulator accumulator, double power_kW) {
        accumulator.setTimeStep_h(1.0);
        accumulator.addStep(power_kW);
    }

    private static void assertFlows(SankeyDto chart, double... expected_MWh) {
        List<SankeyFlowDto> flows = chart.getFlows();
        assertEquals(expected_MWh.length, flows.size());
        for (int index = 0; index < expected_MWh.length; index++) {
            SankeyFlowDto flow = flows.get(index);
            assertEquals(expected_MWh[index], flow.getValue_MWh(), ROUNDING, flow.getSource() + " > " + flow.getTarget());
        }
    }

    private static void assertNodes(SankeyDto chart, double... expected_MWh) {
        List<SankeyNodeDto> nodes = chart.getNodes();
        assertEquals(expected_MWh.length, nodes.size());
        for (int index = 0; index < expected_MWh.length; index++) {
            assertEquals(expected_MWh[index], nodes.get(index).getTotal_MWh(), ROUNDING, nodes.get(index).getNode().name());
        }
    }
}
