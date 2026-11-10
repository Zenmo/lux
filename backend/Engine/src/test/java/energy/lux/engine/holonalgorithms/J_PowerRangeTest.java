package energy.lux.engine.holonalgorithms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

public class J_PowerRangeTest {
    private static final double tolerance_kW = 1e-12;
    private static final J_PowerRange asymmetricRange = new J_PowerRange(0.55, 1.4, 4.1);

    @Test
    void movesFollowTheTableOfTheDesign() {
        assertMoves(-4.65, -4.1, -5.2);
        assertMoves(-4.1, 0.0, -4.65);
        assertMoves(0.0, 1.4, -4.1);
        assertMoves(1.4, 1.95, 0.0);
        assertMoves(1.65, 2.2, 1.4);
    }

    @Test
    void onlyOffAndPowersFromTheMinimumOnAreAllowed() {
        assertTrue(asymmetricRange.allows(0.0));
        assertTrue(asymmetricRange.allows(1.4));
        assertTrue(asymmetricRange.allows(-4.1));
        assertTrue(asymmetricRange.allows(11.0));
        assertTrue(asymmetricRange.allows(-11.0));
        assertFalse(asymmetricRange.allows(0.55));
        assertFalse(asymmetricRange.allows(-0.55));
        assertFalse(asymmetricRange.allows(-3.55));
    }

    @Test
    void roundingAroundAnEdgeDoesNotMakeAPowerForbidden() {
        assertTrue(asymmetricRange.allows(1.4 - 1e-12));
        assertTrue(asymmetricRange.allows(-4.1 + 1e-12));
        assertTrue(asymmetricRange.allows(1e-12));
    }

    /**
     * Exactly the step, not merely close to it: the golden master of the schedulers compares bit for bit.
     */
    @Test
    void withoutMinimumsEveryMoveIsExactlyTheStep() {
        J_PowerRange rangeWithoutMinimums = new J_PowerRange(0.55, 0.0, 0.0);

        assertFalse(rangeWithoutMinimums.hasMinimumPower());
        for (double power_kW : new double[] {-11.0, -0.3, 0.0, 0.3, 11.0}) {
            assertEquals(0.55, rangeWithoutMinimums.moveUp_kW(power_kW));
            assertEquals(0.55, rangeWithoutMinimums.moveDown_kW(power_kW));
            assertTrue(rangeWithoutMinimums.allows(power_kW));
        }
    }

    @Test
    void oneMinimumIsEnoughToHaveAMinimumPower() {
        assertTrue(new J_PowerRange(0.55, 1.4, 0.0).hasMinimumPower());
        assertTrue(new J_PowerRange(0.55, 0.0, 4.1).hasMinimumPower());
    }

    private static void assertMoves(double power_kW, double powerAfterMoveUp_kW, double powerAfterMoveDown_kW) {
        assertEquals(powerAfterMoveUp_kW, power_kW + asymmetricRange.moveUp_kW(power_kW), tolerance_kW);
        assertEquals(powerAfterMoveDown_kW, power_kW - asymmetricRange.moveDown_kW(power_kW), tolerance_kW);
    }
}
