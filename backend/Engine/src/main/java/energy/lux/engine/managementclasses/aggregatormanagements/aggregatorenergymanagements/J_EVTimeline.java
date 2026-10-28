package energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements;

import energy.lux.engine.energyassets.J_EAEV;
import energy.lux.engine.energyassets.J_EAEV.EVTrip;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The trips of one EV laid out on the timesteps J_ISIE_Aggregator_EMS plans in: when the EV is plugged in, how its
 * state of charge runs if it is not charged, its stays at home and its departures with their targets. It holds no
 * plan of its own; J_EVChargingRequirement works out what the EV requires from a timeline of the whole run, and each
 * day's schedule reads a timeline of its forecast.
 * <p>
 * A timestep counts as plugged in only when the setpoint of the EMS for it is actually carried out. An EMS can decide
 * on a timestep some timesteps before it runs, on the state as it was then: J_ISIE_Aggregator_EMS sets the setpoints
 * of a timestep at the end of the timestep before, for the EVs that are home then. That delay is a setting: it loses
 * the EMS the timesteps right after an EV comes home, and a trip that ends within it is not in the state of charge
 * the EMS read yet. An EV leaves in the first timestep at or after its departure,
 * so the timestep before that is its last at home. A state of charge is the one at the end of its timestep. A trip's
 * energy is taken from its first timestep away on, so during the trip the state of charge is already the one the
 * EV comes home with. Charging is lossless, as in J_EAEV.
 * <p>
 * A departure target can be due a margin of timesteps before the EV leaves, for a state of charge that drifts from
 * the plan; those timesteps then do not count as chargeable for the requirement.
 */
public class J_EVTimeline {

    /**
     * @param setpointDelayTimeSteps how many timesteps before a timestep the EMS decides on it: 1 for an EMS that sets
     *                               the setpoints at the end of the timestep before, 0 for one that reads the state
     *                               and acts within the same timestep
     */
    public record Settings(double minimumDepartureSOC_kWh, int departureMarginTimeSteps, int setpointDelayTimeSteps) {}
    public record Vehicle(double storageCapacity_kWh, double maxPower_kW, double energyConsumption_kWhpkm) {
        // The charging capacity is the vehicle's, the charge point is ignored.
        public static Vehicle of(J_EAEV ev) {
            return new Vehicle(
                    ev.getStorageCapacity_kWh(),
                    ev.getVehicleChargingCapacity_kW(),
                    ev.getEnergyConsumption_kWhpkm()
            );
        }
    }
    public record Stay(int firstTimeStep, int lastChargingTimeStep) {}
    public record DepartureTarget(int lastTimeStep, double target_kWh) {}
    private record TripEnergy(int firstTimeStepAway, double endTime_h, double energy_kWh) {}

    private final double timeAtStart_h;
    private final double timeStep_h;
    private final int timeSteps;
    private final Vehicle vehicle;
    private final Settings settings;

    private final boolean[] pluggedIn;
    // Not in the margin before a departure.
    private final boolean[] outsideDepartureMargin;
    private final double[] departureTarget_kWh;
    private final List<TripEnergy> tripEnergies = new ArrayList<>();
    private final List<Stay> stays = new ArrayList<>();
    private final List<DepartureTarget> departureTargets = new ArrayList<>();

    /**
     * @param trips the trips that end after timeAtStart_h and start before the end of the timeline, in order; the
     *              first may already be underway
     */
    public J_EVTimeline(
            double timeAtStart_h,
            List<EVTrip> trips,
            Vehicle vehicle,
            Settings settings,
            double timeStep_h,
            int timeSteps
    ) {
        this.timeAtStart_h = timeAtStart_h;
        this.timeStep_h = timeStep_h;
        this.timeSteps = timeSteps;
        this.vehicle = vehicle;
        this.settings = settings;
        this.pluggedIn = new boolean[timeSteps];
        Arrays.fill(this.pluggedIn, true);
        this.outsideDepartureMargin = new boolean[timeSteps];
        Arrays.fill(this.outsideDepartureMargin, true);
        this.departureTarget_kWh = new double[timeSteps];

        int firstTimeStepOfStay = 0;
        for (EVTrip trip : trips) {
            firstTimeStepOfStay = addTrip(trip, firstTimeStepOfStay);
        }
        if (firstTimeStepOfStay < timeSteps) {
            stays.add(new Stay(firstTimeStepOfStay, timeSteps - 1));
        }
    }

    public boolean[] getPluggedIn() {
        return pluggedIn.clone();
    }

