package energy.lux.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/**
 * The engine's hour offsets as java.time.
 */
class J_TimeParametersTest {

    private static final J_TimeParameters TIME = new J_TimeParameters(0.25, 2023, 0.0, 8760.0, 18, 49);

    @Test
    void hourZeroIsMidnightInAmsterdam() {
        assertEquals(Instant.parse("2022-12-31T23:00:00Z"), TIME.instantOfHourOfYear(0.0));
    }

    @Test
    void fractionalHoursKeepTheirMinutes() {
        assertEquals(Instant.parse("2023-01-01T00:15:00+01:00"), TIME.instantOfHourOfYear(0.25));
        assertEquals(Duration.ofMinutes(15), J_TimeParameters.durationOfHours(0.25));
    }

    @Test
    void hoursAreAbsoluteSoSummerTimeDoesNotShiftThem() {
        // 2160 h = 90 days after the start of the year. That is in summer time, so the Amsterdam clock shows
        // april 1st 01:00 instead of 00:00, but the instant is exactly 2160 h after the start of the year.
        assertEquals(Instant.parse("2023-03-31T23:00:00Z"), TIME.instantOfHourOfYear(2160.0));
    }

    @Test
    void timeVariablesReadBackAsAnInstant() {
        J_TimeVariables time = new J_TimeVariables(4, TIME);

        assertEquals(TIME.instantOfHourOfYear(1.0), time.getInstant(TIME));
    }
}
