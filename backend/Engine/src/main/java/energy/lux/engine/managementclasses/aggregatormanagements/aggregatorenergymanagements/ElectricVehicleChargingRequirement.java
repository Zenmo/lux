package energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements;

import energy.lux.engine.dataclasses.TimeParameters;
import energy.lux.engine.energyassets.EAElectricVehicle.ElectricVehicleTrip;
import java.util.List;

/**
 * The state of charge an EV requires at the end of every timestep of the run: the least from which charging at full
 * power whenever it is plugged in still meets every later departure target. This represents a minimal target for
 * charging and V2G algorithms should discharge no further than it.
 * It depends only on the trips, the vehicle and the settings, it can be worked out once per EV per RapidRun.
 * It is worked out backwards from the end of the run, where nothing is required.
 */
public class ElectricVehicleChargingRequirement {
    private final TimeParameters timeParameters;
    private final double[] requiredStateOfCharge_kWh;

    public ElectricVehicleChargingRequirement(
            List<ElectricVehicleTrip> trips,
            ElectricVehicleTimeline.Vehicle vehicle,
            ElectricVehicleTimeline.Settings settings,
            TimeParameters timeParameters
    ) {
        this.timeParameters = timeParameters;
        double timeStep_h = timeParameters.getTimeStep_h();
        int timeStepsInRun = (int) Math.round(
                (timeParameters.getRunEndTime_h() - timeParameters.getRunStartTime_h()) / timeStep_h
        );
        ElectricVehicleTimeline run = new ElectricVehicleTimeline(
                timeParameters.getRunStartTime_h(),
                trips,
                vehicle,
                settings,
                timeStep_h,
                timeStepsInRun
        );
        this.requiredStateOfCharge_kWh = workOutBackwards(run, vehicle, timeStep_h);
    }

    /**
     * The required state of charge at the end of each of the timesteps from timeAtStart_h on; nothing after the end
     * of the run.
     */
    public double[] getRequiredStateOfCharge_kWh(double timeAtStart_h, int timeSteps) {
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
        for (int i = 0; i < timeSteps && firstTimeStep + i < requiredStateOfCharge_kWh.length; i++) {
            required_kWh[i] = requiredStateOfCharge_kWh[firstTimeStep + i];
        }
        return required_kWh;
    }

    /**
     * A timestep needs what the next one needs, less what can be charged in that next one, plus a trip that starts
     * there, and at least the target of a departure it belongs to.
     */
    private static double[] workOutBackwards(ElectricVehicleTimeline run, ElectricVehicleTimeline.Vehicle vehicle, double timeStep_h) {
        boolean[] chargeable = run.getChargeable();
        double[] tripEnergy_kWh = run.getTripEnergy_kWh();
        double[] departureTarget_kWh = run.getDepartureTarget_kWh();
        double[] required_kWh = new double[chargeable.length];
        if (required_kWh.length == 0) {
            return required_kWh;
        }
        int last = required_kWh.length - 1;
        required_kWh[last] = limitToBattery(departureTarget_kWh[last], vehicle);
        for (int i = last - 1; i >= 0; i--) {
            double chargeable_kWh = chargeable[i + 1] ? vehicle.maximumPower_kW() * timeStep_h : 0;
            double carried_kWh = required_kWh[i + 1] - chargeable_kWh + tripEnergy_kWh[i + 1];
            required_kWh[i] = limitToBattery(Math.max(departureTarget_kWh[i], carried_kWh), vehicle);
        }
        return required_kWh;
    }

    // More than the battery holds cannot be required; such a day is short whatever is charged.
    private static double limitToBattery(double stateOfCharge_kWh, ElectricVehicleTimeline.Vehicle vehicle) {
        return Math.min(vehicle.storageCapacity_kWh(), Math.max(0, stateOfCharge_kWh));
    }
}
