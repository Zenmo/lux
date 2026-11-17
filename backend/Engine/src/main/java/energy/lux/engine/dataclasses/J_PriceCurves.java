package energy.lux.engine.dataclasses;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;

/**
 * The day-ahead price curves an aggregator planned on over a run, one value per timestep of the run.
 * <p>
 * An aggregator that plans with market feedback passes the price curve from one kind of asset to the next: each
 * kind is planned on the curve the kinds before it left, and leaves it raised where it consumes and lowered where
 * it feeds in. The curves are kept so the results can show how far the planning moves the price; the planning does
 * not read them back. A timestep that no plan covered, such as one before the first plan of a run that does not
 * start at midnight, holds NaN.
 */
public class J_PriceCurves {

    /** Which curve: the day-ahead price itself, or the curve after a kind of asset was planned on it. */
    public enum Stage {
        DAY_AHEAD,
        AFTER_HEAT_PUMPS,
        AFTER_EVS,
        AFTER_BATTERIES
    }

    private final double runStartTime_h;
    private final double timeStep_h;
    private final int numberOfTimeSteps;
    private final Map<Stage, double[]> curves_eurpMWh = new EnumMap<>(Stage.class);

    public J_PriceCurves(double runStartTime_h, double timeStep_h, int numberOfTimeSteps) {
        this.runStartTime_h = runStartTime_h;
        this.timeStep_h = timeStep_h;
        this.numberOfTimeSteps = numberOfTimeSteps;
    }

    public static J_PriceCurves forRun(J_TimeParameters timeParameters) {
        return new J_PriceCurves(
                timeParameters.getRunStartTime_h(),
                timeParameters.getTimeStep_h(),
                timeParameters.getNumberOfTimeSteps()
        );
    }

    /**
     * Keep the curve of one planned stretch, one value per timestep from [startTime_h] on. What falls outside the
     * run is left out.
     */
    public void record(Stage stage, double startTime_h, double[] curve_eurpMWh) {
        double[] curve = this.curves_eurpMWh.computeIfAbsent(stage, ignored -> this.emptyCurve());
        int firstTimeStep = (int) Math.round((startTime_h - this.runStartTime_h) / this.timeStep_h);
        for (int i = 0; i < curve_eurpMWh.length; i++) {
            int timeStep = firstTimeStep + i;
            if (timeStep >= 0 && timeStep < curve.length) {
                curve[timeStep] = curve_eurpMWh[i];
            }
        }
    }

    public boolean has(Stage stage) {
        return this.curves_eurpMWh.containsKey(stage);
    }

    /** A copy of the curve over the whole run, or null when the aggregator never planned that stage. */
    public double[] getCurve_eurpMWh(Stage stage) {
        double[] curve = this.curves_eurpMWh.get(stage);
        return curve == null ? null : curve.clone();
    }

    public double getTimeStep_h() {
        return this.timeStep_h;
    }

    private double[] emptyCurve() {
        double[] curve = new double[this.numberOfTimeSteps];
        Arrays.fill(curve, Double.NaN);
        return curve;
    }
}
