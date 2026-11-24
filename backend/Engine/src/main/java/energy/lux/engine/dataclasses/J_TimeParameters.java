package energy.lux.engine.dataclasses;

import static com.anylogic.engine.Utilities.*;

import com.fasterxml.jackson.annotation.*;
import energy.lux.engine.optionlists.OL_Days;
import energy.lux.engine.utils.LUXMath;
import java.time.*;
import java.util.*;

/**
 * J_TimeParameters
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public final class J_TimeParameters {
    //// Time parameters:
    // The engine's hours count from jan 1st 00:00 in the Netherlands.
    // This is an instance field rather than a constant because we might want to configure it differently at some point.
    private final ZoneId timeZone = ZoneId.of("Europe/Amsterdam");
    private final double timeStep_h;
    private final int startYear;
    private final double[] monthStartHours;
    private final int dayOfWeek1jan;
    private final double runStartTime_h;
    private final double runEndTime_h;
    private final int summerWeekNumber;
    private final int winterWeekNumber;
    private final double startOfSummerWeek_h;
    private final double startOfWinterWeek_h;
    private final int stepsPerDay;
    private final long runStartStep;

    public J_TimeParameters(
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
        this.dayOfWeek1jan = DayOfWeek.from(LocalDate.of(startYear, 1, 1)).getValue();
        this.startOfSummerWeek_h = roundToInt(24 * (summerWeekNumber * 7 + (8 - dayOfWeek1jan) % 7));
        this.startOfWinterWeek_h = roundToInt(24 * (winterWeekNumber * 7 + (8 - dayOfWeek1jan) % 7));
        boolean runsOnWholeSteps = LUXMath.isWholeMultiple(24.0, timeStep_h)
                && LUXMath.isWholeMultiple(runStartTime_h, timeStep_h);
        this.stepsPerDay = runsOnWholeSteps ? (int) Math.round(24.0 / timeStep_h) : 0;
        this.runStartStep = runsOnWholeSteps ? Math.round(runStartTime_h / timeStep_h) : 0;
        if (!runsOnWholeSteps) {
            traceln(
                    "WARNING: a time step of %s h starting at hour %s does not divide a day into whole steps. "
                    + "Time of day is then added up in hours, which is only exact for steps like 0.25 h.",
                    timeStep_h,
                    runStartTime_h
            );
        }
    }

    // Creator for deserialisation. (needed because of final fields!)
    @JsonCreator
    public J_TimeParameters(
            @JsonProperty("timeStep_h") double timeStep_h,
            @JsonProperty("startYear") int startYear,
            @JsonProperty("monthStartHours") double[] monthStartHours,
            @JsonProperty("dayOfWeek1jan") int dayOfWeek1jan,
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

    public int getDayOfWeek1jan() {
        return dayOfWeek1jan;
    }

    public double getHoursSinceMondayAt1jan_h() {
        return (dayOfWeek1jan - 1) * 24.0;
    }

    public double getRunStartTime_h() {
        return runStartTime_h;
    }

    public double getRunEndTime_h() {
        return runEndTime_h;
    }

    /**
     * How many steps make a day, or 0 when the step does not divide a day evenly or the run does not start on a
     * step.
     *
     * <p>{@link J_TimeVariables} counts in these whole steps instead of adding up hours. A step of 0.25 h is exact
     * in binary, so adding it up lands exactly on every hour and on midnight. A step of one minute is 1/60 h,
     * which no double holds exactly, and then "is this the last step of the day" stops being true on the step
     * where it should be.
     */
    @JsonIgnore
    public int getStepsPerDay() {
        return stepsPerDay;
    }

    /**
     * The step the run starts on, counted from jan 1st 00:00. Only meaningful when {@link #getStepsPerDay()} is
     * not 0.
     */
    @JsonIgnore
    public long getRunStartStep() {
        return runStartStep;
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
        return "J_TimeParameters{"
                + "timeStep_h="
                + timeStep_h
                + ", startYear="
                + startYear
                + ", monthStartHours="
                + java.util.Arrays.toString(monthStartHours)
                + ", dayOfWeek1jan="
                + dayOfWeek1jan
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
     * Hours as a duration, to the microsecond.
     *
     * <p>Not to the nanosecond: halfway the year an hour count in nanoseconds is past what a double holds
     * exactly, and the result then lands 2 ns beside a whole minute as often as on it. A time stamp of
     * 10:04:59.999999998 is read as 10:04 by anything that cuts it off to the minute.
     */
    public static Duration durationOfHours(double hours) {
        return Duration.ofNanos(Math.round(hours * 3_600_000_000L) * 1_000L);
    }

    /**
     * Midnight jan 1st of the start year.
     */
    public Instant startOfYear() {
        return Year.of(startYear).atMonth(1).atDay(1).atStartOfDay(timeZone).toInstant();
    }

    /**
     * @param hourOfYear hours since jan 1st 00:00 of the start year, like {@link J_TimeVariables#t_h}
     */
    public Instant instantOfHourOfYear(double hourOfYear) {
        return startOfYear().plus(durationOfHours(hourOfYear));
    }

    /**
     * Calculate instant from number of passed steps.
     *
     * @param timeStepsElapsed steps since the run start,
     *     like {@link energy.lux.engine.EnergyModel#v_timeStepsElapsed}
     */
    public Instant instantOfTimeStep(int timeStepsElapsed) {
        return instantOfHourOfYear(runStartTime_h + timeStepsElapsed * timeStep_h);
    }

    /**
     * Hours since the run start — the x axis of {@code J_LiveData} — as an instant.
     */
    public Instant instantOfRunHour(double runHour_h) {
        return startOfYear().plus(durationOfHours(runStartTime_h + runHour_h));
    }

    /**
     * An instant as hours since the run start, for looking up {@code J_LiveData} by time.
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
