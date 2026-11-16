package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.dto.ResultsData;
import energy.lux.dto.SankeyFlow;
import energy.lux.dto.SankeyNode;
import energy.lux.dto.SankeyNodeId;
import energy.lux.dto.SankeyTotals;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.actors.EnergyCoop;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.service.ResultsScopeRequest;
import energy.lux.service.SimulationSession;
import energy.lux.uiservices.charts.SankeyChart;
import energy.lux.uiservices.inputs.InputCatalog;
import energy.lux.uiservices.inputs.InputCatalogFactory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The numbers of the Sankey chart, on the real business park after a year run.
 *
 * <p>One model load and one run for the class; nothing here changes the model.
 */
public class SankeyChartTest {

    private static final double ROUNDING = 1e-9;
    private static final double ONE_KILOWATT_HOUR_MWH = 0.001;

    private static EnergyModel energyModel;
    private static SimulationSession session;

    @BeforeAll
    static void loadAndRunBusinesspark() {
        SurveyProvider.assertFixture();
        energyModel = Loader.builder()
                .project(ProjectSettingsBuilder.getProjectSettings())
                .user(User.builder().build())
                .db(new DataReaderBusinesspark())
                .zormCompanyBuilder(new ZormCompanyBuilderBusinesspark())
                .build()
                .loadAndBuild();
        InputCatalog catalog = InputCatalogFactory.builder()
                .project(ProjectSettingsBuilder.getProjectSettings()).build().createInputCatalog(energyModel);
        energyModel.f_runRapidSimulation();
        session = new SimulationSession(energyModel, catalog, "businesspark", "Bedrijventerrein");
    }

    @Test
    void theAreaGetsItsOwnGenerationWhatItTakesFromTheGridAndWhatItFeedsBackIn() {
        SankeyTotals chart = chartOf(energyModel.getRapidRunData());

        assertEquals(
                List.of(
                        "OWN_GENERATION > CONSUMPTION",
                        "IMPORT_ELECTRICITY > CONSUMPTION",
                        "IMPORT_METHANE > CONSUMPTION",
                        "IMPORT_PETROLEUM_FUEL > CONSUMPTION",
                        "OWN_GENERATION > EXPORT_ELECTRICITY"
                ),
                Arrays.stream(chart.getFlows()).map(SankeyChartTest::nameOf).toList()
        );
        assertEquals(
                List.of(
                        SankeyNodeId.OWN_GENERATION,
                        SankeyNodeId.IMPORT_ELECTRICITY,
                        SankeyNodeId.IMPORT_METHANE,
                        SankeyNodeId.IMPORT_PETROLEUM_FUEL,
                        SankeyNodeId.CONSUMPTION,
                        SankeyNodeId.EXPORT_ELECTRICITY
                ),
                barsOf(chart)
        );
    }

    @Test
    void everyFlowIsTheYearTotalTheModelKeeps() {
        assertFlowsAreYearTotals("area", energyModel.getRapidRunData());
        for (GridConnection gridConnection : energyModel.c_gridConnections) {
            if (gridConnection.getRapidRunData() == null) continue;
            assertFlowsAreYearTotals(gridConnection.p_gridConnectionID, gridConnection.getRapidRunData());
        }
    }

    @Test
    void everyBarIsTheSumOfItsFlows() {
        assertBarsAddUp("area", chartOf(energyModel.getRapidRunData()));
        for (GridConnection gridConnection : energyModel.c_gridConnections) {
            if (gridConnection.getRapidRunData() == null) continue;
            assertBarsAddUp(gridConnection.p_gridConnectionID, chartOf(gridConnection.getRapidRunData()));
        }
    }

    @Test
    void aConnectionThatOnlyTakesFromTheGridHasNoOwnGenerationBar() {
        GridConnection onlyTakes = null;
        for (GridConnection gridConnection : energyModel.c_gridConnections) {
            J_RapidRunData yearResults = gridConnection.getRapidRunData();
            if (yearResults != null
                    && yearResults.getTotalEnergyProduced_MWh() == 0
                    && yearResults.getTotalEnergyImport_MWh() > ONE_KILOWATT_HOUR_MWH) {
                onlyTakes = gridConnection;
                break;
            }
        }
        assertNotNull(onlyTakes, "the demo needs a connection that generates nothing itself");

        List<SankeyNodeId> bars = barsOf(chartOf(onlyTakes.getRapidRunData()));
        assertFalse(bars.contains(SankeyNodeId.OWN_GENERATION), onlyTakes.p_gridConnectionID + " has the bars " + bars);
        assertTrue(bars.contains(SankeyNodeId.CONSUMPTION), onlyTakes.p_gridConnectionID + " has the bars " + bars);
    }

