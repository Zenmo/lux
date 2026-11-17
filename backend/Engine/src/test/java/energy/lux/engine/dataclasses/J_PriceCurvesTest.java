package energy.lux.engine.dataclasses;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/**
 * Keeping the planned stretches of a price curve on the timesteps of the run.
 */
class J_PriceCurvesTest {

    @Test
    void aStretchLandsOnTheTimestepsItWasPlannedForAndTheRestStaysUnplanned() {
        J_PriceCurves curves = new J_PriceCurves(10.0, 0.5, 6);

        curves.record(J_PriceCurves.Stage.DAY_AHEAD, 11.0, new double[] {1, 2});

        assertArrayEquals(
                new double[] {Double.NaN, Double.NaN, 1, 2, Double.NaN, Double.NaN},
                curves.getCurve_eurpMWh(J_PriceCurves.Stage.DAY_AHEAD)
        );
    }

    @Test
    void whatFallsOutsideTheRunIsLeftOut() {
        J_PriceCurves curves = new J_PriceCurves(0.0, 1.0, 3);

        curves.record(J_PriceCurves.Stage.AFTER_EVS, -1.0, new double[] {1, 2});
        curves.record(J_PriceCurves.Stage.AFTER_EVS, 2.0, new double[] {3, 4});

        assertArrayEquals(new double[] {2, Double.NaN, 3}, curves.getCurve_eurpMWh(J_PriceCurves.Stage.AFTER_EVS));
    }

    @Test
    void aStageThatWasNeverPlannedHasNoCurve() {
        J_PriceCurves curves = new J_PriceCurves(0.0, 1.0, 3);

        assertFalse(curves.has(J_PriceCurves.Stage.AFTER_BATTERIES));
        assertNull(curves.getCurve_eurpMWh(J_PriceCurves.Stage.AFTER_BATTERIES));
    }
}
