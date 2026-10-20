package energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements;

import energy.lux.engine.activitytrackers.J_ActivityTrackerTrips.EVTrip;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The day of one EV with V2G as J_ISIE_Aggregator_EMS plans it, in the timesteps of its forecast: when the EV is
 * plugged in, how its state of charge runs if it is not charged, what each stay at home has to charge, and the
 * floor that keeps every departure reachable.
 * <p>
 * A timestep counts as plugged in only when the aggregator's setpoint for it is actually carried out. The
 * aggregator sets the setpoints of a timestep at the end of the timestep before, for the EVs that are home then,
 * so the timestep an EV comes home in is lost to it. An EV leaves in the first timestep at or after its departure,
 * so the timestep before that is its last at home. (The V1G schedule counts both of those timesteps as available,
 * which charging to a full battery hides.) A state of charge is the one at the end of its timestep. A trip's
 * energy is taken from its first timestep away on, so during the trip the state of charge is already the one the
 * EV comes home with. Charging is lossless, as in J_EAEV.
 * <p>
 * The required state of charge of a timestep is the least from which charging at full power in the plugged-in
 * timesteps after it still meets every later departure target. It is worked out backwards from the end of the
 * forecast, starting from what the rest of the run requires there (see J_V2GRequirement, which works that out
 * with this same class over the whole run). So a short stay that cannot charge the next trip makes the stay
 * before it charge more, also when that short stay is days ahead. A target can be required a margin of
 * timesteps before the EV leaves, for a state of charge that drifts from the plan; those timesteps then do not
 * count as chargeable. The floor V2G discharges to is the required state of charge, and never lower than the V2G
 * minimum while the EV is plugged in.
 */
public class J_V2GDay {
    /**
     * What a stay at home has to charge: in its timesteps from firstTimeStep up to and including requiredTimeStep,
     * so that the state of charge at the end of requiredTimeStep is at least requiredSOC_kWh. requiredTimeStep is
     * before firstTimeStep when the stay is shorter than the margin, and there is nothing to charge in.
     */
    public record StayRequirement(int firstTimeStep, int requiredTimeStep, double requiredSOC_kWh) {}

    /**
     * A departure within the forecast: the last timestep the EV is plugged in before it leaves, and its target.
     */
    public record DepartureTarget(int lastTimeStep, double target_kWh) {}

    public record Vehicle(
            double currentSOC_kWh,
            double storageCapacity_kWh,
            double maxPower_kW,
            double energyConsumption_kWhpkm
    ) {}

    /**
     * @param minimumSOC_kWh          the state of charge V2G never discharges below while plugged in
     * @param minimumDepartureSOC_kWh the least an EV leaves with, also when its trip needs less
     */
    public record Settings(double minimumSOC_kWh, double minimumDepartureSOC_kWh, int departureMarginTimeSteps) {}

    /**
     * A stay whose required state of charge is due at requiredTimeStep; it is looked up once the requirements
     * are worked out.
     */
    private record Stay(int firstTimeStep, int requiredTimeStep) {}

    private final double timeAtStartForecast_h;
    private final double timeStep_h;
    private final int timeSteps;
    private final Vehicle vehicle;
    private final Settings settings;

    private final boolean[] pluggedIn;
    // Plugged in and not in the margin before a departure: what the requirements may count on charging in.
    private final boolean[] chargeableForRequirement;
    private final double[] stateOfChargeWithoutCharging_kWh;
    // The energy of a trip, in the first timestep it is away.
    private final double[] tripEnergy_kWh;
    private final double[] departureTarget_kWh;
    private final double[] requiredSOC_kWh;
    private final List<Stay> stays = new ArrayList<>();
    private final List<DepartureTarget> departureTargets = new ArrayList<>();

