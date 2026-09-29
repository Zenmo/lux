package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.dto.Co2Carrier;
import energy.lux.dto.ResultsData;
import energy.lux.dto.ResultsScope;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.datastructures.ZeroAccumulator;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.service.ResultsScopeRequest;
import energy.lux.service.SimulationSession;
import energy.lux.uiservices.inputs.InputCatalog;
import energy.lux.uiservices.results.RapidRunSerializer;

import java.util.Arrays;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The GridNode scope of {@code GET /results-data} (issue #149), on a REAL model.
 *
 * <p>The fixture test in {@code UIService} proves the route, the parsing and the round trip. It cannot prove
 * the thing this scope actually rests on: that a GridNode's own balance accumulator holds a full-year
 * chronological series after a rapid run. A transformer has no {@code J_RapidRunData}, so that accumulator
 * is the only chronological thing it has, and the results column's profile chart is drawn from it. If it
 * were empty, or a different length than the run, the column would open on a blank picture and nothing in
 * the type system would have said so.
 */
public class GridNodeResultsDataTest {

    private static EnergyModel energyModel;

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
        energyModel.f_runRapidSimulation();
    }

    @Test
    void aTransformerAnswersWithItsOwnYearBalanceAndItsPhysicalCapacity() {
        GridNode node = aNodeWithCapacity();

        ResultsData results = session().getResultsData(new ResultsScopeRequest.Node(node.p_gridNodeID));

        ResultsScope.NodeScope scope = assertInstanceOf(ResultsScope.NodeScope.class, results.getScope());
        assertEquals(node.p_gridNodeID, scope.getId());
        assertEquals(node.p_nodeType.toString(), scope.getNodeType());
        assertEquals(node.p_energyCarrier.toString(), scope.getCarrier(),
                "the column locks its carrier cell to this");

        // THE PROFILE CHART'S ONLY SOURCE at this scope: one sample per time step of the run, the same
        // length as every other scope's yearBalance_kW, so the column's window arithmetic (peak week, peak
        // day) lands on real indices.
        assertTrue(results.getTimeParameters().getSteps() > 0, "the run produced time steps");
        assertEquals(results.getTimeParameters().getSteps(), results.getYearBalance_kW().length,
                "one balance sample per time step");

        // The envelope is the transformer's PHYSICAL capacity, and known: grid data, not the contract
        // estimate a connection's envelope can be. The column draws a known limit solid.
        assertEquals(node.p_capacity_kW, results.getNetLoad().getContractedDeliveryCapacity_kW(), 0.0);
        assertEquals(node.p_capacity_kW, results.getNetLoad().getContractedFeedinCapacity_kW(), 0.0);
        assertTrue(results.getNetLoad().getDeliveryCapacityKnown(), "a transformer's capacity is measured");
        assertTrue(results.getNetLoad().getFeedinCapacityKnown(), "a transformer's capacity is measured");
        // Magnitudes, the convention netLoadDto uses for a connection - never a signed minimum.
        assertTrue(results.getNetLoad().getPeakDelivery_kW() >= 0.0);
        assertTrue(results.getNetLoad().getPeakFeedin_kW() >= 0.0);
        assertNotNull(results.getNetLoad().getTotal().getKW(), "the duration curve is drawn");
        assertTrue(results.getNetLoad().getTotal().getKW().length > 0, "the duration curve is drawn");
    }

    /**
     * The blocks a node cannot produce are NAMED, not emitted as zeros: that list is what makes the column
     * strike those charts through instead of drawing a picture of nothing. Three of them are named for a
     * second reason too. Without {@code summerWeek}, {@code winterWeek} and {@code assetFlows} there is no
     * production/consumption split behind this metering point, which is what reduces the profile chart to
     * its net import/export reading.
     */
    @Test
    void aTransformerNamesEveryBlockItCannotProduce() {
        ResultsData results = session().getResultsData(new ResultsScopeRequest.Node(aNodeWithCapacity().p_gridNodeID));

        for (String field : new String[] {
            "summerWeek", "winterWeek", "sankey", "assetFlows", "batteries", "costs",
            "gto", "gelijktijdigheid", "gridConnections", "connectionCosts", "totalCosts",
        }) {
            assertTrue(Arrays.asList(results.getScope().getNotApplicable()).contains(field),
                    field + " is not answerable at node scope and has to say so");
        }
    }

    @Test
    void aTransformerCountsTheCo2OfItsOwnOfftakeInItsOwnCarrier() {
        GridNode node = aNodeWithCapacity();
        OL_EnergyCarriers expectedCarrier = node.p_energyCarrier == OL_EnergyCarriers.HEAT
                ? OL_EnergyCarriers.HEAT : OL_EnergyCarriers.ELECTRICITY;
        ZeroAccumulator balance = node.f_getBalanceAccumulator_kW();
        double[] expectedMonthly_kg = RapidRunSerializer.monthlyCo2Of(
                energyModel, balance.getTimeSeries_kW(), balance.getSignalResolution_h(), expectedCarrier);

        ResultsData results = session().getResultsData(new ResultsScopeRequest.Node(node.p_gridNodeID));

        assertFalse(Arrays.asList(results.getScope().getNotApplicable()).contains("co2"));
        assertNotNull(results.getCo2());
        assertEquals(1, results.getCo2().getCarriers().length);
        Co2Carrier carrier = results.getCo2().getCarriers()[0];
        assertEquals(expectedCarrier.toString(), carrier.getCarrier());
        Double[] monthly_kg = carrier.getMonthly_kg();
        assertEquals(12, monthly_kg.length);
        double sumOfMonths_kg = 0.0;
        for (int month = 0; month < 12; month++) {
            assertEquals(expectedMonthly_kg[month], monthly_kg[month], 0.0);
            sumOfMonths_kg += monthly_kg[month];
        }
        assertEquals(sumOfMonths_kg, carrier.getTotal_kg(), 0.0);
        assertTrue(sumOfMonths_kg >= 0.0);
    }

    /** The node itself knows which balance is its own and what its peaks were; the column shows exactly that. */
    @Test
    void aTransformerAnswersForItsOwnBalanceAndPeaks() {
        GridNode node = aNodeWithCapacity();
        OL_EnergyCarriers expectedCarrier = node.p_energyCarrier == OL_EnergyCarriers.HEAT
                ? OL_EnergyCarriers.HEAT : OL_EnergyCarriers.ELECTRICITY;
        ZeroAccumulator ownBalance = node.p_energyCarrier == OL_EnergyCarriers.HEAT
                ? node.acc_annualHeatBalance_kW : node.acc_annualElectricityBalance_kW;

        assertEquals(expectedCarrier, node.f_getBalanceCarrier());
        assertTrue(node.f_getBalanceAccumulator_kW() == ownBalance, "the balance of its own carrier");
        assertEquals(Math.max(0.0, ownBalance.getMaxPower_kW()), node.f_getPeakDelivery_kW(), 0.0);
        assertEquals(Math.max(0.0, -ownBalance.getMinPower_kW()), node.f_getPeakFeedin_kW(), 0.0);

        ResultsData results = session().getResultsData(new ResultsScopeRequest.Node(node.p_gridNodeID));
        assertEquals(node.f_getPeakDelivery_kW(), results.getNetLoad().getPeakDelivery_kW(), 0.0);
        assertEquals(node.f_getPeakFeedin_kW(), results.getNetLoad().getPeakFeedin_kW(), 0.0);
    }

    @Test
    void anUnknownNodeIdIsRefused() {
        SimulationSession session = session();

        assertThrows(IllegalArgumentException.class,
                () -> session.getResultsData(new ResultsScopeRequest.Node("no-such-node")));
    }

    /** Reading a node scope leaves the model as it was: unlike a coop scope, nothing is added or removed. */
    @Test
    void readingANodeScopeMovesNothingInTheModel() {
        int nodesBefore = energyModel.pop_gridNodes.size();
        int actorsBefore = energyModel.c_actors.size();

        session().getResultsData(new ResultsScopeRequest.Node(aNodeWithCapacity().p_gridNodeID));

        assertEquals(nodesBefore, energyModel.pop_gridNodes.size());
        assertEquals(actorsBefore, energyModel.c_actors.size());
    }

    private static GridNode aNodeWithCapacity() {
        return energyModel.pop_gridNodes.stream()
                .filter(gn -> gn.p_capacity_kW > 0 && gn.p_nodeType != null && gn.p_energyCarrier != null)
                .findFirst()
                .orElseThrow(() -> new AssertionError("BUSINESSPARK needs a typed grid node with a capacity"));
    }

    private static SimulationSession session() {
        return new SimulationSession(
                energyModel,
                InputCatalog.forProject(energyModel, ProjectSettingsBuilder.getProjectSettings(), null),
                "businesspark", "Bedrijventerrein");
    }
}
