package energy.lux.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.datastructures.ZeroAccumulator;
import energy.lux.engine.optionlists.OL_ProfileUnits;
import energy.lux.engine.utils.LUXMath;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * A model that steps at one minute instead of a quarter of an hour.
 *
 * <p>One minute is 1/60 h, which no double holds exactly, where 0.25 h is exact. Everything that compares a time
 * with {@code ==} or cuts a time off to an index has to survive that. The runs here start on 21 June, because
 * rounding only shows once the hour count is large.
 */
class OneMinuteTimeStepTest {

    private static final double MINUTE_h = 1.0 / 60;
    private static final int MINUTES_PER_DAY = 24 * 60;
    private static final double RUN_START_h = 171 * 24.0;
    private static final J_TimeParameters TWO_DAYS =
            new J_TimeParameters(MINUTE_h, 2025, RUN_START_h, RUN_START_h + 48, 18, 49);

    @Test
    void theLastStepOfEachDayIsTheMinuteBeforeMidnight() {
        J_TimeVariables time = new J_TimeVariables();
        List<Integer> lastStepsOfDay = new ArrayList<>();
        for (int step = 0; step < TWO_DAYS.getNumberOfTimeSteps(); step++) {
            time.updateTimeVariables(step, TWO_DAYS);
            if (time.isLastTimeStepOfDay()) {
                lastStepsOfDay.add(step);
            }
        }
        assertEquals(List.of(MINUTES_PER_DAY - 1, 2 * MINUTES_PER_DAY - 1), lastStepsOfDay);
    }

    @Test
    void wholeHoursAndMidnightAreHitExactly() {
        J_TimeVariables time = new J_TimeVariables();
        for (int hour = 0; hour <= 48; hour++) {
            time.updateTimeVariables(hour * 60, TWO_DAYS);
            assertEquals(RUN_START_h + hour, time.getT_h());
            assertEquals(hour % 24, time.getTimeOfDay_h());
            assertEquals(hour, time.getAnyLogicTime_h());
        }
    }

    /** The whole-step arithmetic must not move a single bit for the step every existing model runs at. */
    @Test
    void aQuarterHourStepGivesTheSameTimesAsAddingUpHours() {
        J_TimeParameters year = new J_TimeParameters(0.25, 2025, 0.0, 8760.0, 18, 49);
        J_TimeVariables time = new J_TimeVariables();
        for (int step = 0; step < year.getNumberOfTimeSteps(); step++) {
            time.updateTimeVariables(step, year);
            double addedUp_h = step * 0.25;
            assertEquals(addedUp_h, time.getT_h());
            assertEquals(addedUp_h, time.getAnyLogicTime_h());
            assertEquals(addedUp_h % 24, time.getTimeOfDay_h());
            assertEquals(addedUp_h % 24 == 23.75, time.isLastTimeStepOfDay());
        }
    }

    @Test
    void timeStampsFallOnTheMinute() {
        for (int step = 0; step <= TWO_DAYS.getNumberOfTimeSteps(); step++) {
            Instant timeStamp = TWO_DAYS.instantOfTimeStep(step);
            assertEquals(0, timeStamp.getNano(), "step " + step);
            assertEquals(0, timeStamp.getEpochSecond() % 60, "step " + step);
        }
    }

    @Test
    void aDayIsAWholeNumberOfMinutesButNotOfOddSteps() {
        assertTrue(LUXMath.isWholeMultiple(24.0, MINUTE_h));
        assertTrue(LUXMath.isWholeMultiple(24.0, 0.25));
        assertFalse(LUXMath.isWholeMultiple(24.0, 0.7));
        // Why the remainder cannot answer this: it is a rounding leftover, not zero.
        assertFalse(24.0 % MINUTE_h == 0);
    }

    @Test
    void accumulatorsIntegrateMinutesToTheRightEnergy() {
        ZeroAccumulator totalsOnly = new ZeroAccumulator(false, MINUTE_h, 24, MINUTE_h);
        ZeroAccumulator perMinute = new ZeroAccumulator(true, MINUTE_h, 24, MINUTE_h);
        ZeroAccumulator perDay = new ZeroAccumulator(true, 24, 24, MINUTE_h);
        for (int step = 0; step < MINUTES_PER_DAY; step++) {
            totalsOnly.addStep(60);
            perMinute.addStep(60);
            perDay.addStep(60);
        }
        // 60 kW for 24 h
        assertEquals(1440, totalsOnly.getIntegral_kWh(), 1e-9);
        assertEquals(1440, perMinute.getIntegral_kWh(), 1e-9);
        assertEquals(1440, perDay.getIntegral_kWh(), 1e-9);
        assertEquals(MINUTES_PER_DAY, perMinute.getTimeSeries_kW().length);
        assertEquals(60, perDay.getTimeSeries_kW()[0], 1e-9);
    }

    @Test
    void aCloneKeepsTheStepOfItsOriginal() {
        ZeroAccumulator original = new ZeroAccumulator(false, MINUTE_h, 24, MINUTE_h);
        ZeroAccumulator clone = original.getClone();
        clone.addStep(60);
        assertEquals(1, clone.getIntegral_kWh(), 1e-12);
    }

    @Test
    void anAccumulatorPerMinuteAddsUpIntoOnePerDay() {
        ZeroAccumulator perMinute = new ZeroAccumulator(true, MINUTE_h, 24, MINUTE_h);
        ZeroAccumulator perDay = new ZeroAccumulator(true, 24, 24, MINUTE_h);
        for (int step = 0; step < MINUTES_PER_DAY; step++) {
            perMinute.addStep(60);
        }
        perDay.add(perMinute);
        assertEquals(60, perDay.getTimeSeries_kW()[0], 1e-9);
    }

    @Test
    void aMinuteProfileIsReadAtEveryMinuteOfTheYear() {
        int minutesPerYear = 365 * MINUTES_PER_DAY;
        double[] minuteOfYear = new double[minutesPerYear];
        for (int minute = 0; minute < minutesPerYear; minute++) {
            minuteOfYear[minute] = minute;
        }
        J_ProfilePointer profile = new J_ProfilePointer("minutes", minuteOfYear, MINUTE_h, 0, OL_ProfileUnits.KW);
        J_TimeParameters year = new J_TimeParameters(MINUTE_h, 2025, 0.0, 8760.0, 18, 49);
        J_TimeVariables time = new J_TimeVariables();
        for (int step = 0; step < minutesPerYear; step++) {
            time.updateTimeVariables(step, year);
            assertEquals(step, profile.getValue(time.getT_h()), "minute " + step);
        }
    }

    @Test
    void aQuarterHourProfileIsStillCutOffToTheQuarterBefore() {
        double[] quarterOfDay = new double[96];
        for (int quarter = 0; quarter < 96; quarter++) {
            quarterOfDay[quarter] = quarter;
        }
        J_ProfilePointer profile = new J_ProfilePointer("quarters", quarterOfDay, 0.25, 0, OL_ProfileUnits.KW);
        assertEquals(0, profile.getValue(0.0));
        assertEquals(0, profile.getValue(14 * MINUTE_h));
        assertEquals(1, profile.getValue(0.25));
        assertEquals(1, profile.getValue(0.499999));
        assertEquals(95, profile.getValue(23.75));
        // A whole step before the start is refused, as it was before the margin existed.
        assertThrows(RuntimeException.class, () -> profile.getValue(-0.25));
    }
}