    /**
     * How the state of charge runs if the EV is not charged, from the timestep that starts at time_h, when it holds
     * currentSOC_kWh, to the end of the timeline. currentSOC_kWh is the state of charge the EMS read when it decided
     * on that timestep, the setpoint delay before time_h. A trip that had ended by then is in it already; every
     * other trip takes its energy from its first timestep away on, or from time_h when it is underway then.
     */
    public double[] getStateOfChargeWithoutCharging_kWh(double time_h, double currentSOC_kWh) {
        int firstTimeStep = (int) Math.round((time_h - timeAtStart_h) / timeStep_h);
        if (firstTimeStep < 0 || firstTimeStep >= timeSteps) {
            throw new IllegalArgumentException(String.format(
                    "Hour %s is outside the timeline, which runs from hour %s to hour %s",
                    time_h,
                    timeAtStart_h,
                    timeAtStart_h + timeSteps * timeStep_h
            ));
        }
        double[] stateOfCharge_kWh = new double[timeSteps - firstTimeStep];
        Arrays.fill(stateOfCharge_kWh, currentSOC_kWh);
        double stateOfChargeReadAt_h = time_h - settings.setpointDelayTimeSteps() * timeStep_h;
        for (TripEnergy trip : tripEnergies) {
            if (trip.endTime_h() <= stateOfChargeReadAt_h) {
                continue;
            }
            for (int i = Math.max(trip.firstTimeStepAway(), firstTimeStep); i < timeSteps; i++) {
                stateOfCharge_kWh[i - firstTimeStep] -= trip.energy_kWh();
            }
        }
        return stateOfCharge_kWh;
    }

    public List<Stay> getStays() {
        return List.copyOf(stays);
    }

    public List<DepartureTarget> getDepartureTargets() {
        return List.copyOf(departureTargets);
    }

    boolean[] getChargeable() {
        boolean[] chargeable = new boolean[timeSteps];
        for (int i = 0; i < timeSteps; i++) {
            chargeable[i] = pluggedIn[i] && outsideDepartureMargin[i];
        }
        return chargeable;
    }

    /**
     * The energy of every trip in the first timestep it is away. A trip that left before the timeline is left out:
     * the requirement starts from the end of it.
     */
    double[] getTripEnergy_kWh() {
        double[] tripEnergy_kWh = new double[timeSteps];
        for (TripEnergy trip : tripEnergies) {
            if (trip.firstTimeStepAway() > 0 && trip.firstTimeStepAway() < timeSteps) {
                tripEnergy_kWh[trip.firstTimeStepAway()] += trip.energy_kWh();
            }
        }
        return tripEnergy_kWh;
    }

    double[] getDepartureTarget_kWh() {
        return departureTarget_kWh.clone();
    }

    /**
     * @return the first timestep of the stay after the trip
     */
    private int addTrip(EVTrip trip, int firstTimeStepOfStay) {
        int lastTimeStepBeforeTrip = lastTimeStepBefore(trip.startTime_h());
        assertLeavesWithinTimeline(trip, lastTimeStepBeforeTrip);
        int firstTimeStepAfterTrip = firstTimeStepAfter(trip.endTime_h());
        unplug(lastTimeStepBeforeTrip + 1, firstTimeStepAfterTrip);
        tripEnergies.add(new TripEnergy(
                lastTimeStepBeforeTrip + 1,
                trip.endTime_h(),
                trip.drivenDistance_km() * vehicle.energyConsumption_kWhpkm()
        ));
        if (lastTimeStepBeforeTrip >= 0) {
            addDeparture(firstTimeStepOfStay, lastTimeStepBeforeTrip, departureTarget_kWh(trip));
        }
        return Math.max(firstTimeStepOfStay, firstTimeStepAfterTrip);
    }

    // A later trip is what the requirement at the end of the timeline is for.
    private void assertLeavesWithinTimeline(EVTrip trip, int lastTimeStepBeforeTrip) {
        if (lastTimeStepBeforeTrip >= timeSteps) {
            throw new IllegalArgumentException(String.format(
                    "The trip at hour %s starts after the timeline, which ends at hour %s",
                    trip.startTime_h(),
                    timeAtStart_h + timeSteps * timeStep_h
            ));
        }
    }

    private void addDeparture(int firstTimeStepOfStay, int lastTimeStepBeforeTrip, double target_kWh) {
        int targetTimeStep = lastTimeStepBeforeTrip - settings.departureMarginTimeSteps();
        for (int i = Math.max(0, targetTimeStep); i <= lastTimeStepBeforeTrip; i++) {
            departureTarget_kWh[i] = Math.max(departureTarget_kWh[i], target_kWh);
            if (i > targetTimeStep) {
                outsideDepartureMargin[i] = false;
            }
        }
        departureTargets.add(new DepartureTarget(lastTimeStepBeforeTrip, target_kWh));
        if (firstTimeStepOfStay <= lastTimeStepBeforeTrip) {
            stays.add(new Stay(firstTimeStepOfStay, targetTimeStep));
        }
    }

    private double departureTarget_kWh(EVTrip trip) {
        double target_kWh = Math.max(trip.energyNeedAtDeparture_kWh(), settings.minimumDepartureSOC_kWh());
        return Math.min(target_kWh, vehicle.storageCapacity_kWh());
    }

    // The EV leaves in the first timestep at or after the departure
    private int lastTimeStepBefore(double departureTime_h) {
        return (int) Math.ceil((departureTime_h - timeAtStart_h) / timeStep_h) - 1;
    }

    // The EV is back in the first timestep at or after the arrival, and the EMS steers it after the setpoint delay.
    private int firstTimeStepAfter(double arrivalTime_h) {
        return (int) Math.ceil((arrivalTime_h - timeAtStart_h) / timeStep_h) + settings.setpointDelayTimeSteps();
    }

    private void unplug(int fromTimeStep, int toTimeStepExclusive) {
        for (int i = Math.max(0, fromTimeStep); i < Math.min(timeSteps, toTimeStepExclusive); i++) {
            pluggedIn[i] = false;
        }
    }
}
