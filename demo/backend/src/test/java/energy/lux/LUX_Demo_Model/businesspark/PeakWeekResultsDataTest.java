package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import energy.lux.dto.AssetFlow;
import energy.lux.dto.MemberSlices;
import energy.lux.dto.PeakWindows;
import energy.lux.dto.ResultsData;
import energy.lux.dto.WeekFlow;
import energy.lux.dto.WeekSlice;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.service.ResultsScopeRequest;
import energy.lux.service.SimulationSession;
import energy.lux.uiservices.inputs.InputCatalogFactory;

import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The peak week and the peak day of {@code GET /results-data} (issue #209), on a REAL model.
 *
 * <p>The week the results show has to be the same numbers as that stretch of the year data, for the area,
 * for one connection and for a group. Otherwise the peak week chart and the year chart zoomed in to the same
 * days show two different things.
 */
public class PeakWeekResultsDataTest {

    private static final double WEEK_h = 7 * 24;
    private static final double DAY_h = 24;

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
        energyModel.f_runRapidSimulation();
        session = new SimulationSession(
                energyModel,
                InputCatalogFactory.builder().project(ProjectSettingsBuilder.getProjectSettings()).build().createInputCatalog(energyModel),
                "businesspark", "Bedrijventerrein");
    }

    @Test
    void thePeakWeeksOfTheAreaAreThatStretchOfTheYearData() {
        ResultsData area = session.getResultsData(ResultsScopeRequest.Model.INSTANCE);

        assertTrue(area.getAssetFlows().length > 0, "the area has devices to draw");
        assertWindowsAreAroundThePeaks(area);
        assertWeeksAreCutOutOfTheYear(area);
    }

    @Test
    void thePeakWeeksOfAConnectionAreThatStretchOfItsOwnYearData() {
        List<GridConnection> connections = connectionsWithDevices().stream().limit(10).toList();
        assertEquals(10, connections.size(), "BUSINESSPARK needs ten connections with devices");
        for (GridConnection connection : connections) {
            ResultsData results = session.getResultsData(new ResultsScopeRequest.Connection(connection.p_gridConnectionID));

            assertWindowsAreAroundThePeaks(results);
            assertWeeksAreCutOutOfTheYear(results);
        }
    }

    @Test
    void theConnectionsOfAGroupAddUpToTheGroup() {
        List<String> ids = energyModel.c_gridConnections.stream()
                .filter(connection -> connection.getRapidRunData() != null)
                .filter(connection -> connection.getRapidRunData().assetsMetaData.activeAssetFlows
                        .contains(OL_AssetFlowCategories.fixedConsumptionElectric_kW))
                .limit(4)
                .map(connection -> connection.p_gridConnectionID)
                .toList();
        assertEquals(4, ids.size(), "BUSINESSPARK needs four connections that use electricity");

        ResultsData group = session.getResultsData(new ResultsScopeRequest.Coop("test-group", ids));

        assertWindowsAreAroundThePeaks(group);
        assertWeeksAreCutOutOfTheYear(group);
        assertEquals(ids.size(), group.getMembers().length);
        for (boolean summer : new boolean[] {true, false}) {
            WeekSlice groupWeek = summer ? group.getSummerWeek() : group.getWinterWeek();
            double[] consumption_kW = new double[groupWeek.getConsumption_kW().length];
            double[] production_kW = new double[groupWeek.getProduction_kW().length];
            for (MemberSlices member : group.getMembers()) {
                WeekSlice memberWeek = summer ? member.getSummerWeek() : member.getWinterWeek();
                add(consumption_kW, memberWeek.getConsumption_kW());
                add(production_kW, memberWeek.getProduction_kW());
            }
            assertArrayEquals(unboxed(groupWeek.getConsumption_kW()), consumption_kW, 1e-6);
            assertArrayEquals(unboxed(groupWeek.getProduction_kW()), production_kW, 1e-6);
            assertTrue(sum(consumption_kW) > 0, "the group uses electricity in its peak week");
        }
    }

    @Test
    void aTransformerSaysWhereItsPeakWeekAndPeakDayStart() {
        GridNode node = energyModel.pop_gridNodes.stream()
                .filter(gridNode -> gridNode.p_capacity_kW > 0 && gridNode.p_energyCarrier != null)
                .findFirst()
                .orElseThrow(() -> new AssertionError("BUSINESSPARK needs a grid node with a capacity"));

        ResultsData results = session.getResultsData(new ResultsScopeRequest.Node(node.p_gridNodeID));

        assertWindowsAreAroundThePeaks(results);
    }

    /** The solar farms never take power, so their highest offtake is the first moment of the year. */
    @Test
    void aPeakAtTheStartOfTheYearGivesTheFirstWeekAndTheFirstDay() {
        GridConnection connection = connectionsWithDevices().stream()
                .filter(candidate -> candidate.getRapidRunData().am_totalBalanceAccumulators_kW
                        .get(OL_EnergyCarriers.ELECTRICITY) != null)
                .filter(candidate -> indexOfHighest(candidate.getRapidRunData().am_totalBalanceAccumulators_kW
                        .get(OL_EnergyCarriers.ELECTRICITY).getTimeSeries_kW()) == 0)
                .findFirst()
                .orElse(null);
        assumeTrue(connection != null, "no connection has its highest offtake at the start of the year");

        ResultsData results = session.getResultsData(new ResultsScopeRequest.Connection(connection.p_gridConnectionID));

        assertEquals(0.0, results.getPeakWindows().getDeliveryWeekStart_h());
        assertEquals(0.0, results.getPeakWindows().getDeliveryDayStart_h());
        assertWeeksAreCutOutOfTheYear(results);
    }

    /** Both peaks are inside their week and their day, and no window sticks out of the year. */
    private static void assertWindowsAreAroundThePeaks(ResultsData results) {
        PeakWindows windows = results.getPeakWindows();
        assertNotNull(windows, "the results say where the peak week and the peak day start");
        double step_h = results.getTimeParameters().getTimeStep_h();
        double[] balance_kW = unboxed(results.getYearBalance_kW());
        double year_h = balance_kW.length * step_h;
        double deliveryPeak_h = indexOfHighest(balance_kW) * step_h;
        double feedinPeak_h = indexOfLowest(balance_kW) * step_h;

        assertWindow(windows.getDeliveryWeekStart_h(), WEEK_h, deliveryPeak_h, year_h);
        assertWindow(windows.getDeliveryDayStart_h(), DAY_h, deliveryPeak_h, year_h);
        assertWindow(windows.getFeedinWeekStart_h(), WEEK_h, feedinPeak_h, year_h);
        assertWindow(windows.getFeedinDayStart_h(), DAY_h, feedinPeak_h, year_h);
    }

    private static void assertWindow(Double start_h, double window_h, double peak_h, double year_h) {
        assertNotNull(start_h);
        assertTrue(start_h >= 0 && start_h + window_h <= year_h, "the window is inside the year");
        assertTrue(peak_h >= start_h && peak_h < start_h + window_h, "the peak is inside the window");
        // in the middle, unless that would push the window out of the year
        double centred_h = peak_h - window_h / 2;
        assertEquals(Math.max(0, Math.min(year_h - window_h, centred_h)), start_h);
    }

    /** Every device of both weeks is exactly the year series of that device over the week. */
    private static void assertWeeksAreCutOutOfTheYear(ResultsData results) {
        assertWeekIsCutOutOfTheYear(results, results.getWinterWeek(), results.getPeakWindows().getDeliveryWeekStart_h());
        assertWeekIsCutOutOfTheYear(results, results.getSummerWeek(), results.getPeakWindows().getFeedinWeekStart_h());
    }

    private static void assertWeekIsCutOutOfTheYear(ResultsData results, WeekSlice week, double start_h) {
        double step_h = results.getTimeParameters().getTimeStep_h();
        int from = (int) Math.round(start_h / step_h);
        int weekSize = (int) Math.round(WEEK_h / step_h);
        assertEquals(results.getAssetFlows().length, week.getFlows().length, "the week shows the devices of the year");
        for (int i = 0; i < week.getFlows().length; i++) {
            WeekFlow weekFlow = week.getFlows()[i];
            AssetFlow yearFlow = results.getAssetFlows()[i];
            assertEquals(yearFlow.getCategory(), weekFlow.getCategory());
            assertEquals(weekSize, weekFlow.getSeries_kW().length, "a full week of " + weekFlow.getCategory());
            for (int step = 0; step < weekSize; step++) {
                assertEquals(yearFlow.getSeries_kW()[from + step], weekFlow.getSeries_kW()[step],
                        weekFlow.getCategory() + " at step " + step + " of the week");
            }
        }
    }

    private static List<GridConnection> connectionsWithDevices() {
        return energyModel.c_gridConnections.stream()
                .filter(connection -> connection.getRapidRunData() != null)
                .filter(connection -> !connection.getRapidRunData().assetsMetaData.activeAssetFlows.isEmpty())
                .toList();
    }

    private static int indexOfHighest(double[] values) {
        int highest = 0;
        for (int i = 1; i < values.length; i++) {
            if (values[i] > values[highest]) {
                highest = i;
            }
        }
        return highest;
    }

    private static int indexOfLowest(double[] values) {
        int lowest = 0;
        for (int i = 1; i < values.length; i++) {
            if (values[i] < values[lowest]) {
                lowest = i;
            }
        }
        return lowest;
    }

    private static double[] unboxed(Double[] values) {
        double[] result = new double[values.length];
        for (int i = 0; i < values.length; i++) {
            result[i] = values[i];
        }
        return result;
    }

    private static void add(double[] total, Double[] values) {
        for (int i = 0; i < total.length; i++) {
            total[i] += values[i];
        }
    }

    private static double sum(double[] values) {
        double total = 0;
        for (double value : values) {
            total += value;
        }
        return total;
    }
}
