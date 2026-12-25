package energy.lux.engine.dataclasses;

import static com.anylogic.engine.Utilities.*;

import com.fasterxml.jackson.annotation.*;
import energy.lux.engine.optionlists.OL_Days;
import java.time.*;
import java.util.*;

/**
 * TimeParameters
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public final class TimeParameters {
    //// Time constants:
    public static final double HOURS_PER_DAY = 24;
    public static final double HOURS_PER_WEEK = 168;
    public static final double HOURS_PER_YEAR = 8760;
    public static final double HOURS_PER_LEAP_YEAR = 8784;

    //// Time parameters:
    // The engine's hours count from jan 1st 00:00 in the Netherlands.
    // This is an instance field rather than a constant because we might want to configure it differently at some point.
    private final ZoneId timeZone = ZoneId.of("Europe/Amsterdam");
    private final double timeStep_h;
    private final int startYear;
    private final double[] monthStartHours;
    private final int dayOfWeek1January;
    private final double runStartTime_h;
    private final double runEndTime_h;
    private final int summerWeekNumber;
    private final int winterWeekNumber;
    private final double startOfSummerWeek_h;
    private final double startOfWinterWeek_h;

    public TimeParameters(
            double timeStep_h,
            int startYear,
            double runStartTime_h,
            double runEndTime_h,
            int summerWeekNumber,
            int winterWeekNumber
    ) {
        this.timeStep_h = timeStep_h;
        this.startYear = startYear;
        this.monthStartHours = computeMonthStartHours(startYear);
        this.runStartTime_h = runStartTime_h;
        this.runEndTime_h = runEndTime_h;
        this.summerWeekNumber = summerWeekNumber;
        this.winterWeekNumber = winterWeekNumber;
        this.dayOfWeek1January = DayOfWeek.from(LocalDate.of(startYear, 1, 1)).getValue();
        this.startOfSummerWeek_h = roundToInt(24 * (summerWeekNumber * 7 + (8 - dayOfWeek1January) % 7));
        this.startOfWinterWeek_h = roundToInt(24 * (winterWeekNumber * 7 + (8 - dayOfWeek1January) % 7));
    }

    // Creator for deserialisation. (needed because of final fields!)
    @JsonCreator
    public TimeParameters(
            @JsonProperty("timeStep_h") double timeStep_h,
            @JsonProperty("startYear") int startYear,
            @JsonProperty("monthStartHours") double[] monthStartHours,
            @JsonProperty("dayOfWeek1January") int dayOfWeek1January,
            @JsonProperty("runStartTime_h") double runStartTime_h,
            @JsonProperty("runEndTime_h") double runEndTime_h,
            @JsonProperty("summerWeekNumber") int summerWeekNumber,
            @JsonProperty("winterWeekNumber") int winterWeekNumber,
            @JsonProperty("startOfSummerWeek_h") double startOfSummerWeek_h,
            @JsonProperty("startOfWinterWeek_h") double startOfWinterWeek_h
    ) {
        this(timeStep_h, startYear, runStartTime_h, runEndTime_h, summerWeekNumber, winterWeekNumber);
    }

    private static double[] computeMonthStartHours(int startYear) {
        double[] monthStartHours = new double[12];
        double cumulativeHours = 0;
        for (int month = 1; month <= 12; month++) {
            monthStartHours[month - 1] = cumulativeHours;
            cumulativeHours += YearMonth.of(startYear, month).lengthOfMonth() * 24.0;
        }
        return monthStartHours;
    }

    public int getStartYear() {
        return startYear;
    }

    public double[] getMonthStartHours() {
        return monthStartHours;
    }

    public int getDayOfWeek1January() {
        return dayOfWeek1January;
    }

    public double getHoursSinceMondayAt1January_h() {
        return (dayOfWeek1January - 1) * 24.0;
    }

    public double getRunStartTime_h() {
        return runStartTime_h;
    }

    public double getRunEndTime_h() {
        return runEndTime_h;
    }

    public int getNumberOfTimeSteps() {
        return (int) Math.round(getRunDuration_h() / timeStep_h);
    }

    public int getSummerWeekNumber() {
        return summerWeekNumber;
    }

    public int getWinterWeekNumber() {
        return winterWeekNumber;
    }

    public double getStartOfSummerWeek_h() {
        return startOfSummerWeek_h;
    }

    public double getStartOfWinterWeek_h() {
        return startOfWinterWeek_h;
    }

    public double getRunDuration_h() {
        return runEndTime_h - runStartTime_h;
    }

    public static int getDayIndexFromDay(OL_Days day) {
        switch (day) {
            case MONDAY:
                return 0;
            case TUESDAY:
                return 1;
            case WEDNESDAY:
                return 2;
            case THURSDAY:
                return 3;
            case FRIDAY:
                return 4;
            case SATURDAY:
                return 5;
            case SUNDAY:
                return 6;
            default:
                throw new RuntimeException("Day found that should not exist.");
        }
    }

    public static List<OL_Days> getOrderedDaysList() {
        return List.of(
                OL_Days.MONDAY,
                OL_Days.TUESDAY,
                OL_Days.WEDNESDAY,
                OL_Days.THURSDAY,
                OL_Days.FRIDAY,
                OL_Days.SATURDAY,
                OL_Days.SUNDAY
        );
    }

    @Override
    public String toString() {
        return "TimeParameters{"
                + "timeStep_h="
                + timeStep_h
                + ", startYear="
                + startYear
                + ", monthStartHours="
                + java.util.Arrays.toString(monthStartHours)
                + ", dayOfWeek1January="
                + dayOfWeek1January
                + ", runStartTime_h="
                + runStartTime_h
                + ", runEndTime_h="
                + runEndTime_h
                + ", summerWeekNumber="
                + summerWeekNumber
                + ", winterWeekNumber="
                + winterWeekNumber
                + ", startOfSummerWeek_h="
                + startOfSummerWeek_h
                + ", startOfWinterWeek_h="
                + startOfWinterWeek_h
                + '}';
    }

    //// Time Parameter getters
    public double getTimeStep_h() {
        return timeStep_h;
    }

    /**
     * Hours as a duration.
     */
    public static Duration durationOfHours(double hours) {
        return Duration.ofNanos(Math.round(hours * 3_600_000_000_000L));
    }

    /**
     * Midnight jan 1st of the start year.
     */
    public Instant startOfYear() {
        return Year.of(startYear).atMonth(1).atDay(1).atStartOfDay(timeZone).toInstant();
    }

    /**
     * @param hourOfYear hours since jan 1st 00:00 of the start year, like {@link TimeVariables#time_h}
     */
    public Instant instantOfHourOfYear(double hourOfYear) {
        return startOfYear().plus(durationOfHours(hourOfYear));
    }

    /**
     * Calculate instant from number of passed steps.
     *
     * @param timeStepsElapsed steps since the run start,
     *     like {@link energy.lux.engine.EnergyModel#timeStepsElapsed}
     */
    public Instant instantOfTimeStep(int timeStepsElapsed) {
        return instantOfHourOfYear(runStartTime_h + timeStepsElapsed * timeStep_h);
    }

    /**
     * Hours since the run start — the x axis of {@code LiveData} — as an instant.
     */
    public Instant instantOfRunHour(double runHour_h) {
        return startOfYear().plus(durationOfHours(runStartTime_h + runHour_h));
    }

    /**
     * An instant as hours since the run start, for looking up {@code LiveData} by time.
     */
    public double runHourOfInstant(Instant timeStamp) {
        Instant runStart = startOfYear().plus(durationOfHours(runStartTime_h));
        return (double) Duration.between(runStart, timeStamp).toNanos() / 3_600_000_000_000L;
    }

    /**
     * The simulation step.
     */
    @JsonIgnore
    public Duration getTimeStep() {
        return durationOfHours(timeStep_h);
    }

    // Static methods
    public static OL_Days getDayFromDayIndex(int dayIndex) {
        switch (dayIndex) {
            case 0:
                return OL_Days.MONDAY;
            case 1:
                return OL_Days.TUESDAY;
            case 2:
                return OL_Days.WEDNESDAY;
            case 3:
                return OL_Days.THURSDAY;
            case 4:
                return OL_Days.FRIDAY;
            case 5:
                return OL_Days.SATURDAY;
            case 6:
                return OL_Days.SUNDAY;
            default:
                throw new RuntimeException("Day found that should not exist.");
        }
    }
}
