package energy.lux.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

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
    void runHoursCountFromTheRunStart() {
        J_TimeParameters time = new J_TimeParameters(0.25, 2023, 24.0, 8760.0, 18, 49);

        assertEquals(Instant.parse("2023-01-02T00:00:00+01:00"), time.instantOfRunHour(0.0));
        assertEquals(1.0, time.runHourOfInstant(Instant.parse("2023-01-02T01:00:00+01:00")));
    }

    @Test
    void timeParametersSurviveSerialization() throws Exception {
        // timeZone became an instance field; it must round-trip, or the JSON must not carry it.
        String json = new ObjectMapper().writeValueAsString(TIME);
        J_TimeParameters back = new ObjectMapper().readValue(json, J_TimeParameters.class);

        assertEquals(Instant.parse("2022-12-31T23:00:00Z"), back.instantOfHourOfYear(0.0));
        // 2023-04-01T00:00+02:00 is 2159 h after the year start: march 31st has 25 hours in Amsterdam.
        assertEquals(2159.0, back.runHourOfInstant(Instant.parse("2023-04-01T00:00:00+02:00")));
    }

    @Test
    void timeVariablesReadBackAsAnInstant() {
        J_TimeVariables time = new J_TimeVariables(4, TIME);

        assertEquals(TIME.instantOfHourOfYear(1.0), time.getInstant(TIME));
    }
}
