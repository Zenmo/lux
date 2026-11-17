package energy.lux.engine;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import energy.lux.engine.optionlists.OL_ProfileUnits;
import org.junit.jupiter.api.Test;

/**
 * Reading a stretch of a profile the way the simulation reads it one moment at a time.
 */
class J_ProfilePointerTest {

    // Hourly data that starts two hours before the simulation does, like an ESDL profile moved back a year.
    private static final J_ProfilePointer PROFILE = new J_ProfilePointer(
            "test",
            new double[] {10, 11, 12, 13, 14, 15, 16, 17},
            1.0,
            -2.0,
            OL_ProfileUnits.PRICE_EURPMWH
    );

    @Test
    void valuesStartAtTheDataOfTheMomentNotAtTheArrayIndexOfTheMoment() {
        assertArrayEquals(new double[] {12, 13, 14}, PROFILE.getValues(0.0, 1.0, 3));
    }

    @Test
    void valuesPastTheEndOfTheDataWrapAround() {
        assertArrayEquals(new double[] {16, 17, 10, 11}, PROFILE.getValues(4.0, 1.0, 4));
    }

    @Test
    void aFinerTimeStepRepeatsEachValue() {
        assertArrayEquals(new double[] {12, 12, 13, 13}, PROFILE.getValues(0.0, 0.5, 4));
    }
}
