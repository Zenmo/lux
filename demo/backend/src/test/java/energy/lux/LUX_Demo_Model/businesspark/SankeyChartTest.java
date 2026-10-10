package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.dto.ResultsData;
import energy.lux.dto.SankeyDto;
import energy.lux.dto.SankeyFlow;
import energy.lux.dto.SankeyFlowDto;
import energy.lux.dto.SankeyNode;
import energy.lux.dto.SankeyNodeDto;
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
        SankeyDto chart = SankeyChart.of(energyModel.getRapidRunData());

        assertEquals(
                List.of(
                        "OWN_GENERATION > CONSUMPTION",
                        "IMPORT_ELECTRICITY > CONSUMPTION",
                        "IMPORT_METHANE > CONSUMPTION",
                        "IMPORT_PETROLEUM_FUEL > CONSUMPTION",
                        "OWN_GENERATION > EXPORT_ELECTRICITY"
                ),
                chart.getFlows().stream().map(SankeyChartTest::nameOf).toList()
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
                chart.getNodes().stream().map(SankeyNodeDto::getNode).toList()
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
        assertBarsAddUp("area", SankeyChart.of(energyModel.getRapidRunData()));
        for (GridConnection gridConnection : energyModel.c_gridConnections) {
            if (gridConnection.getRapidRunData() == null) continue;
            assertBarsAddUp(gridConnection.p_gridConnectionID, SankeyChart.of(gridConnection.getRapidRunData()));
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

        SankeyDto chart = SankeyChart.of(onlyTakes.getRapidRunData());

        List<SankeyNodeId> bars = chart.getNodes().stream().map(SankeyNodeDto::getNode).toList();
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
                SankeyChart.of(energyModel.getRapidRunData()),
                session.getResultsData(ResultsScopeRequest.Model.INSTANCE)
        );
        assertCarries(
                SankeyChart.of(companies.get(0).getRapidRunData()),
                session.getResultsData(new ResultsScopeRequest.Connection(companies.get(0).p_gridConnectionID))
        );
        ResultsData ofGroup = session.getResultsData(new ResultsScopeRequest.Coop(
                null,
                companies.stream().map(company -> company.p_gridConnectionID).toList()
        ));
        EnergyCoop group = energyModel.f_addEnergyCoop(new ArrayList<>(companies), energyModel.p_timeParameters, "test group");
        try {
            assertCarries(SankeyChart.of(group.v_rapidRunData), ofGroup);
        } finally {
            energyModel.f_removeEnergyCoop(group, energyModel.p_timeParameters, energyModel.p_timeVariables);
            energyModel.c_actors.remove(group);
        }
    }

    // ------------------------------------------------------------------ helpers

    private static void assertFlowsAreYearTotals(String scope, J_RapidRunData yearResults) {
        for (SankeyFlowDto flow : SankeyChart.of(yearResults).getFlows()) {
            assertEquals(yearTotalOf(yearResults, flow), flow.getValue_MWh(), 0.0, scope + ": " + nameOf(flow));
            assertTrue(flow.getValue_MWh() > ONE_KILOWATT_HOUR_MWH, scope + ": " + nameOf(flow) + " is drawn");
        }
    }

    /** The model's own year total behind a flow, found from the names of the two bars it runs between. */
    private static double yearTotalOf(J_RapidRunData yearResults, SankeyFlowDto flow) {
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

    private static void assertBarsAddUp(String scope, SankeyDto chart) {
        for (SankeyNodeDto node : chart.getNodes()) {
            double sumOfFlows_MWh = 0;
            int flows = 0;
            for (SankeyFlowDto flow : chart.getFlows()) {
                if (node.getNode() == flow.getSource() || node.getNode() == flow.getTarget()) {
                    sumOfFlows_MWh += flow.getValue_MWh();
                    flows++;
                }
            }
            assertTrue(flows > 0, scope + ": " + node.getNode() + " has a flow");
            assertEquals(sumOfFlows_MWh, node.getTotal_MWh(), sumOfFlows_MWh * ROUNDING, scope + ": " + node.getNode());
        }
        List<SankeyNodeId> bars = chart.getNodes().stream().map(SankeyNodeDto::getNode).toList();
        for (SankeyFlowDto flow : chart.getFlows()) {
            assertTrue(bars.contains(flow.getSource()) && bars.contains(flow.getTarget()), scope + ": " + nameOf(flow));
        }
    }

    /** The results answer holds the same flows and bars, in the same order, as the chart worked out here. */
    private static void assertCarries(SankeyDto chart, ResultsData results) {
        SankeyTotals served = results.getSankey();
        assertFalse(chart.getFlows().isEmpty(), "the chart has flows");
        assertEquals(
                chart.getFlows().stream()
                        .map(flow -> new SankeyFlow(flow.getSource(), flow.getTarget(), flow.getValue_MWh()))
                        .toList(),
                Arrays.asList(served.getFlows())
        );
        assertEquals(
                chart.getNodes().stream().map(node -> new SankeyNode(node.getNode(), node.getTotal_MWh())).toList(),
                Arrays.asList(served.getNodes())
        );
        assertEquals(chart.getSelfConsumed_MWh(), served.getSelfConsumed_MWh());
        assertEquals(chart.getImportElectricity_MWh(), served.getImportElectricity_MWh());
        assertEquals(chart.getExportElectricity_MWh(), served.getExportElectricity_MWh());
    }

    private static String nameOf(SankeyFlowDto flow) {
        return flow.getSource() + " > " + flow.getTarget();
    }
}
