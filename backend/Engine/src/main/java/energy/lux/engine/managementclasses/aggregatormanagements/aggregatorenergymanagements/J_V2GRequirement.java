package energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements;

import energy.lux.engine.activitytrackers.J_ActivityTrackerTrips.EVTrip;
import java.util.List;

/**
 * The state of charge a V2G EV requires at the end of every timestep of the run, worked out once from all its
 * trips.
 * <p>
 * The requirement depends only on the trips, the vehicle and the V2G settings, not on prices or on what has been
 * scheduled, so it does not have to be worked out again every day. Worked out over the whole run, it covers any
 * chain of short stays, also when it lasts for weeks: some ISIE EVs are hardly ever home. Each day's J_V2GDay
 * then starts its own requirements from the value at the end of its forecast. The work is J_V2GDay's own,
 * stretched over the run, so both agree timestep for timestep.
 */
public class J_V2GRequirement {
    private final double timeAtStartRun_h;
    private final double timeStep_h;
    private final double[] requiredSOC_kWh;

    /**
     * @param trips the trips that end after the start of the run and start before its end, in order
     */
    public J_V2GRequirement(
            double timeAtStartRun_h,
            double timeAtEndRun_h,
            List<EVTrip> trips,
            J_V2GDay.Vehicle vehicle,
            J_V2GDay.Settings settings,
            double timeStep_h
    ) {
        this.timeAtStartRun_h = timeAtStartRun_h;
        this.timeStep_h = timeStep_h;
        int timeStepsInRun = (int) Math.round((timeAtEndRun_h - timeAtStartRun_h) / timeStep_h);
        // Nothing is required after the run.
        J_V2GDay wholeRun = new J_V2GDay(timeAtStartRun_h, trips, 0, vehicle, settings, timeStep_h, timeStepsInRun);
        this.requiredSOC_kWh = wholeRun.getRequiredSOC_kWh();
    }

    /**
     * The state of charge required at the end of the timestep that starts at timeStepStart_h; nothing after the
     * end of the run.
     */
    public double getRequiredSOCAtEndOf_kWh(double timeStepStart_h) {
        int timeStep = (int) Math.round((timeStepStart_h - timeAtStartRun_h) / timeStep_h);
        if (timeStep < 0) {
            throw new IllegalArgumentException(String.format(
                    "Hour %s is before the run, which starts at hour %s",
                    timeStepStart_h,
                    timeAtStartRun_h
            ));
        }
        if (timeStep >= requiredSOC_kWh.length) {
            return 0;
        }
        return requiredSOC_kWh[timeStep];
    }
}
