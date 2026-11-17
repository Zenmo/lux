package energy.lux.uiservices.charts;

import energy.lux.dto.PriceCurve;
import energy.lux.dto.PriceCurveStage;
import energy.lux.dto.Prices;
import energy.lux.dto.PricesWindow;
import energy.lux.dto.Profiles;
import energy.lux.dto.ProfilesPeriod;
import energy.lux.dto.ProfilesWindow;
import energy.lux.engine.dataclasses.J_PriceCurves;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.J_ProfilePointer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The numbers of the price chart: the day-ahead price, and the curves an aggregator planned its assets on after
 * each kind of asset moved the price with its market feedback.
 *
 * The chart shows the same periods as the profile charts, so a price can be read next to the load it caused: the
 * windows are taken from the {@link Profiles} of the same scope. Every period is sent per time step, and the year
 * also as daily averages: a year of quarter hours is too dense to read, so it is drawn per day until it is zoomed
 * in. A scope without an aggregator that records its curves only gets the day-ahead price.
 * Worked out on every request, nothing is kept.
 */
public final class PricesChart {
    private static final double HOURS_PER_DAY = 24.0;

    private PricesChart() {
    }

    /**
     * The price windows of a scope.
     *
     * @param plannedCurves the curves of the last rapid run of the scope's aggregator, or null when there is none
     * @param dayAheadPrice the model's day-ahead price, used when there are no planned curves; may be null
     * @param profiles      the profiles of the same scope, whose periods the price windows follow
     * @return null when there is no price at all
     */
    public static Prices of(
            J_PriceCurves plannedCurves,
            J_ProfilePointer dayAheadPrice,
            J_TimeParameters timeParameters,
            Profiles profiles
    ) {
        Map<PriceCurveStage, double[]> curves_eurpMWh = plannedCurves != null
                ? curvesOf(plannedCurves)
                : dayAheadCurve(dayAheadPrice, timeParameters);
        if (curves_eurpMWh.isEmpty()) {
            return null;
        }
        double timeStep_h = timeParameters.getTimeStep_h();
        List<PricesWindow> windows = new ArrayList<>();
        for (ProfilesWindow profilesWindow : profiles.getWindows()) {
            windows.add(window(profilesWindow.getPeriod(), profilesWindow.getStart_h(), profilesWindow.getHours(), curves_eurpMWh, timeStep_h));
        }
        if (windows.isEmpty()) {
            double runDuration_h = timeParameters.getNumberOfTimeSteps() * timeStep_h;
            windows.add(window(ProfilesPeriod.YEAR, 0.0, runDuration_h, curves_eurpMWh, timeStep_h));
        }
        return new Prices(windows.toArray(new PricesWindow[0]));
    }

    private static Map<PriceCurveStage, double[]> curvesOf(J_PriceCurves plannedCurves) {
        Map<PriceCurveStage, double[]> curves_eurpMWh = new EnumMap<>(PriceCurveStage.class);
        for (J_PriceCurves.Stage stage : J_PriceCurves.Stage.values()) {
            if (plannedCurves.has(stage)) {
                curves_eurpMWh.put(stageOf(stage), plannedCurves.getCurve_eurpMWh(stage));
            }
        }
        return curves_eurpMWh;
    }

    /** The day-ahead price at the moments the assets are billed for, one value per time step of the run. */
    private static Map<PriceCurveStage, double[]> dayAheadCurve(J_ProfilePointer dayAheadPrice, J_TimeParameters timeParameters) {
        Map<PriceCurveStage, double[]> curves_eurpMWh = new EnumMap<>(PriceCurveStage.class);
        if (dayAheadPrice != null) {
            curves_eurpMWh.put(
                    PriceCurveStage.DAY_AHEAD,
                    dayAheadPrice.getValues(timeParameters.getRunStartTime_h(), timeParameters.getTimeStep_h(), timeParameters.getNumberOfTimeSteps())
            );
        }
        return curves_eurpMWh;
    }

    private static PriceCurveStage stageOf(J_PriceCurves.Stage stage) {
        return switch (stage) {
            case DAY_AHEAD -> PriceCurveStage.DAY_AHEAD;
            case AFTER_HEAT_PUMPS -> PriceCurveStage.AFTER_HEAT_PUMPS;
            case AFTER_EVS -> PriceCurveStage.AFTER_EVS;
            case AFTER_BATTERIES -> PriceCurveStage.AFTER_BATTERIES;
        };
    }

    private static PricesWindow window(
            ProfilesPeriod period,
            double start_h,
            double hours,
            Map<PriceCurveStage, double[]> curves_eurpMWh,
            double timeStep_h
    ) {
        boolean year = period == ProfilesPeriod.YEAR;
        List<PriceCurve> curves = new ArrayList<>();
        for (Map.Entry<PriceCurveStage, double[]> curve : curves_eurpMWh.entrySet()) {
            double[] values_eurpMWh = cut(curve.getValue(), start_h, hours, timeStep_h);
            double[] daily_eurpMWh = year ? dailyAverages(values_eurpMWh, timeStep_h) : new double[0];
            curves.add(new PriceCurve(curve.getKey(), rounded(values_eurpMWh), rounded(daily_eurpMWh)));
        }
        return new PricesWindow(period, start_h, hours, timeStep_h, curves.toArray(new PriceCurve[0]));
    }

    /**
     * The stretch of a run-long curve from [start_h], counted from the start of the run. A fixed summer or winter
     * week may lie before the start of the run and is then counted a year on, so the curve is read round.
     */
    private static double[] cut(double[] curve_eurpMWh, double start_h, double hours, double timeStep_h) {
        int from = (int) Math.round(start_h / timeStep_h);
        double[] window = new double[(int) Math.round(hours / timeStep_h)];
        for (int i = 0; i < window.length; i++) {
            window[i] = curve_eurpMWh[Math.floorMod(from + i, curve_eurpMWh.length)];
        }
        return window;
    }

    /** The average of each day, over the time steps that were planned; NaN for a day without any. */
    private static double[] dailyAverages(double[] curve_eurpMWh, double timeStep_h) {
        int stepsPerDay = (int) Math.round(HOURS_PER_DAY / timeStep_h);
        int days = (curve_eurpMWh.length + stepsPerDay - 1) / stepsPerDay;
        double[] averages = new double[days];
        for (int day = 0; day < days; day++) {
            averages[day] = averageOfFinite(curve_eurpMWh, day * stepsPerDay, Math.min(curve_eurpMWh.length, (day + 1) * stepsPerDay));
        }
        return averages;
    }

    private static double averageOfFinite(double[] values, int from, int to) {
        double sum = 0.0;
        int count = 0;
        for (int i = from; i < to; i++) {
            if (Double.isFinite(values[i])) {
                sum += values[i];
                count++;
            }
        }
        return count == 0 ? Double.NaN : sum / count;
    }

    /** Rounded to a cent per MWh; a time step that was not planned becomes null. */
    private static Double[] rounded(double[] values_eurpMWh) {
        Double[] out = new Double[values_eurpMWh.length];
        for (int i = 0; i < values_eurpMWh.length; i++) {
            out[i] = Double.isFinite(values_eurpMWh[i]) ? Math.round(values_eurpMWh[i] * 100.0) / 100.0 : null;
        }
        return out;
    }
}
