package energy.lux.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.anylogic.engine.analysis.DataSet;
import energy.lux.engine.dataclasses.J_TimeParameters;
import org.junit.jupiter.api.Test;

public class J_LoadDurationCurvesTest {

    private static final int WEEK = 7 * 24;

    private final J_TimeParameters year2025 = new J_TimeParameters(1.0, 2025, 0, 8760, 18, 49);

    @Test
    public void theWinterCurveCoversTheWeekAroundTheHighestOfftake() {
        double[] balance_kW = new double[8760];
        int friday17January_0900 = 16 * 24 + 9;
        fillWeek(balance_kW, friday17January_0900 - WEEK / 2, 1);
        balance_kW[friday17January_0900] = 1000;

        J_LoadDurationCurves curves = new J_LoadDurationCurves(balance_kW, year2025);

        assertWeekCurve(curves.ds_loadDurationCurveWinter_kW, 1000, 1);
    }

    @Test
    public void anOfftakePeakInTheFirstDaysGivesTheFirstWeekOfTheYear() {
        double[] balance_kW = new double[8760];
        fillWeek(balance_kW, 0, 1);
        balance_kW[30] = 1000;

        J_LoadDurationCurves curves = new J_LoadDurationCurves(balance_kW, year2025);

        assertWeekCurve(curves.ds_loadDurationCurveWinter_kW, 1000, 1);
    }

    @Test
    public void aFeedInPeakInTheLastDaysGivesTheLastWeekOfTheYear() {
        double[] balance_kW = new double[8760];
        fillWeek(balance_kW, 8760 - WEEK, -1);
        balance_kW[8750] = -1000;

        J_LoadDurationCurves curves = new J_LoadDurationCurves(balance_kW, year2025);

        assertWeekCurve(curves.ds_loadDurationCurveSummer_kW, -1, -1000);
    }

    private static void fillWeek(double[] balance_kW, int from, double value) {
        for (int i = from; i < from + WEEK; i++) {
            balance_kW[i] = value;
        }
    }

    private static void assertWeekCurve(DataSet curve, double highest, double lowest) {
        assertEquals(WEEK, curve.size());
        double curveHighest = -Double.MAX_VALUE;
        double curveLowest = Double.MAX_VALUE;
        for (int i = 0; i < curve.size(); i++) {
            curveHighest = Math.max(curveHighest, curve.getY(i));
            curveLowest = Math.min(curveLowest, curve.getY(i));
        }
        assertEquals(highest, curveHighest);
        assertEquals(lowest, curveLowest);
    }
}
