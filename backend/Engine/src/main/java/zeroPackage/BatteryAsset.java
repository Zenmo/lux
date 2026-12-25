package zeroPackage;

import java.util.Arrays;

public class BatteryAsset {
    public int length; // number of timesteps in the schedule
    public double maximumPower_kW;
    public double minimumPower_kW;
    public double storageCapacity_kWh;
    public double initialStateOfCharge_fr;
    public double initialStateOfCharge_kWh;
    public double etaCharge_fr;
    public double etaDischarge_fr;
    public boolean[] allowedOperatingTimes;
    public double[] profile_kW;
    public double[] yearProfile_kW;
    public double[] stateOfCharge_kWh;

    public BatteryAsset(double maximumPower_kW, double batteryPowerStep_kW, double storageCapacity_kWh, double initialStateOfCharge_fr, double etaCharge_fr, double etaDischarge_fr, double timeStep_h, int length_h, boolean[] allowedOperatingTimes) {
        this.length = (int) Math.round(length_h / timeStep_h);
        this.maximumPower_kW = maximumPower_kW;
        this.minimumPower_kW = batteryPowerStep_kW;
        this.storageCapacity_kWh = storageCapacity_kWh;
        this.initialStateOfCharge_fr = initialStateOfCharge_fr;
        this.initialStateOfCharge_kWh = initialStateOfCharge_fr * storageCapacity_kWh;
        this.etaCharge_fr = etaCharge_fr;
        this.etaDischarge_fr = etaDischarge_fr;
        this.allowedOperatingTimes = (allowedOperatingTimes == null) ? new boolean[this.length] : allowedOperatingTimes;
        Arrays.fill(this.allowedOperatingTimes, true);
        this.profile_kW = new double[this.length];
        this.yearProfile_kW = new double[(int) Math.round(365 * 24 / timeStep_h)];
        this.stateOfCharge_kWh = new double[this.length];
        Arrays.fill(this.stateOfCharge_kWh, this.initialStateOfCharge_kWh);
    }

    @Override
    public String toString() {
        return "maximumPower_kW: " + maximumPower_kW + ", profile " + Arrays.toString(profile_kW);
    }

    //@Override
    public void reset(double initialStateOfCharge_fr) {
        this.initialStateOfCharge_fr = initialStateOfCharge_fr;
        this.initialStateOfCharge_kWh = initialStateOfCharge_fr * this.storageCapacity_kWh;
        this.profile_kW = new double[this.length];
        this.stateOfCharge_kWh = new double[this.length];
        Arrays.fill(this.stateOfCharge_kWh, this.initialStateOfCharge_kWh);
    }
}

