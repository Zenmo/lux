package energy.lux.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;

import energy.lux.engine.J_ProfilePointer;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.optionlists.OL_ProfileUnits;
import org.junit.jupiter.api.Test;

public class ProfileUpsamplerTest {

    private static final int HOURS_PER_YEAR = 8760;
    private static final int QUARTERS_PER_YEAR = 35040;
    private static final double TOL = 1e-12;

    private static double[] hourIndices() {
        double[] a = new double[HOURS_PER_YEAR];
        for (int i = 0; i < a.length; i++) {
            a[i] = i;
        }
        return a;
    }

    private static double[] dailyShape() { // smooth 24 h cycle in [0,1]: neighbouring hours always differ
        double[] v = new double[HOURS_PER_YEAR];
        for (int i = 0; i < v.length; i++) {
            v[i] = 0.5 + 0.5 * Math.sin(i * Math.PI / 12.0);
        }
        return v;
    }

    private static J_ProfilePointer upsample(double[] hours, double[] values) {
        J_TimeParameters tp = new J_TimeParameters(0.25, 2023, new double[13], 0, HOURS_PER_YEAR, 0, 0); // only getTimeStep_h() is read
        return EngineProfileBuilder.f_createProfilePointer("synthetic", hours, values, OL_ProfileUnits.NORMALIZEDPOWER, null, tp);
    }

    @Test
    void hourlyProfileBecomesQuarterHourly() {
        J_ProfilePointer pp = upsample(hourIndices(), dailyShape());
        assertEquals(QUARTERS_PER_YEAR, pp.getAllValues().length, "quarter-hour points");
    }

    @Test
    void valuesBetweenTwoHoursAreLinearlyInterpolated() {
        double[] v = dailyShape();
        J_ProfilePointer pp = upsample(hourIndices(), v);
        assertEquals(v[12], pp.getValue(12.00), TOL, "node value at t=12.00");
        assertEquals(v[12] + (v[13] - v[12]) * 0.25, pp.getValue(12.25), TOL, "linear interp at t=12.25");
        assertEquals(v[12] + (v[13] - v[12]) * 0.50, pp.getValue(12.50), TOL, "linear interp at t=12.50");
    }

    @Test
    void theLastHourWrapsBackToTheFirstInsteadOfClamping() {
        double[] v = dailyShape();
        J_ProfilePointer pp = upsample(hourIndices(), v);
        assertEquals(v[HOURS_PER_YEAR - 1], pp.getValue(8759.00), TOL, "node value at t=8759.00");
        assertEquals(v[0] + (v[1] - v[0]) * 0.25, pp.getValue(8759.25), TOL, "REPEAT wrap at t=8759.25 must interpolate hour0->hour1");
    }
}
