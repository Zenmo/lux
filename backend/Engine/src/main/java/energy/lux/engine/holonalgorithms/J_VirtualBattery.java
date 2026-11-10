package energy.lux.engine.holonalgorithms;

import java.util.Arrays;

/**
 * A battery as J_BatteryScheduler builds its schedule: the power per timestep and the state of charge that
 * results.
 * The state of charge stays between a floor and a ceiling per timestep. For a home battery those are 0 and the
 * storage capacity throughout, which is what the constructors set. An EV with V2G gets a floor that keeps its
 * next departure reachable and may only operate while it is plugged in; the EMS that builds it knows the
 * trips, this class does not. SOC_kWh[i] is the state of charge at the end of timestep i, and the floor and the
 * ceiling are bounds on exactly that.
 */
public class J_VirtualBattery {
    // number of timesteps in the schedule
    public int length;
    public double maxChargePower_kW;
    public double maxDischargePower_kW;
    public double powerStep_kW;
    public J_PowerRange powerRange;
    public double storageCapacity_kWh;
    public double initialSOC_fr;
    public double initialSOC_kWh;
    public double etaCharge_fr;
    public double etaDischarge_fr;
    public boolean[] allowedOperatingTimes;
    public double[] minimumSOC_kWh;
    public double[] maximumSOC_kWh;
    public double[] profile_kW;
    public double[] yearProfile_kW;
    public double[] SOC_kWh;

    /**
     * A battery that charges and discharges at the same maximum power.
     */
    public J_VirtualBattery(
            double maxPower_kW,
            double batteryPowerStep_kW,
            double storageCapacity_kWh,
            double initialSOC_fr,
            double etaCharge_fr,
            double etaDischarge_fr,
            double timeStep_h,
            double length_h,
            boolean[] allowedOperatingTimes
    ) {
        this(
                maxPower_kW,
                maxPower_kW,
                batteryPowerStep_kW,
                storageCapacity_kWh,
                initialSOC_fr,
                etaCharge_fr,
                etaDischarge_fr,
                timeStep_h,
                length_h,
                allowedOperatingTimes
        );
    }

    /**
     * @param allowedOperatingTimes the timesteps the battery may charge or discharge in; null for all of them.
     */
    public J_VirtualBattery(
            double maxChargePower_kW,
            double maxDischargePower_kW,
            double powerStep_kW,
            double storageCapacity_kWh,
            double initialSOC_fr,
            double etaCharge_fr,
            double etaDischarge_fr,
            double timeStep_h,
            double length_h,
            boolean[] allowedOperatingTimes
    ) {
        this.length = (int) Math.round(length_h / timeStep_h);
        this.maxChargePower_kW = maxChargePower_kW;
        this.maxDischargePower_kW = maxDischargePower_kW;
        this.powerStep_kW = powerStep_kW;
        this.powerRange = new J_PowerRange(powerStep_kW, 0, 0);
        this.storageCapacity_kWh = storageCapacity_kWh;
        this.initialSOC_fr = initialSOC_fr;
        this.initialSOC_kWh = initialSOC_fr * storageCapacity_kWh;
        this.etaCharge_fr = etaCharge_fr;
        this.etaDischarge_fr = etaDischarge_fr;
        this.allowedOperatingTimes = allowedOperatingTimes == null
                ? alwaysAllowed(this.length)
                : allowedOperatingTimes;
        assertLength(this.allowedOperatingTimes.length, "allowedOperatingTimes");
        this.minimumSOC_kWh = new double[this.length];
        this.maximumSOC_kWh = new double[this.length];
        Arrays.fill(this.maximumSOC_kWh, storageCapacity_kWh);
        this.profile_kW = new double[this.length];
        this.yearProfile_kW = new double[(int) Math.round(365 * 24 / timeStep_h)];
        this.SOC_kWh = new double[this.length];
        Arrays.fill(this.SOC_kWh, this.initialSOC_kWh);
    }

    /**
     * Replaces the floor and the ceiling of the state of charge, for a battery whose room changes over the
     * forecast. The scheduler never moves the state of charge out of these bounds, but it does not move it into
     * them either: a state of charge that starts below its floor has to be brought up by the caller first.
     */
    public void setStateOfChargeBounds(double[] minimumSOC_kWh, double[] maximumSOC_kWh) {
        assertLength(minimumSOC_kWh.length, "minimumSOC_kWh");
        assertLength(maximumSOC_kWh.length, "maximumSOC_kWh");
        for (int i = 0; i < this.length; i++) {
            assertBoundsAreOrdered(i, minimumSOC_kWh[i], maximumSOC_kWh[i]);
        }
        this.minimumSOC_kWh = minimumSOC_kWh;
        this.maximumSOC_kWh = maximumSOC_kWh;
    }

    /**
     * The least power a timestep may run at per direction, for a battery that cannot run slower. None by default.
     */
    public void setMinimumPowers(double minimumChargePower_kW, double minimumDischargePower_kW) {
        this.powerRange = new J_PowerRange(this.powerStep_kW, minimumChargePower_kW, minimumDischargePower_kW);
    }

    @Override
    public String toString() {
        return "max_charge_power_kW: "
                + maxChargePower_kW
                + ", max_discharge_power_kW: "
                + maxDischargePower_kW
                + ", profile "
                + Arrays.toString(profile_kW);
    }

    public void reset(double initialSOC_fr) {
        this.initialSOC_fr = initialSOC_fr;
        this.initialSOC_kWh = initialSOC_fr * this.storageCapacity_kWh;
        this.profile_kW = new double[this.length];
        this.SOC_kWh = new double[this.length];
        Arrays.fill(this.SOC_kWh, this.initialSOC_kWh);
    }

    private static boolean[] alwaysAllowed(int length) {
        boolean[] allowedOperatingTimes = new boolean[length];
        Arrays.fill(allowedOperatingTimes, true);
        return allowedOperatingTimes;
    }

    private void assertLength(int arrayLength, String arrayName) {
        if (arrayLength != this.length) {
            throw new IllegalArgumentException(String.format(
                    "%s has %d timesteps, the schedule of this battery has %d",
                    arrayName,
                    arrayLength,
                    this.length
            ));
        }
    }

    private void assertBoundsAreOrdered(int timeStep, double minimumSOC_kWh, double maximumSOC_kWh) {
        if (minimumSOC_kWh < 0 || minimumSOC_kWh > maximumSOC_kWh || maximumSOC_kWh > this.storageCapacity_kWh) {
            throw new IllegalArgumentException(String.format(
                    "State of charge bounds at timestep %d must satisfy 0 <= floor <= ceiling <= %s kWh, got floor %s and ceiling %s",
                    timeStep,
                    this.storageCapacity_kWh,
                    minimumSOC_kWh,
                    maximumSOC_kWh
            ));
        }
    }
}
