package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.dto.LoadDurationCurveChartDto;
import energy.lux.dto.LoadDurationCurveDto;
import energy.lux.dto.LoadDurationCurvePeriod;
import energy.lux.dto.LoadDurationCurvePeriodGrouped;
import energy.lux.dto.NetLoadGrowthPotentialDto;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.uiservices.charts.LoadDurationCurveChart;

import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The numbers of the load duration curve charts, on the real business park after a year run.
 *
 * <p>One model load and one run for the class; nothing here changes the model.
 */
public class LoadDurationCurveChartTest {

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

    /** The year is one curve. Every other chart sets two curves side by side, the first one drawn first. */
    @Test
    void everyChartShowsItsOwnCurvesInTheOrderTheyAreDrawn() {
        NetLoadGrowthPotentialDto netLoad = LoadDurationCurveChart.of(energyModel.getRapidRunData(), timeStep_h);

        assertEquals(
                List.of(
                        LoadDurationCurvePeriodGrouped.YEAR,
                        LoadDurationCurvePeriodGrouped.SEASON,
                        LoadDurationCurvePeriodGrouped.DAY_NIGHT,
                        LoadDurationCurvePeriodGrouped.WEEK_WEEKEND
                ),
                netLoad.getLoadDurationCurveCharts().stream().map(LoadDurationCurveChartDto::getPeriodGrouped).toList()
        );
        assertEquals(
                List.of(LoadDurationCurvePeriod.TOTAL),
                curvePeriodsOf(netLoad, LoadDurationCurvePeriodGrouped.YEAR)
        );
        assertEquals(
                List.of(LoadDurationCurvePeriod.SUMMER, LoadDurationCurvePeriod.WINTER),
                curvePeriodsOf(netLoad, LoadDurationCurvePeriodGrouped.SEASON)
        );
        assertEquals(
                List.of(LoadDurationCurvePeriod.DAYTIME, LoadDurationCurvePeriod.NIGHTTIME),
                curvePeriodsOf(netLoad, LoadDurationCurvePeriodGrouped.DAY_NIGHT)
        );
        assertEquals(
                List.of(LoadDurationCurvePeriod.WEEKDAY, LoadDurationCurvePeriod.WEEKEND),
                curvePeriodsOf(netLoad, LoadDurationCurvePeriodGrouped.WEEK_WEEKEND)
        );
    }

    @Test
    void everyCurveRunsFromItsHighestOfftakeToItsHighestFeedinWithAnHourForEachPoint() {
        NetLoadGrowthPotentialDto netLoad = LoadDurationCurveChart.of(energyModel.getRapidRunData(), timeStep_h);

        for (LoadDurationCurveChartDto chart : netLoad.getLoadDurationCurveCharts()) {
            for (LoadDurationCurveDto curve : chart.getCurves()) {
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

        NetLoadGrowthPotentialDto netLoad = LoadDurationCurveChart.of(rapidRunData, timeStep_h);

        LoadDurationCurveChartDto year = chartOf(netLoad, LoadDurationCurvePeriodGrouped.YEAR);
        LoadDurationCurveDto yearCurve = year.getCurves().get(0);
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
            NetLoadGrowthPotentialDto netLoad = LoadDurationCurveChart.of(rapidRunData, timeStep_h);
            Double deliveryLimit_kW = netLoad.getContractedDeliveryCapacity_kW();
            Double feedinLimit_kW = netLoad.getContractedFeedinCapacity_kW();
            LoadDurationCurveChartDto year = chartOf(netLoad, LoadDurationCurvePeriodGrouped.YEAR);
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
            LoadDurationCurveChartDto dayNight = chartOf(netLoad, LoadDurationCurvePeriodGrouped.DAY_NIGHT);
            LoadDurationCurveChartDto weekWeekend = chartOf(netLoad, LoadDurationCurvePeriodGrouped.WEEK_WEEKEND);
            assertEquals(year.getOverDeliveryLimit_h(), dayNight.getOverDeliveryLimit_h(), ROUNDING, id);
            assertEquals(year.getOverDeliveryLimit_h(), weekWeekend.getOverDeliveryLimit_h(), ROUNDING, id);
            assertEquals(year.getPeakDelivery_kW(), dayNight.getPeakDelivery_kW(), id);
            assertEquals(year.getPeakDelivery_kW(), weekWeekend.getPeakDelivery_kW(), id);
            // The season curves are the week around each peak of the year.
            LoadDurationCurveChartDto season = chartOf(netLoad, LoadDurationCurvePeriodGrouped.SEASON);
            assertEquals(year.getPeakDelivery_kW(), season.getPeakDelivery_kW(), id);
            assertEquals(year.getPeakFeedin_kW(), season.getPeakFeedin_kW(), id);
            if (stepsOverDelivery > 0 || stepsOverFeedin > 0) connectionsOverALimit++;
        }
        assertTrue(connectionsOverALimit > 0, "this area has connections that go over a limit");
    }

    @Test
    void aGridNodeIsMeasuredAgainstItsOwnCapacity() {
        GridNode node = aNodeWithCapacity();

        NetLoadGrowthPotentialDto netLoad = LoadDurationCurveChart.ofGridNode(node, energyModel.p_timeParameters);

        assertNotNull(netLoad);
        assertEquals(node.p_capacity_kW, netLoad.getContractedDeliveryCapacity_kW());
        assertEquals(node.p_capacity_kW, netLoad.getContractedFeedinCapacity_kW());
        assertTrue(netLoad.getDeliveryCapacityKnown());
        assertTrue(netLoad.getFeedinCapacityKnown());
        LoadDurationCurveChartDto year = chartOf(netLoad, LoadDurationCurvePeriodGrouped.YEAR);
        assertEquals(netLoad.getPeakDelivery_kW(), year.getPeakDelivery_kW());
        assertEquals(netLoad.getPeakFeedin_kW(), year.getPeakFeedin_kW());
        assertEquals(year.getPeakDelivery_kW() / node.p_capacity_kW * 100, year.getDeliveryLimitUsed_pct(), ROUNDING);
        assertEquals(year.getPeakFeedin_kW() / node.p_capacity_kW * 100, year.getFeedinLimitUsed_pct(), ROUNDING);
        assertNotNull(year.getOverDeliveryLimit_h());
        assertNotNull(year.getOverFeedinLimit_h());
    }

    /** A grid node is for electricity or for heat. One with another carrier gets no chart, not a guessed one. */
    @Test
    void aGridNodeForAnotherCarrierThanElectricityOrHeatIsRefused() {
        GridNode gasNode = new GridNode();
        gasNode.p_gridNodeID = "gas node";
        gasNode.p_energyCarrier = OL_EnergyCarriers.METHANE;

        assertThrows(
                IllegalStateException.class,
                () -> LoadDurationCurveChart.ofGridNode(gasNode, energyModel.p_timeParameters)
        );
    }

    private static LoadDurationCurveChartDto chartOf(
            NetLoadGrowthPotentialDto netLoad,
            LoadDurationCurvePeriodGrouped periodGrouped
    ) {
        return netLoad.getLoadDurationCurveCharts().stream()
                .filter(candidate -> candidate.getPeriodGrouped() == periodGrouped)
                .findFirst()
                .orElseThrow(() -> new AssertionError("there is no chart for " + periodGrouped));
    }

    private static List<LoadDurationCurvePeriod> curvePeriodsOf(
            NetLoadGrowthPotentialDto netLoad,
            LoadDurationCurvePeriodGrouped periodGrouped
    ) {
        return chartOf(netLoad, periodGrouped).getCurves().stream().map(LoadDurationCurveDto::getPeriod).toList();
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
