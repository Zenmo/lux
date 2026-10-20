package energy.lux.engine.activitytrackers;
import static com.anylogic.engine.Utilities.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.*;
import energy.lux.engine.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.I_ChargePointRegistration;
import java.util.*;
import org.apache.commons.lang3.tuple.Triple;

/**
 * Drives a vehicle through its trips and tells the charge point when the vehicle needs charge.
 * <p>
 * Trips run on one timeline: hours since the start of the simulation, the clock of J_TimeVariables. A week of
 * trips, in hours since Monday 00:00, repeats over the run from the Monday on or before 1 January; trips that do
 * not repeat, such as a year of charging sessions from an ESDL, are used as they are. tripRecords keeps the source
 * either way, and eventIndex counts trips on the timeline, not records.
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public class J_ActivityTrackerTrips extends J_ActivityTracker {
    private static final double hoursPerDay = 24;
    private static final double hoursPerWeek = 7 * hoursPerDay;

    private J_TimeParameters timeParameters;
    private List<TripRecord> tripRecords = new ArrayList<>();
    // True: tripRecords is one week, repeated over the run. False: tripRecords are the trips of the run.
    private boolean repeatsWeekly = true;
    private Integer CSVRowIndex = null;
    private I_Vehicle vehicle;
    private J_ActivityTrackerTrips originalTripTracker;
    private double nextEventStartTime_h;
    private double idleTimeToNextTrip_h;
    private double tripDistance_km;
    private double distanceScaling_fr = 1.0;
    private double currentTripTimesteps_n;
    // Stored variables
    private double nextEventStartTimeStored_h;
    private double idleTimeToNextTripStored_h;

    /**
     * Empty constructor for serialization
     */
    public J_ActivityTrackerTrips() {
    }

    /**
     * Default constructor using CSV trip input file
     */
    public J_ActivityTrackerTrips(
            TextFile tripsCSV,
            int CSVRowIndex,
            I_Vehicle vehicle,
            I_ChargePointRegistration chargePointRegistration,
            J_TimeParameters timeParameters,
            J_TimeVariables timeVariables
    ) {
        this.timeParameters = timeParameters;
        this.CSVRowIndex = CSVRowIndex;
        this.vehicle = vehicle;

        tripsCSV.close();
        tripsCSV.canReadMore();
        // Skips first line
        tripsCSV.readLine();
        while (roundToInt(tripsCSV.readDouble()) != CSVRowIndex && tripsCSV.canReadMore()) {
            // Skip until rowIndex
            // found
            tripsCSV.readLine();
        }
        int currentLineNb = tripsCSV.getLineNumber();
        int nbActivities = tripsCSV.readInt();

        for (int i = 0; i < nbActivities; i++) {
            this.tripRecords.add(
                    new TripRecord(tripsCSV.readDouble() / 60.0, tripsCSV.readDouble() / 60.0, tripsCSV.readDouble())
            );
        }
        // 'forward' to next activity
        setStartIndex(timeVariables, chargePointRegistration);
    }

    /**
     * Constructor using defined trips from company dashboard as input
     */
    public J_ActivityTrackerTrips(
            List<TripRecord> tripRecords,
            I_Vehicle vehicle,
            I_ChargePointRegistration chargePointRegistration,
            J_TimeParameters timeParameters,
            J_TimeVariables timeVariables
    ) {
        this.timeParameters = timeParameters;
        this.vehicle = vehicle;
        this.tripRecords.addAll(tripRecords);
        // 'forward' to next activity
        setStartIndex(timeVariables, chargePointRegistration);
    }

    /**
     * Trips that do not repeat, in hours since the start of the simulation, such as the charging sessions of an ESDL
     * file. The vehicle and the starting position are filled in when the tracker is connected to a grid connection,
     * because neither is known while the trips are being read.
     */
    public J_ActivityTrackerTrips(J_TimeParameters timeParameters, List<TripRecord> tripRecords) {
        this.timeParameters = timeParameters;
        this.repeatsWeekly = false;
        this.tripRecords.addAll(tripRecords);
        this.tripRecords.sort(Comparator.comparingDouble(TripRecord::startTime_h));
    }

    public void setDistanceScaling_fr(double distanceScaling_fr) {
        this.distanceScaling_fr = distanceScaling_fr;
    }

    public void setAnnualDistance_km(double desiredAnnualDistance_km) {
        // Scale trips to come to a certain total annual
        // distance
        // traveled. This can lead to unfeasibly long trips for EVs!!
        double currentAnnualDistance_km = getAnnualDistance_km();
        double scalingFactor_f = desiredAnnualDistance_km / currentAnnualDistance_km;

        ListIterator<TripRecord> iterator = tripRecords.listIterator();
        while (iterator.hasNext()) {
            TripRecord record = iterator.next();
            iterator.set(
                    new TripRecord(record.startTime_h(), record.endTime_h(), record.distance_km() * scalingFactor_f)
            );
        }
    }

    public double getNextEventStartTime_h() {
        return nextEventStartTime_h;
    }

    /**
     * The trips that start within 24 hours from timeAtStartForecast_h, as start time, end time (both relative to
     * timeAtStartForecast_h) and the distance the vehicle will drive (so scaled). Empty while the vehicle is on a trip
     * that started before then.
     */
    public List<Triple<Double, Double, Double>> getTripsNext24Hours(double timeAtStartForecast_h) {
        List<Triple<Double, Double, Double>> upcomingTrips = new ArrayList<>();

        if (hasNoTripLeft() || startTime_h(eventIndex) < timeAtStartForecast_h) {
            // The vehicle is away, the schedule for it is made without trips.
            return upcomingTrips;
        }

        double cutoffTime_h = timeAtStartForecast_h + hoursPerDay;
        for (int trip = eventIndex; trip < numberOfTrips() && startTime_h(trip) <= cutoffTime_h; trip++) {
            upcomingTrips.add(Triple.of(
                    startTime_h(trip) - timeAtStartForecast_h,
                    endTime_h(trip) - timeAtStartForecast_h,
                    distanceScaling_fr * distance_km(trip)
            ));
        }
        return upcomingTrips;
    }

    /**
     * The hour of the day at which the trip the vehicle is on right now ends, assuming no trip lasts longer than a
     * day.
     */
    public double getEndTimeOfCurrentTripHourOfDay_h() {
        if (hasNoTripLeft()) {
            return 0.0;
        }
        return endTime_h(eventIndex) % hoursPerDay;
    }

    public double getDistanceScaling_fr() {
        return this.distanceScaling_fr;
    }

    public double getAnnualDistance_km() {
        double totalDistance_km = tripRecords.stream().mapToDouble(TripRecord::distance_km).sum();
        // A week of trips counts for 52 weeks.
        return repeatsWeekly ? 52 * totalDistance_km : totalDistance_km;
    }

    @Override
    public void storeStatesAndReset() {
        eventIndexStored = eventIndex;
        nextEventStartTimeStored_h = nextEventStartTime_h;
        idleTimeToNextTripStored_h = idleTimeToNextTrip_h;
        idleTimeToNextTrip_h = 0;
        // Don't forget to call setStartIndex !
    }

    @Override
    public void restoreStates() {
        eventIndex = eventIndexStored;
        nextEventStartTime_h = nextEventStartTimeStored_h;
        idleTimeToNextTrip_h = idleTimeToNextTripStored_h;
        // Update upcoming trip distance
        tripDistance_km = hasNoTripLeft() ? 0 : distanceScaling_fr * distance_km(eventIndex);
    }

    @Override
    public String toString() {
        String outputString = "J_ActivityTrackerTrips: \n";
        outputString += "Based on "
                + (CSVRowIndex != null ? "CSV data with row index: " + CSVRowIndex : "Custom input")
                + "\n";
        outputString += "Distance Scaling = " + this.distanceScaling_fr + " ";
        return outputString;
    }

    /*
     * Main method that is called every timestep. The function checks if a trip is starting this timestep. If so, it
     * calls startTrip on the vehicle. It also immediately checks in the trip ends in that same timestep. If the
     * vehicle is already on a trip it progresses the trip to check if the trip ends this timestep. If so, it also
     * checks if a new trip is starting in that same timestep.
     */
    public void manageActivities(J_TimeVariables timeVariables, I_ChargePointRegistration chargePointRegistration) {
        if (hasNoTripLeft()) {
            return;
        }

        double time_h = timeVariables.getT_h();
        double previousTime_h = time_h - timeParameters.getTimeStep_h();

        if (vehicle.getAvailability()) {
            // at start of timestep! check for multiple 'events' in timestep!
            if (startsInThisTimestep(eventIndex, time_h, previousTime_h)) {
                beginTrip(timeVariables, chargePointRegistration);
                if (endsInThisTimestep(eventIndex, time_h, previousTime_h)) {
                    finishTrip(timeVariables, chargePointRegistration);
                }
            }
        } else {
            if (vehicle instanceof J_EAFuelVehicle fuelVehicle) {
                fuelVehicle.progressTrip(tripDistance_km / currentTripTimesteps_n);
            }
            if (endsInThisTimestep(eventIndex, time_h, previousTime_h)) {
                finishTrip(timeVariables, chargePointRegistration);
                if (!hasNoTripLeft() && startsInThisTimestep(eventIndex, time_h, previousTime_h)) {
                    beginTrip(timeVariables, chargePointRegistration);
                }
            }
        }
    }

    /*
     * This method 'Forwards' to the activity at time in timeVariables It also immediately calls prepareNextActivity
     */
    public void setStartIndex(J_TimeVariables timeVariables, I_ChargePointRegistration chargePointRegistration) {
        // A trip that is already underway is skipped, it is not executed.
        eventIndex = findFirstTripStartingAtOrAfter(timeVariables.getT_h());
        prepareNextActivity(timeVariables, chargePointRegistration);
    }

    /**
     * Starts the trips over at the time in timeVariables, for when the clock jumps back instead of stepping. A
     * vehicle that is away ends its trip first, so an EV still pays for it.
     */
    public void restartAt(J_TimeVariables timeVariables, I_ChargePointRegistration chargePointRegistration) {
        if (!vehicle.getAvailability()) {
            vehicle.endTrip(tripDistance_km);
        } else if (vehicle instanceof J_EAEV ev && chargePointRegistration.isRegistered(ev)) {
            // setStartIndex registers it again.
            chargePointRegistration.deregisterChargingRequest(ev);
        }
        setStartIndex(timeVariables, chargePointRegistration);
    }

    /*
     * This method is called after the previous trip ended. It calculates the time to and distance of the coming
     * trip. If the vehicle is an EV it also calculates the charging need, including possible future trips. The
     * function passes this information to the EV and registers the charging request at the chargepoint.
     */
    public void prepareNextActivity(J_TimeVariables timeVariables, I_ChargePointRegistration chargePointRegistration) {
        double time_h = timeVariables.getT_h();
        if (hasNoTripLeft()) {
            // The vehicle has driven its last trip and stays available from here on.
            nextEventStartTime_h = timeParameters.getRunEndTime_h();
            idleTimeToNextTrip_h = max(0, nextEventStartTime_h - time_h);
            tripDistance_km = 0;
            // Still registered, unlike the ISIE source, where the EV then never charged again. With no next trip
            // there is no need and no buffer for one, so demand-driven charging managements see nothing to do.
            if (vehicle instanceof J_EAEV ev) {
                ev.setEnergyNeedForNextTrip_kWh(0);
                chargePointRegistration.registerChargingRequest(ev);
            }
            return;
        }

        nextEventStartTime_h = startTime_h(eventIndex);
        idleTimeToNextTrip_h = max(0, nextEventStartTime_h - time_h);
        // Update upcoming trip distance
        tripDistance_km = distanceScaling_fr * distance_km(eventIndex);

        if (vehicle instanceof J_EAEV ev) {
            double tripEnergy_kWh = ev.getEnergyConsumption_kWhpkm() * tripDistance_km;
            if (idleTimeToNextTrip_h > 0
                    && (tripEnergy_kWh - ev.getCurrentSOC_kWh()) > idleTimeToNextTrip_h * ev.getVehicleChargingCapacity_kW()) {
                traceln(
                        "TripTracker reports: charging need for next trip is not feasible! Time till next trip: %s hours, chargeNeed_kWh: %s",
                        roundToDecimal(idleTimeToNextTrip_h, 2),
                        roundToDecimal(tripEnergy_kWh - ev.getCurrentSOC_kWh(), 2)
                );
            }

            ev.setEnergyNeedForNextTrip_kWh(calculateEnergyNeed_kWh(ev, eventIndex));
            // Register EV at the chargepoint
            chargePointRegistration.registerChargingRequest(ev);
        }
    }

    /**
     * The trips that start at or after from_h and before to_h, in hours since the start of the simulation, as
     * this EV drives them. A schedule made ahead of time plans with the same energy need that the EV gets when it
     * leaves.
     */
    public List<EVTrip> getEVTripsStartingBetween(double from_h, double to_h) {
        J_EAEV ev = getElectricVehicle();
        List<EVTrip> evTrips = new ArrayList<>();
        for (int trip = findFirstTripStartingAtOrAfter(from_h); trip < numberOfTrips() && startTime_h(trip) < to_h; trip++) {
            evTrips.add(createEVTrip(ev, trip));
        }
        return evTrips;
    }

    /**
     * The first trip that starts at or after time_h, as this EV drives it; empty when the vehicle has no trip
     * left. A schedule that ends while the vehicle is still at home uses it to know what the time after its end
     * has to charge.
     */
    public Optional<EVTrip> getFirstEVTripAtOrAfter(double time_h) {
        int trip = findFirstTripStartingAtOrAfter(time_h);
        if (trip >= numberOfTrips()) {
            return Optional.empty();
        }
        return Optional.of(createEVTrip(getElectricVehicle(), trip));
    }

    // Setters
    public void setVehicle(I_Vehicle vehicle) {
        this.vehicle = vehicle;
    }

    /**
     * The tracker this one replaced, or null when this tracker is not a custom one. Set by the trip configurator
     * and read by its reset: a custom tracker that replaces another custom one inherits that one's original, so
     * the link is never more than one deep and reset always returns to the CSV-derived tracker.
     */
    public void setOriginalTripTracker(J_ActivityTrackerTrips originalTripTracker) {
        this.originalTripTracker = originalTripTracker;
    }

    public J_ActivityTrackerTrips getOriginalTripTracker() {
        return this.originalTripTracker;
    }

    /**
     * The trips as they were given: one week in hours since Monday 00:00, or the trips of the run.
     */
    public List<TripRecord> getTripRecords() {
        return this.tripRecords;
    }

    /**
     * The trips that start between t1_h and t2_h or are underway at t1_h, in hours since the start of the simulation.
     * Distances are not scaled.
     */
    public List<TripRecord> getTripsActiveBetween_h(double t1_h, double t2_h) {
        List<TripRecord> matchingTrips = new ArrayList<>();
        if (t2_h <= t1_h) {
            return matchingTrips;
        }

        int firstStartingTrip = findFirstTripStartingAtOrAfter(t1_h);
        // Trips do not overlap, so only the trip before can still be underway at t1_h.
        if (firstStartingTrip > 0 && endTime_h(firstStartingTrip - 1) > t1_h) {
            matchingTrips.add(tripOnTimeline(firstStartingTrip - 1));
        }
        for (int trip = firstStartingTrip; trip < numberOfTrips() && startTime_h(trip) < t2_h; trip++) {
            matchingTrips.add(tripOnTimeline(trip));
        }
        return matchingTrips;
    }

    // Getters
    public I_Vehicle getVehicle() {
        return this.vehicle;
    }

    private int numberOfTrips() {
        if (!repeatsWeekly) {
            return tripRecords.size();
        }
        int numberOfWeeks = (int) ceil((timeParameters.getRunEndTime_h() - firstWeekStart_h()) / hoursPerWeek);
        return numberOfWeeks * tripRecords.size();
    }

    // 1 January is rarely a Monday, so the first week starts before the simulation does. Its trips before hour 0
    // simply never come up.
    private double firstWeekStart_h() {
        return -timeParameters.getHoursSinceMondayAt1jan_h();
    }

    private TripRecord sourceRecord(int trip) {
        return tripRecords.get(repeatsWeekly ? trip % tripRecords.size() : trip);
    }

    private double weekStart_h(int trip) {
        return repeatsWeekly ? firstWeekStart_h() + hoursPerWeek * (trip / tripRecords.size()) : 0;
    }

    private double startTime_h(int trip) {
        return weekStart_h(trip) + sourceRecord(trip).startTime_h();
    }

    private double endTime_h(int trip) {
        TripRecord record = sourceRecord(trip);
        double endTime_h = record.endTime_h();
        if (repeatsWeekly && endTime_h < record.startTime_h()) {
            // A trip over Sunday midnight ends in the next week.
            endTime_h += hoursPerWeek;
        }
        return weekStart_h(trip) + endTime_h;
    }

    private double distance_km(int trip) {
        return sourceRecord(trip).distance_km();
    }

    private TripRecord tripOnTimeline(int trip) {
        return new TripRecord(startTime_h(trip), endTime_h(trip), distance_km(trip));
    }

    private EVTrip createEVTrip(J_EAEV ev, int trip) {
        return new EVTrip(
                startTime_h(trip),
                endTime_h(trip),
                distanceScaling_fr * distance_km(trip),
                calculateEnergyNeed_kWh(ev, trip)
        );
    }

    private J_EAEV getElectricVehicle() {
        if (vehicle instanceof J_EAEV ev) {
            return ev;
        }
        throw new IllegalStateException(
                "Only an EV has an energy need for its trips; this tracker drives "
                + (vehicle == null ? "no vehicle" : vehicle.getClass().getSimpleName())
        );
    }

    /**
     * The energy an EV needs in its battery when it leaves for this trip: the trip itself, what the trip after it
     * needs beyond what the time in between can charge at full power, and a buffer of 10 kWh, at most the whole
     * battery. The buffer is fixed, not scaled with the vehicle.
     */
    private double calculateEnergyNeed_kWh(J_EAEV ev, int trip) {
        double tripDistance_km = distanceScaling_fr * distance_km(trip);
        double energyNeed_kWh = ev.getEnergyConsumption_kWhpkm() * tripDistance_km;

        double endTime_h = endTime_h(trip);
        double followingTripDistance_km = 0;
        double followingTripStartTime_h = endTime_h;
        if (trip + 1 < numberOfTrips()) {
            followingTripDistance_km = distanceScaling_fr * distance_km(trip + 1);
            followingTripStartTime_h = startTime_h(trip + 1);
        }
        double additionalChargingNeededForNextTrip_kWh = max(
                0,
                followingTripDistance_km * ev.getEnergyConsumption_kWhpkm()
                - (followingTripStartTime_h - endTime_h) * ev.getVehicleChargingCapacity_kW()
        );

        energyNeed_kWh += additionalChargingNeededForNextTrip_kWh;
        return min(energyNeed_kWh + 10, ev.getStorageCapacity_kWh());
    }

    private boolean hasNoTripLeft() {
        return eventIndex >= numberOfTrips();
    }

    private boolean startsInThisTimestep(int trip, double time_h, double previousTime_h) {
        double startTime_h = startTime_h(trip);
        return time_h >= startTime_h && previousTime_h < startTime_h;
    }

    private boolean endsInThisTimestep(int trip, double time_h, double previousTime_h) {
        double endTime_h = endTime_h(trip);
        return time_h >= endTime_h && previousTime_h < endTime_h;
    }

    private void beginTrip(J_TimeVariables timeVariables, I_ChargePointRegistration chargePointRegistration) {
        currentTripTimesteps_n = max(
                1,
                roundToInt((endTime_h(eventIndex) - startTime_h(eventIndex)) / timeParameters.getTimeStep_h())
        );

        vehicle.startTrip(timeVariables);
        if (vehicle instanceof J_EAEV EV) {
            chargePointRegistration.deregisterChargingRequest(EV);
        }
    }

    private void finishTrip(J_TimeVariables timeVariables, I_ChargePointRegistration chargePointRegistration) {
        vehicle.endTrip(tripDistance_km);
        eventIndex++;
        prepareNextActivity(timeVariables, chargePointRegistration);
    }

    // Binary search rather than a scan: a year of trips is a long list to walk, and this runs on every rapid run
    // reset.
    private int findFirstTripStartingAtOrAfter(double time_h) {
        int low = 0;
        int high = numberOfTrips();
        while (low < high) {
            int middle = (low + high) >>> 1;
            if (startTime_h(middle) < time_h) {
                low = middle + 1;
            } else {
                high = middle;
            }
        }
        return low;
    }

    /**
     * A trip as it is given, without anything of the vehicle that drives it: the distance is not scaled.
     */
    public static record TripRecord(double startTime_h, double endTime_h, double distance_km) {}

    /**
     * A trip as one EV drives it, in hours since the start of the simulation. Unlike a TripRecord it carries the
     * vehicle: the distance has distanceScaling_fr applied, and the energy need follows from the EV's consumption,
     * charging power and battery.
     */
    public static record EVTrip(
            double startTime_h,
            double endTime_h,
            double drivenDistance_km,
            double energyNeedAtDeparture_kWh
    ) {}
}
