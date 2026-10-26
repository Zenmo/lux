package energy.lux.engine.dataclasses;

import static org.junit.jupiter.api.Assertions.assertEquals;
import energy.lux.engine.J_LoadDurationCurves;
import energy.lux.engine.utils.LUXMath;
import org.junit.jupiter.api.Test;

/**
 * A window around a peak is centred on it, but stays inside the year: never wrapped, never shorter, and never
 * before the start of a run that is shorter than the window.
 */
public class PeakWindowTest {
    private static final double year_h = 8760;

    @Test
    void aWeekIsCentredOnAPeakInTheMiddleOfTheYear() {
        assertEquals(1000 - 84, J_RapidRunData.getPeakWindowStart_h(1000, 168, year_h));
    }

    @Test
    void aPeakInTheFirstOrLastHalfWeekGivesTheFirstOrLastWeek() {
        assertEquals(0, J_RapidRunData.getPeakWindowStart_h(10, 168, year_h));
        assertEquals(0, J_RapidRunData.getPeakWindowStart_h(84, 168, year_h));
        assertEquals(year_h - 168, J_RapidRunData.getPeakWindowStart_h(year_h - 1, 168, year_h));
        assertEquals(year_h - 168, J_RapidRunData.getPeakWindowStart_h(year_h - 84, 168, year_h));
    }

    @Test
    void aDayIsCentredOnAPeakAndStaysInsideTheYear() {
        assertEquals(500 - 12, J_RapidRunData.getPeakWindowStart_h(500, 24, year_h));
        assertEquals(0, J_RapidRunData.getPeakWindowStart_h(6, 24, year_h));
        assertEquals(year_h - 24, J_RapidRunData.getPeakWindowStart_h(year_h - 0.25, 24, year_h));
    }

    @Test
    void aRunShorterThanTheWindowStartsItAtTheStartOfTheRun() {
        assertEquals(0, J_RapidRunData.getPeakWindowStart_h(40, 168, 72));
        assertEquals(0, J_RapidRunData.getPeakWindowStart_h(0, 168, 72));
        assertEquals(0, J_RapidRunData.getPeakWindowStart_h(71.75, 168, 72));
    }

    @Test
    void theHighestAndLowestPointAreTheFirstOfEqualValues() {
        double[] values = {3, 7, -2, 7, -2, 1};
        assertEquals(1, LUXMath.indexOfMax(values));
        assertEquals(2, LUXMath.indexOfMin(values));
        assertEquals(0, LUXMath.indexOfMax(new double[] {5}));
        assertEquals(0, LUXMath.indexOfMin(new double[] {5}));
    }

    @Test
    void theSeasonCurvesHoldAWholeWeekWhenThePeakIsAtTheEdgeOfTheYear() {
        double timeStep_h = 0.25;
        int steps = (int) (year_h / timeStep_h);
        int week = (int) (168 / timeStep_h);
        double[] load_kW = new double[steps];
        for (int i = 0; i < steps; i++) {
            load_kW[i] = 1 + i % 7;
        }
        // highest offtake in the first hours
        load_kW[5] = 1000;
        // highest feed-in in the last hours
        load_kW[steps - 2] = -1000;
        J_TimeParameters timeParameters = new J_TimeParameters(timeStep_h, 2023, 0, year_h, 18, 49);

        J_LoadDurationCurves curves = new J_LoadDurationCurves(load_kW, timeParameters);

        double firstWeek_kW = 0;
        double lastWeek_kW = 0;
        for (int i = 0; i < week; i++) {
            firstWeek_kW += load_kW[i];
            lastWeek_kW += load_kW[steps - week + i];
        }
        assertEquals(week, curves.ds_loadDurationCurveWinter_kW.size());
        assertEquals(firstWeek_kW, sumOf(curves.ds_loadDurationCurveWinter_kW), 1e-6);
        assertEquals(lastWeek_kW, sumOf(curves.ds_loadDurationCurveSummer_kW), 1e-6);
    }

    private static double sumOf(com.anylogic.engine.analysis.DataSet dataSet) {
        double sum = 0;
        for (int i = 0; i < dataSet.size(); i++) {
            sum += dataSet.getY(i);
        }
        return sum;
    }
}
