package energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements;

import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.energyassets.J_EAEV.EVTrip;
import java.util.List;

/**
 * The state of charge an EV requires at the end of every timestep of the run: the least from which charging at full
 * power whenever it is plugged in still meets every later departure target. This represents a minimal target for
 * charging and V2G algorithms should discharge no further than it.
 * It depends only on the trips, the vehicle and the settings, it can be worked out once per EV per RapidRun.
 * It is worked out backwards from the end of the run, where the EV has to be back at the state of charge it started
 * the run with. The run stands for a year that repeats, so an EV that ends emptier than it started has driven on
 * energy it never charged.
 */
public class J_EVChargingRequirement {
    private final J_TimeParameters timeParameters;
    private final double[] requiredSOC_kWh;

    public J_EVChargingRequirement(
            List<EVTrip> trips,
            J_EVTimeline.Vehicle vehicle,
            J_EVTimeline.Settings settings,
            J_TimeParameters timeParameters,
            double requiredAtEndOfRun_kWh
    ) {
        this.timeParameters = timeParameters;
        double timeStep_h = timeParameters.getTimeStep_h();
        int timeStepsInRun = (int) Math.round(
                (timeParameters.getRunEndTime_h() - timeParameters.getRunStartTime_h()) / timeStep_h
        );
        J_EVTimeline run = new J_EVTimeline(
                timeParameters.getRunStartTime_h(),
                trips,
                vehicle,
                settings,
                timeStep_h,
                timeStepsInRun
        );
        this.requiredSOC_kWh = workOutBackwards(run, vehicle, timeStep_h, requiredAtEndOfRun_kWh);
    }

    /**
     * The required state of charge at the end of each of the timesteps from timeAtStart_h on; nothing after the end
     * of the run.
     */
    public double[] getRequiredSOC_kWh(double timeAtStart_h, int timeSteps) {
        double timeAtStartRun_h = timeParameters.getRunStartTime_h();
        int firstTimeStep = (int) Math.round((timeAtStart_h - timeAtStartRun_h) / timeParameters.getTimeStep_h());
        if (firstTimeStep < 0) {
            throw new IllegalArgumentException(String.format(
                    "Hour %s is before the run, which starts at hour %s",
                    timeAtStart_h,
                    timeAtStartRun_h
            ));
        }
        double[] required_kWh = new double[timeSteps];
        for (int i = 0; i < timeSteps && firstTimeStep + i < requiredSOC_kWh.length; i++) {
            required_kWh[i] = requiredSOC_kWh[firstTimeStep + i];
        }
        return required_kWh;
    }

    /**
     * A timestep needs what the next one needs, less what can be charged in that next one, plus a trip that starts
     * there, and at least the target of a departure it belongs to. All of it is energy in the battery, so what a
     * timestep can charge counts after the charging losses.
     */
    private static double[] workOutBackwards(
            J_EVTimeline run,
            J_EVTimeline.Vehicle vehicle,
            double timeStep_h,
            double requiredAtEndOfRun_kWh
    ) {
        boolean[] chargeable = run.getChargeable();
        double[] tripEnergy_kWh = run.getTripEnergy_kWh();
        double[] departureTarget_kWh = run.getDepartureTarget_kWh();
        double[] required_kWh = new double[chargeable.length];
        if (required_kWh.length == 0) {
            return required_kWh;
        }
        int last = required_kWh.length - 1;
        required_kWh[last] = limitToBattery(Math.max(departureTarget_kWh[last], requiredAtEndOfRun_kWh), vehicle);
        double chargeablePerTimeStep_kWh = vehicle.maxPower_kW() * vehicle.chargingEfficiency_r() * timeStep_h;
        for (int i = last - 1; i >= 0; i--) {
            double chargeable_kWh = chargeable[i + 1] ? chargeablePerTimeStep_kWh : 0;
            double carried_kWh = required_kWh[i + 1] - chargeable_kWh + tripEnergy_kWh[i + 1];
            required_kWh[i] = limitToBattery(Math.max(departureTarget_kWh[i], carried_kWh), vehicle);
        }
        return required_kWh;
    }

    // More than the battery holds cannot be required; such a day is short whatever is charged.
    private static double limitToBattery(double stateOfCharge_kWh, J_EVTimeline.Vehicle vehicle) {
        return Math.min(vehicle.storageCapacity_kWh(), Math.max(0, stateOfCharge_kWh));
    }
}