    /**
     * @param trips                       the trips that end after the start of the forecast and start before its
     *                                    end, in order; the first may already be underway
     * @param requiredAtEndOfForecast_kWh what the rest of the run requires at the end of the forecast
     */
    public J_V2GDay(
            double timeAtStartForecast_h,
            List<EVTrip> trips,
            double requiredAtEndOfForecast_kWh,
            Vehicle vehicle,
            Settings settings,
            double timeStep_h,
            int timeSteps
    ) {
        this.timeAtStartForecast_h = timeAtStartForecast_h;
        this.timeStep_h = timeStep_h;
        this.timeSteps = timeSteps;
        this.vehicle = vehicle;
        this.settings = settings;
        this.pluggedIn = new boolean[timeSteps];
        Arrays.fill(this.pluggedIn, true);
        this.chargeableForRequirement = new boolean[timeSteps];
        Arrays.fill(this.chargeableForRequirement, true);
        this.stateOfChargeWithoutCharging_kWh = new double[timeSteps];
        Arrays.fill(this.stateOfChargeWithoutCharging_kWh, vehicle.currentSOC_kWh());
        this.tripEnergy_kWh = new double[timeSteps];
        this.departureTarget_kWh = new double[timeSteps];
        this.requiredSOC_kWh = new double[timeSteps];

        int firstTimeStepOfStay = 0;
        for (EVTrip trip : trips) {
            firstTimeStepOfStay = addTrip(trip, firstTimeStepOfStay);
        }
        addStayPastTheForecast(firstTimeStepOfStay);
        workOutRequiredSOC(requiredAtEndOfForecast_kWh);
    }

    public boolean[] getPluggedIn() {
        return pluggedIn.clone();
    }

    public double[] getStateOfChargeWithoutCharging_kWh() {
        return stateOfChargeWithoutCharging_kWh.clone();
    }

    public double[] getRequiredSOC_kWh() {
        return requiredSOC_kWh.clone();
    }

    public List<StayRequirement> getStayRequirements() {
        return stays.stream()
                .map(stay -> new StayRequirement(
                        stay.firstTimeStep(),
                        stay.requiredTimeStep(),
                        requiredSOC_kWh[Math.max(0, stay.requiredTimeStep())]
                ))
                .toList();
    }

    public List<DepartureTarget> getDepartureTargets() {
        return List.copyOf(departureTargets);
    }

    /**
     * The floor for the state of charge after the obligation pass: the required state of charge, and the V2G
     * minimum while plugged in. Where the obligation pass could not reach that, because the EV came home emptier
     * than the minimum or a trip asks more than the time before it can charge, the floor follows the state of
     * charge instead: V2G may not discharge there, and does not have to charge.
     */
    public double[] getFloorAfter(double[] stateOfChargeAfterObligation_kWh) {
        double[] floor_kWh = new double[timeSteps];
        for (int i = 0; i < timeSteps; i++) {
            double wanted_kWh = pluggedIn[i] ? Math.max(settings.minimumSOC_kWh(), requiredSOC_kWh[i]) : requiredSOC_kWh[i];
            floor_kWh[i] = Math.max(0, Math.min(wanted_kWh, stateOfChargeAfterObligation_kWh[i]));
        }
        return floor_kWh;
    }

    /**
     * @return the first timestep of the stay after the trip
     */
    private int addTrip(EVTrip trip, int firstTimeStepOfStay) {
        int lastTimeStepBeforeTrip = lastTimeStepBefore(trip.startTime_h());
        assertLeavesWithinForecast(trip, lastTimeStepBeforeTrip);
        int firstTimeStepAfterTrip = firstTimeStepAfter(trip.endTime_h());
        unplug(lastTimeStepBeforeTrip + 1, firstTimeStepAfterTrip);
        subtractTripEnergy(lastTimeStepBeforeTrip + 1, trip.drivenDistance_km() * vehicle.energyConsumption_kWhpkm());
        if (lastTimeStepBeforeTrip >= 0) {
            addDeparture(firstTimeStepOfStay, lastTimeStepBeforeTrip, departureTarget_kWh(trip));
        }
        return Math.max(firstTimeStepOfStay, firstTimeStepAfterTrip);
    }

    // A later trip is what requiredAtEndOfForecast_kWh is for.
    private void assertLeavesWithinForecast(EVTrip trip, int lastTimeStepBeforeTrip) {
        if (lastTimeStepBeforeTrip >= timeSteps) {
            throw new IllegalArgumentException(String.format(
                    "The trip at hour %s starts after the forecast, which ends at hour %s",
                    trip.startTime_h(),
                    timeAtStartForecast_h + timeSteps * timeStep_h
            ));
        }
    }

