package energy.lux.engine.holonalgorithms;

import java.util.Arrays;

/**
 * A battery as BatteryScheduler builds its schedule: the power per timestep and the state of charge that
 * results.
 * The state of charge stays between a floor and a ceiling per timestep. For a home battery those are 0 and the
 * storage capacity throughout, which is what the constructors set. An EV with V2G gets a floor that keeps its
 * next departure reachable and may only operate while it is plugged in; the EMS that builds it knows the
 * trips, this class does not. stateOfCharge_kWh[i] is the state of charge at the end of timestep i, and the floor and the
 * ceiling are bounds on exactly that.
 */
public class VirtualBattery {
    // number of timesteps in the schedule
    public int length;
    public double maximumChargePower_kW;
    public double maximumDischargePower_kW;
    public double powerStep_kW;
    public double storageCapacity_kWh;
    public double initialStateOfCharge_fr;
    public double initialStateOfCharge_kWh;
    public double etaCharge_fr;
    public double etaDischarge_fr;
    public boolean[] allowedOperatingTimes;
    public double[] minimumStateOfCharge_kWh;
    public double[] maximumStateOfCharge_kWh;
    public double[] profile_kW;
    public double[] yearProfile_kW;
    public double[] stateOfCharge_kWh;

    /**
     * A battery that charges and discharges at the same maximum power.
     */
    public VirtualBattery(
            double maximumPower_kW,
            double batteryPowerStep_kW,
            double storageCapacity_kWh,
            double initialStateOfCharge_fr,
            double etaCharge_fr,
            double etaDischarge_fr,
            double timeStep_h,
            double length_h,
            boolean[] allowedOperatingTimes
    ) {
        this(
                maximumPower_kW,
                maximumPower_kW,
                batteryPowerStep_kW,
                storageCapacity_kWh,
                initialStateOfCharge_fr,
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
    public VirtualBattery(
            double maximumChargePower_kW,
            double maximumDischargePower_kW,
            double powerStep_kW,
            double storageCapacity_kWh,
            double initialStateOfCharge_fr,
            double etaCharge_fr,
            double etaDischarge_fr,
            double timeStep_h,
            double length_h,
            boolean[] allowedOperatingTimes
    ) {
        this.length = (int) Math.round(length_h / timeStep_h);
        this.maximumChargePower_kW = maximumChargePower_kW;
        this.maximumDischargePower_kW = maximumDischargePower_kW;
        this.powerStep_kW = powerStep_kW;
        this.storageCapacity_kWh = storageCapacity_kWh;
        this.initialStateOfCharge_fr = initialStateOfCharge_fr;
        this.initialStateOfCharge_kWh = initialStateOfCharge_fr * storageCapacity_kWh;
        this.etaCharge_fr = etaCharge_fr;
        this.etaDischarge_fr = etaDischarge_fr;
        this.allowedOperatingTimes = allowedOperatingTimes == null
                ? alwaysAllowed(this.length)
                : allowedOperatingTimes;
        assertLength(this.allowedOperatingTimes.length, "allowedOperatingTimes");
        this.minimumStateOfCharge_kWh = new double[this.length];
        this.maximumStateOfCharge_kWh = new double[this.length];
        Arrays.fill(this.maximumStateOfCharge_kWh, storageCapacity_kWh);
        this.profile_kW = new double[this.length];
        this.yearProfile_kW = new double[(int) Math.round(365 * 24 / timeStep_h)];
        this.stateOfCharge_kWh = new double[this.length];
        Arrays.fill(this.stateOfCharge_kWh, this.initialStateOfCharge_kWh);
    }

    /**
     * Replaces the floor and the ceiling of the state of charge, for a battery whose room changes over the
     * forecast. The scheduler never moves the state of charge out of these bounds, but it does not move it into
     * them either: a state of charge that starts below its floor has to be brought up by the caller first.
     */
    public void setStateOfChargeBounds(double[] minimumStateOfCharge_kWh, double[] maximumStateOfCharge_kWh) {
        assertLength(minimumStateOfCharge_kWh.length, "minimumStateOfCharge_kWh");
        assertLength(maximumStateOfCharge_kWh.length, "maximumStateOfCharge_kWh");
        for (int i = 0; i < this.length; i++) {
            assertBoundsAreOrdered(i, minimumStateOfCharge_kWh[i], maximumStateOfCharge_kWh[i]);
        }
        this.minimumStateOfCharge_kWh = minimumStateOfCharge_kWh;
        this.maximumStateOfCharge_kWh = maximumStateOfCharge_kWh;
    }

    @Override
    public String toString() {
        return "maximumChargePower_kW: "
                + maximumChargePower_kW
                + ", maximumDischargePower_kW: "
                + maximumDischargePower_kW
                + ", profile "
                + Arrays.toString(profile_kW);
    }

    public void reset(double initialStateOfCharge_fr) {
        this.initialStateOfCharge_fr = initialStateOfCharge_fr;
        this.initialStateOfCharge_kWh = initialStateOfCharge_fr * this.storageCapacity_kWh;
        this.profile_kW = new double[this.length];
        this.stateOfCharge_kWh = new double[this.length];
        Arrays.fill(this.stateOfCharge_kWh, this.initialStateOfCharge_kWh);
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

    private void assertBoundsAreOrdered(int timeStep, double minimumStateOfCharge_kWh, double maximumStateOfCharge_kWh) {
        if (minimumStateOfCharge_kWh < 0 || minimumStateOfCharge_kWh > maximumStateOfCharge_kWh || maximumStateOfCharge_kWh > this.storageCapacity_kWh) {
            throw new IllegalArgumentException(String.format(
                    "State of charge bounds at timestep %d must satisfy 0 <= floor <= ceiling <= %s kWh, got floor %s and ceiling %s",
                    timeStep,
                    this.storageCapacity_kWh,
                    minimumStateOfCharge_kWh,
                    maximumStateOfCharge_kWh
            ));
        }
    }
}
