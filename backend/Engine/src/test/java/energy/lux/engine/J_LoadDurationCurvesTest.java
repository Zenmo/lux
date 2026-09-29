package energy.lux.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import energy.lux.engine.dataclasses.J_TimeParameters;
import org.junit.jupiter.api.Test;

public class J_LoadDurationCurvesTest {

    @Test
    public void theWinterCurveCoversTheCalendarWeekOfTheHighestOfftake() {
        J_TimeParameters timeParameters = new J_TimeParameters(1.0, 2025, 0, 8760, 18, 49);
        double[] balance_kW = new double[8760];
        int monday13January = 12 * 24;
        for (int i = monday13January; i < monday13January + 7 * 24; i++) {
            balance_kW[i] = 1;
        }
        balance_kW[16 * 24 + 9] = 1000;

        J_LoadDurationCurves curves = new J_LoadDurationCurves(balance_kW, timeParameters);

        assertEquals(7 * 24, curves.ds_loadDurationCurveWinter_kW.size());
        double lowest = Double.MAX_VALUE;
        double highest = -Double.MAX_VALUE;
        for (int i = 0; i < curves.ds_loadDurationCurveWinter_kW.size(); i++) {
            lowest = Math.min(lowest, curves.ds_loadDurationCurveWinter_kW.getY(i));
            highest = Math.max(highest, curves.ds_loadDurationCurveWinter_kW.getY(i));
        }
        assertEquals(1000.0, highest);
        assertEquals(1.0, lowest);
    }
}
