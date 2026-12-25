package zeroPackage;

import java.util.Arrays;

public class FlexConsumptionAsset {
    public int length; // number of timesteps in the schedule
    public double maximumPower_kW;
    public double numberOfPowerSteps;
    public double minimumPower_kW;
    public double storageCapacity_kWh;
    public boolean[] allowedOperatingTimes;
    public double[] profile_kW;
    //public double[] yearProfile_kW;

    public FlexConsumptionAsset(double maximumPower_kW, int numberOfPowerSteps, double timeStep_h, double length_h, boolean[] allowedOperatingTimes) {
        this.length = (int) Math.round(length_h / timeStep_h);
        this.maximumPower_kW = maximumPower_kW;
        this.numberOfPowerSteps = numberOfPowerSteps;
        this.minimumPower_kW = maximumPower_kW / numberOfPowerSteps;
        if (allowedOperatingTimes == null) {
            this.allowedOperatingTimes =  new boolean[this.length];
            Arrays.fill(this.allowedOperatingTimes, true);
        } else {
            this.allowedOperatingTimes = allowedOperatingTimes;
        }
        this.profile_kW = new double[this.length];
        //this.yearProfile_kW = new double[(int) Math.round(365 * 24 / timeStep_h)];
        
    }

    @Override
    public String toString() {
        return "maximumPower_kW: " + maximumPower_kW + ", profile " + Arrays.toString(profile_kW);
    }

    //@Override
    public void reset(double initialStateOfCharge_fr) {
        this.profile_kW = new double[this.length];        
    }
}