    @Test
    void theResultsOfTheAreaOfAConnectionAndOfAGroupCarryTheChart() {
        List<GridConnection> companies = new ArrayList<>();
        for (GCUtility company : energyModel.UtilityConnections) {
            if (company.v_isActive && companies.size() < 3) {
                companies.add(company);
            }
        }
        assertEquals(3, companies.size(), "the demo needs three active companies");

        assertCarries(
                chartOf(energyModel.getRapidRunData()),
                session.getResultsData(ResultsScopeRequest.Model.INSTANCE)
        );
        assertCarries(
                chartOf(companies.get(0).getRapidRunData()),
                session.getResultsData(new ResultsScopeRequest.Connection(companies.get(0).p_gridConnectionID))
        );
        String coopId = session.configureCustomCoop(companies.stream().map(company -> company.p_gridConnectionID).toList());
        ResultsData ofGroup;
        try {
            ofGroup = session.getResultsData(new ResultsScopeRequest.Coop(coopId));
        } finally {
            session.removeCustomCoop();
        }
        EnergyCoop group = energyModel.f_addEnergyCoop(new ArrayList<>(companies), energyModel.p_timeParameters, "test group");
        try {
            assertCarries(chartOf(group.v_rapidRunData), ofGroup);
        } finally {
            energyModel.f_removeEnergyCoop(group, energyModel.p_timeParameters, energyModel.p_timeVariables);
            energyModel.c_actors.remove(group);
        }
    }

    // ------------------------------------------------------------------ helpers

    /** The chart as the results carry it: its flows, and the bars that follow from them. */
    private static SankeyTotals chartOf(J_RapidRunData yearResults) {
        return new SankeyTotals(SankeyChart.of(yearResults).getFlows().toArray(new SankeyFlow[0]));
    }

    private static List<SankeyNodeId> barsOf(SankeyTotals chart) {
        return Arrays.stream(chart.getNodes()).map(SankeyNode::getNode).toList();
    }

    private static void assertFlowsAreYearTotals(String scope, J_RapidRunData yearResults) {
        for (SankeyFlow flow : SankeyChart.of(yearResults).getFlows()) {
            assertEquals(yearTotalOf(yearResults, flow), flow.getValue_MWh(), 0.0, scope + ": " + nameOf(flow));
            assertTrue(flow.getValue_MWh() > ONE_KILOWATT_HOUR_MWH, scope + ": " + nameOf(flow) + " is drawn");
        }
    }

    /** The model's own year total behind a flow, found from the names of the two bars it runs between. */
    private static double yearTotalOf(J_RapidRunData yearResults, SankeyFlow flow) {
        String source = flow.getSource().name();
        String target = flow.getTarget().name();
        if (source.startsWith("IMPORT_")) {
            return yearResults.getTotalImport_MWh(OL_EnergyCarriers.valueOf(source.substring("IMPORT_".length())));
        }
        if (target.startsWith("EXPORT_")) {
            return yearResults.getTotalExport_MWh(OL_EnergyCarriers.valueOf(target.substring("EXPORT_".length())));
        }
        assertEquals("OWN_GENERATION > CONSUMPTION", nameOf(flow));
        return yearResults.getTotalEnergySelfConsumed_MWh();
    }

    private static void assertBarsAddUp(String scope, SankeyTotals chart) {
        for (SankeyNode node : chart.getNodes()) {
            double sumOfFlows_MWh = 0;
            int flows = 0;
            for (SankeyFlow flow : chart.getFlows()) {
                if (node.getNode() == flow.getSource() || node.getNode() == flow.getTarget()) {
                    sumOfFlows_MWh += flow.getValue_MWh();
                    flows++;
                }
            }
            assertTrue(flows > 0, scope + ": " + node.getNode() + " has a flow");
            assertEquals(sumOfFlows_MWh, node.getTotal_MWh(), sumOfFlows_MWh * ROUNDING, scope + ": " + node.getNode());
        }
        List<SankeyNodeId> bars = barsOf(chart);
        for (SankeyFlow flow : chart.getFlows()) {
            assertTrue(bars.contains(flow.getSource()) && bars.contains(flow.getTarget()), scope + ": " + nameOf(flow));
        }
    }

    /** The results answer holds the same flows, in the same order, as the chart worked out here. */
    private static void assertCarries(SankeyTotals chart, ResultsData results) {
        assertTrue(chart.getFlows().length > 0, "the chart has flows");
        assertEquals(Arrays.asList(chart.getFlows()), Arrays.asList(results.getSankey().getFlows()));
    }

    private static String nameOf(SankeyFlow flow) {
        return flow.getSource() + " > " + flow.getTarget();
    }
}
