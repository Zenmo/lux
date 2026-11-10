package energy.lux.engine.holonalgorithms;

import java.util.Arrays;

/**
 * J_VirtualFlexAsset
 */
public class J_VirtualFlexAsset {
    // number of timesteps in the schedule
    public int length;
    public double maxPower_kW;
    public double power_steps_nr;
    public double powerStep_kW;
    public J_PowerRange powerRange;
    public boolean[] allowedOperatingTimes;
    public double[] profile_kW;
    public double[] yearProfile_kW;

    public J_VirtualFlexAsset(
            double maxPower_kW,
            int powerSteps_nr,
            double timeStep_h,
            double length_h,
            boolean[] allowedOperatingTimes
    ) {
        this.length = (int) Math.round(length_h / timeStep_h);
        this.maxPower_kW = maxPower_kW;
        this.power_steps_nr = powerSteps_nr;
        this.powerStep_kW = maxPower_kW / powerSteps_nr;
        this.powerRange = new J_PowerRange(this.powerStep_kW, 0, 0);
        if (allowedOperatingTimes == null) {
            this.allowedOperatingTimes = new boolean[this.length];
            Arrays.fill(this.allowedOperatingTimes, true);
        } else {
            this.allowedOperatingTimes = allowedOperatingTimes;
        }
        this.profile_kW = new double[this.length];
        this.yearProfile_kW = new double[(int) Math.round(365 * 24 / timeStep_h)];
    }

    /**
     * The least power a timestep may run at, for an asset that cannot run slower. None by default.
     */
    public void setMinimumPower(double minimumPower_kW) {
        this.powerRange = new J_PowerRange(this.powerStep_kW, minimumPower_kW, 0);
    }

    @Override
    public String toString() {
        return "max_power_kW: " + maxPower_kW + ", profile " + Arrays.toString(profile_kW);
    }

    public void reset(double initialSOC_fr) {
        this.profile_kW = new double[this.length];
    }
}