    private void addDeparture(int firstTimeStepOfStay, int lastTimeStepBeforeTrip, double target_kWh) {
        int targetTimeStep = lastTimeStepBeforeTrip - settings.departureMarginTimeSteps();
        for (int i = Math.max(0, targetTimeStep); i <= lastTimeStepBeforeTrip; i++) {
            departureTarget_kWh[i] = Math.max(departureTarget_kWh[i], target_kWh);
            if (i > targetTimeStep) {
                chargeableForRequirement[i] = false;
            }
        }
        departureTargets.add(new DepartureTarget(lastTimeStepBeforeTrip, target_kWh));
        if (firstTimeStepOfStay <= lastTimeStepBeforeTrip) {
            stays.add(new Stay(firstTimeStepOfStay, targetTimeStep));
        }
    }

    // The stay after the last trip of the forecast has what the rest of the run requires due at its end.
    private void addStayPastTheForecast(int firstTimeStepOfStay) {
        if (firstTimeStepOfStay < timeSteps) {
            stays.add(new Stay(firstTimeStepOfStay, timeSteps - 1));
        }
    }

    /**
     * Backwards from the end of the forecast: a timestep needs what the next one needs, less what can be charged
     * in that next one, plus a trip that starts there, and at least the target of a departure it belongs to.
     */
    private void workOutRequiredSOC(double requiredAtEndOfForecast_kWh) {
        int last = timeSteps - 1;
        requiredSOC_kWh[last] = limitToBattery(Math.max(departureTarget_kWh[last], requiredAtEndOfForecast_kWh));
        for (int i = last - 1; i >= 0; i--) {
            double chargeable_kWh = chargeableForRequirement[i + 1] && pluggedIn[i + 1]
                    ? vehicle.maxPower_kW() * timeStep_h
                    : 0;
            double carried_kWh = requiredSOC_kWh[i + 1] - chargeable_kWh + tripEnergy_kWh[i + 1];
            requiredSOC_kWh[i] = limitToBattery(Math.max(departureTarget_kWh[i], carried_kWh));
        }
    }

    // More than the battery holds cannot be required; such a day is short whatever is charged.
    private double limitToBattery(double stateOfCharge_kWh) {
        return Math.min(vehicle.storageCapacity_kWh(), Math.max(0, stateOfCharge_kWh));
    }

    private double departureTarget_kWh(EVTrip trip) {
        double target_kWh = Math.max(trip.energyNeedAtDeparture_kWh(), settings.minimumDepartureSOC_kWh());
        return Math.min(target_kWh, vehicle.storageCapacity_kWh());
    }

    // The EV leaves in the first timestep at or after the departure; the one before is its last at home.
    private int lastTimeStepBefore(double departureTime_h) {
        return (int) Math.ceil((departureTime_h - timeAtStartForecast_h) / timeStep_h) - 1;
    }

    // The EV is back in the first timestep at or after the arrival, which the aggregator has no setpoint for yet.
    private int firstTimeStepAfter(double arrivalTime_h) {
        return (int) Math.ceil((arrivalTime_h - timeAtStartForecast_h) / timeStep_h) + 1;
    }

    private void unplug(int fromTimeStep, int toTimeStepExclusive) {
        for (int i = Math.max(0, fromTimeStep); i < Math.min(timeSteps, toTimeStepExclusive); i++) {
            pluggedIn[i] = false;
        }
    }

    private void subtractTripEnergy(int fromTimeStep, double energy_kWh) {
        int firstTimeStepAway = Math.max(0, fromTimeStep);
        if (firstTimeStepAway >= timeSteps) {
            return;
        }
        // A trip underway at the start is already in the state of charge the requirements start from.
        if (fromTimeStep > 0) {
            tripEnergy_kWh[firstTimeStepAway] += energy_kWh;
        }
        for (int i = firstTimeStepAway; i < timeSteps; i++) {
            stateOfChargeWithoutCharging_kWh[i] -= energy_kWh;
        }
    }
}
