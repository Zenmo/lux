package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.dto.DurationCurveKind;
import energy.lux.dto.LoadCurveDto;
import energy.lux.dto.LoadDurationPeriod;
import energy.lux.dto.LoadPeriodDto;
import energy.lux.dto.NetLoadDto;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.uiservices.charts.LoadDurationChart;

import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The numbers of the load duration chart, on the real business park after a year run.
 *
 * <p>One model load and one run for the class; nothing here changes the model.
 */
public class LoadDurationChartTest {

    private static final double ROUNDING = 1e-9;
    private static final int MAX_POINTS_PER_CURVE = 2000;

    private static EnergyModel energyModel;
    private static double timeStep_h;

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
        timeStep_h = energyModel.p_timeParameters.getTimeStep_h();
    }

    /** The year is one curve. Every other period sets two curves side by side, the first one drawn first. */
    @Test
    void everyPeriodShowsItsOwnCurvesInTheOrderTheyAreDrawn() {
        NetLoadDto chart = LoadDurationChart.of(energyModel.getRapidRunData(), timeStep_h);

        assertEquals(
                List.of(
                        LoadDurationPeriod.YEAR,
                        LoadDurationPeriod.SEASON,
                        LoadDurationPeriod.DAY_NIGHT,
                        LoadDurationPeriod.WEEK_WEEKEND
                ),
                chart.getPeriods().stream().map(LoadPeriodDto::getPeriod).toList()
        );
        assertEquals(List.of(DurationCurveKind.TOTAL), curveKindsOf(chart, LoadDurationPeriod.YEAR));
        assertEquals(
                List.of(DurationCurveKind.SUMMER, DurationCurveKind.WINTER),
                curveKindsOf(chart, LoadDurationPeriod.SEASON)
        );
        assertEquals(
                List.of(DurationCurveKind.DAYTIME, DurationCurveKind.NIGHTTIME),
                curveKindsOf(chart, LoadDurationPeriod.DAY_NIGHT)
        );
        assertEquals(
                List.of(DurationCurveKind.WEEKDAY, DurationCurveKind.WEEKEND),
                curveKindsOf(chart, LoadDurationPeriod.WEEK_WEEKEND)
        );
    }

    @Test
    void everyCurveRunsFromItsHighestOfftakeToItsHighestFeedinWithAnHourForEachPoint() {
        NetLoadDto chart = LoadDurationChart.of(energyModel.getRapidRunData(), timeStep_h);

        for (LoadPeriodDto period : chart.getPeriods()) {
            for (LoadCurveDto curve : period.getCurves()) {
                List<Double> load_kW = curve.getKW();
                List<Double> time_h = curve.getTime_h();
                assertTrue(load_kW.size() > 1 && load_kW.size() <= MAX_POINTS_PER_CURVE);
                assertEquals(load_kW.size(), time_h.size(), "one hour for each point");
                for (int point = 1; point < load_kW.size(); point++) {
                    assertTrue(load_kW.get(point) <= load_kW.get(point - 1), "the load only goes down");
                    assertTrue(time_h.get(point) > time_h.get(point - 1), "the hours only go up");
                }
                assertEquals(0.0, time_h.get(0));
                assertEquals(curve.getHours(), time_h.get(time_h.size() - 1), "the last point is the end of the curve");
                assertEquals(Math.max(0, load_kW.get(0)), curve.getPeakDelivery_kW());
                assertEquals(Math.max(0, -load_kW.get(load_kW.size() - 1)), curve.getPeakFeedin_kW());
            }
        }
    }

    @Test
    void theYearCurveCoversTheWholeYearAndHasThePeaksOfTheYear() {
        J_RapidRunData rapidRunData = energyModel.getRapidRunData();

        NetLoadDto chart = LoadDurationChart.of(rapidRunData, timeStep_h);

        LoadPeriodDto year = periodOf(chart, LoadDurationPeriod.YEAR);
        LoadCurveDto yearCurve = year.getCurves().get(0);
        assertEquals(8760.0, year.getAxisEnd_h());
        assertEquals(rapidRunData.getPeakDelivery_kW(), yearCurve.getPeakDelivery_kW());
        assertEquals(rapidRunData.getPeakFeedin_kW(), yearCurve.getPeakFeedin_kW());
        assertEquals(rapidRunData.getPeakDelivery_kW(), year.getPeakDelivery_kW());
        assertEquals(rapidRunData.getPeakFeedin_kW(), year.getPeakFeedin_kW());
    }

    /** Counted here from the balance in the order of the year, where the chart counts from its sorted curve. */
    @Test
    void theHoursOverTheLimitsAreTheStepsOfTheYearAboveThem() {
        int connectionsOverALimit = 0;
        for (GridConnection gridConnection : energyModel.c_gridConnections) {
            J_RapidRunData rapidRunData = gridConnection.getRapidRunData();
            if (rapidRunData == null) continue;
            if (rapidRunData.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY) == null) continue;
            NetLoadDto chart = LoadDurationChart.of(rapidRunData, timeStep_h);
            Double deliveryLimit_kW = chart.getContractedDeliveryCapacity_kW();
            Double feedinLimit_kW = chart.getContractedFeedinCapacity_kW();
            LoadPeriodDto year = periodOf(chart, LoadDurationPeriod.YEAR);
            if (deliveryLimit_kW == null || deliveryLimit_kW <= 0) {
                assertNull(year.getOverDeliveryLimit_h(), "no limit, no figures about it");
                assertNull(year.getDeliveryLimitUsed_pct(), "no limit, no figures about it");
                continue;
            }

            int stepsOverDelivery = 0;
            int stepsOverFeedin = 0;
            double[] balance_kW =
                    rapidRunData.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY).getTimeSeries_kW();
            for (double load_kW : balance_kW) {
                if (load_kW > deliveryLimit_kW) stepsOverDelivery++;
                if (feedinLimit_kW != null && feedinLimit_kW > 0 && -load_kW > feedinLimit_kW) stepsOverFeedin++;
            }
            String id = gridConnection.p_gridConnectionID;
            assertEquals(stepsOverDelivery * timeStep_h, year.getOverDeliveryLimit_h(), ROUNDING, id);
            if (feedinLimit_kW != null && feedinLimit_kW > 0) {
                assertEquals(stepsOverFeedin * timeStep_h, year.getOverFeedinLimit_h(), ROUNDING, id);
            }
            assertEquals(year.getPeakDelivery_kW() / deliveryLimit_kW * 100, year.getDeliveryLimitUsed_pct(), ROUNDING, id);

            // Every step of the year is in the day or in the night, and on a weekday or in the weekend.
            LoadPeriodDto dayNight = periodOf(chart, LoadDurationPeriod.DAY_NIGHT);
            LoadPeriodDto weekWeekend = periodOf(chart, LoadDurationPeriod.WEEK_WEEKEND);
            assertEquals(year.getOverDeliveryLimit_h(), dayNight.getOverDeliveryLimit_h(), ROUNDING, id);
            assertEquals(year.getOverDeliveryLimit_h(), weekWeekend.getOverDeliveryLimit_h(), ROUNDING, id);
            assertEquals(year.getPeakDelivery_kW(), dayNight.getPeakDelivery_kW(), id);
            assertEquals(year.getPeakDelivery_kW(), weekWeekend.getPeakDelivery_kW(), id);
            // The season curves are the week around each peak of the year.
            LoadPeriodDto season = periodOf(chart, LoadDurationPeriod.SEASON);
            assertEquals(year.getPeakDelivery_kW(), season.getPeakDelivery_kW(), id);
            assertEquals(year.getPeakFeedin_kW(), season.getPeakFeedin_kW(), id);
            if (stepsOverDelivery > 0 || stepsOverFeedin > 0) connectionsOverALimit++;
        }
        assertTrue(connectionsOverALimit > 0, "this area has connections that go over a limit");
    }

    @Test
    void aGridNodeIsMeasuredAgainstItsOwnCapacity() {
        GridNode node = aNodeWithCapacity();

        NetLoadDto chart = LoadDurationChart.ofGridNode(node, energyModel.p_timeParameters);

        assertNotNull(chart);
        assertEquals(node.p_capacity_kW, chart.getContractedDeliveryCapacity_kW());
        assertEquals(node.p_capacity_kW, chart.getContractedFeedinCapacity_kW());
        assertTrue(chart.getDeliveryCapacityKnown());
        assertTrue(chart.getFeedinCapacityKnown());
        LoadPeriodDto year = periodOf(chart, LoadDurationPeriod.YEAR);
        assertEquals(chart.getPeakDelivery_kW(), year.getPeakDelivery_kW());
        assertEquals(chart.getPeakFeedin_kW(), year.getPeakFeedin_kW());
        assertEquals(year.getPeakDelivery_kW() / node.p_capacity_kW * 100, year.getDeliveryLimitUsed_pct(), ROUNDING);
        assertEquals(year.getPeakFeedin_kW() / node.p_capacity_kW * 100, year.getFeedinLimitUsed_pct(), ROUNDING);
        assertNotNull(year.getOverDeliveryLimit_h());
        assertNotNull(year.getOverFeedinLimit_h());
    }

    @Test
    void theCurvesOfAGridNodeWithoutLimitsCarryNoFiguresAboutLimits() {
        GridNode node = aNodeWithCapacity();

        NetLoadDto chart = LoadDurationChart.ofGridNodeWithoutLimits(node, energyModel.p_timeParameters);
        NetLoadDto withLimits = LoadDurationChart.ofGridNode(node, energyModel.p_timeParameters);

        LoadPeriodDto year = periodOf(chart, LoadDurationPeriod.YEAR);
        LoadPeriodDto yearWithLimits = periodOf(withLimits, LoadDurationPeriod.YEAR);
        assertEquals(yearWithLimits.getCurves(), year.getCurves(), "the same curve either way");
        assertEquals(node.p_capacity_kW, chart.getCapacity_kW());
        assertNull(chart.getContractedDeliveryCapacity_kW());
        assertNull(year.getDeliveryLimitUsed_pct());
        assertNull(year.getOverDeliveryLimit_h());
        assertEquals(yearWithLimits.getPeakDelivery_kW(), year.getPeakDelivery_kW());
    }

    /** A grid node is for electricity or for heat. One with another carrier gets no chart, not a guessed one. */
    @Test
    void aGridNodeForAnotherCarrierThanElectricityOrHeatIsRefused() {
        GridNode gasNode = new GridNode();
        gasNode.p_gridNodeID = "gas node";
        gasNode.p_energyCarrier = OL_EnergyCarriers.METHANE;

        assertThrows(
                IllegalStateException.class,
                () -> LoadDurationChart.ofGridNode(gasNode, energyModel.p_timeParameters)
        );
        assertThrows(
                IllegalStateException.class,
                () -> LoadDurationChart.ofGridNodeWithoutLimits(gasNode, energyModel.p_timeParameters)
        );
    }

    private static LoadPeriodDto periodOf(NetLoadDto chart, LoadDurationPeriod period) {
        return chart.getPeriods().stream()
                .filter(candidate -> candidate.getPeriod() == period)
                .findFirst()
                .orElseThrow(() -> new AssertionError("the chart has no " + period));
    }

    private static List<DurationCurveKind> curveKindsOf(NetLoadDto chart, LoadDurationPeriod period) {
        return periodOf(chart, period).getCurves().stream().map(LoadCurveDto::getKind).toList();
    }

    private static GridNode aNodeWithCapacity() {
        for (GridNode node : energyModel.pop_gridNodes) {
            if (node.p_energyCarrier == OL_EnergyCarriers.ELECTRICITY
                    && node.p_capacity_kW > 0
                    && node.acc_annualElectricityBalance_kW != null) {
                return node;
            }
        }
        throw new IllegalStateException("the business park has no electricity node with a capacity");
    }
}
