package energy.lux.engine.activitytrackers;
import static com.anylogic.engine.Utilities.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.fasterxml.jackson.annotation.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.I_ChargePointRegistration;
import java.util.*;

import lombok.Getter;
import lombok.Setter;
import org.apache.commons.lang3.tuple.Triple;

/**
 * The trips of one vehicle, and how far the vehicle has come through them. The methods that drive the vehicle through
 * its trips, and tell the charge point when an EV needs charge, take the vehicle as an argument: the tracker holds what
 * the trips are, the vehicle what it makes of them.
 * Trips run on one timeline: hours since the start of the simulation, the clock of J_TimeVariables. A week of
 * trips, in hours since Monday 00:00, repeats over the run from the Monday on or before 1 January; trips that do
 * not repeat, such as a year of charging sessions from an ESDL, are used as they are. tripRecords keeps the source
 * either way, and eventIndex counts trips on the timeline, not records.
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public class J_ActivityTrackerTrips extends J_ActivityTracker {
    private static final double HOURS_PER_DAY = 24;
    private static final double HOURS_PER_WEEK = 7 * HOURS_PER_DAY;
    private static final double WEEKS_PER_YEAR = 8760.0 / HOURS_PER_WEEK;

    private final J_TimeParameters timeParameters;
    @Getter
    private final List<TripRecord> tripRecords = new ArrayList<>();
    // Counts the trips that start before the run ends. Derived from the trips and the run by the main constructor,
    // so it is not saved: a restored tracker counts again, also from a save made before this field existed.
    @JsonIgnore
    private final int numberOfTrips;
    // True: tripRecords is one week, repeated over the run. False: tripRecords are the trips of the entire run.
    private final boolean repeatsWeekly;
    private final Integer CSVRowIndex;
    @Setter @Getter
    private J_ActivityTrackerTrips originalTripTracker;
    @Getter
    private double nextEventStartTime_h;
    private double idleTimeToNextTrip_h;
    private double tripDistance_km;
    @Getter @Setter
    private double distanceScaling_fr = 1.0;
    private double currentTripTimesteps_n;
    // Stored variables
    private double nextEventStartTimeStored_h;
    private double idleTimeToNextTripStored_h;

    // Creator for deserialisation. (needed because of final fields!)
    @JsonCreator
    private J_ActivityTrackerTrips(
            @JsonProperty("timeParameters") J_TimeParameters timeParameters,
            @JsonProperty("tripRecords") List<TripRecord> tripRecords,
            @JsonProperty("repeatsWeekly") boolean repeatsWeekly,
            @JsonProperty("CSVRowIndex") Integer CSVRowIndex
    ) {
        this.timeParameters = timeParameters;
        this.repeatsWeekly = repeatsWeekly;
        this.CSVRowIndex = CSVRowIndex;
        this.tripRecords.addAll(tripRecords);
        if (!repeatsWeekly) {
            this.tripRecords.sort(Comparator.comparingDouble(TripRecord::startTime_h));
        }
        this.numberOfTrips = countTripsInRun();
    }

    /**
     * Default constructor using CSV trip input file
     */
    public J_ActivityTrackerTrips(
            TextFile tripsCSV,
            int CSVRowIndex,
            J_TimeParameters timeParameters,
            J_TimeVariables timeVariables
    ) {
        this(timeParameters, readWeekFromCsv(tripsCSV, CSVRowIndex), true, CSVRowIndex);
        setStartIndexBeforeAnyVehicle(timeVariables);
    }

    /**
     * Constructor using defined trips from company dashboard as input
     */
    public J_ActivityTrackerTrips(
            List<TripRecord> tripRecords,
            J_TimeParameters timeParameters,
            J_TimeVariables timeVariables
    ) {
        this(timeParameters, tripRecords, true, null);
        setStartIndexBeforeAnyVehicle(timeVariables);
    }

    /**
     * Trips that do not repeat, in hours since the start of the simulation, such as the charging sessions of an ESDL
     * file. The starting position is filled in when the tracker is connected to a grid connection, because it is not
     * known while the trips are being read.
     */
    public J_ActivityTrackerTrips(J_TimeParameters timeParameters, List<TripRecord> tripRecords) {
        this(timeParameters, tripRecords, false, null);
    }

    // The week of trips in row CSVRowIndex of the trip CSV, in hours since Monday 00:00.
    private static List<TripRecord> readWeekFromCsv(TextFile tripsCSV, int CSVRowIndex) {
        tripsCSV.close();
        tripsCSV.canReadMore();
        // Skips first line
        tripsCSV.readLine();
        while (roundToInt(tripsCSV.readDouble()) != CSVRowIndex && tripsCSV.canReadMore()) {
            // Skip until rowIndex found
            tripsCSV.readLine();
        }
        int nbActivities = tripsCSV.readInt();

        List<TripRecord> week = new ArrayList<>();
        for (int i = 0; i < nbActivities; i++) {
            week.add(new TripRecord(tripsCSV.readDouble() / 60.0, tripsCSV.readDouble() / 60.0, tripsCSV.readDouble()));
        }
        return week;
    }

    /**
    * Scale trips to come to a certain total annual distance traveled.
    * This can lead to unfeasibly long trips for EVs!!
    */
    public void setAnnualDistance_km(double desiredAnnualDistance_km) {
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

        double cutoffTime_h = timeAtStartForecast_h + HOURS_PER_DAY;
        for (int trip = eventIndex; trip < this.numberOfTrips && startTime_h(trip) <= cutoffTime_h; trip++) {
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
        return endTime_h(eventIndex) % HOURS_PER_DAY;
    }

    public double getAnnualDistance_km() {
        double totalDistance_km = tripRecords.stream().mapToDouble(TripRecord::distance_km).sum();
        return repeatsWeekly ? WEEKS_PER_YEAR * totalDistance_km : totalDistance_km;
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

    /**
     * Main method that is called every timestep. The function checks if a trip is starting this timestep. If so, it
     * calls startTrip on the vehicle. It also immediately checks in the trip ends in that same timestep. If the
     * vehicle is already on a trip it progresses the trip to check if the trip ends this timestep. If so, it also
     * checks if a new trip is starting in that same timestep.
     */
    public void manageActivities(
            I_Vehicle vehicle,
            J_TimeVariables timeVariables,
            I_ChargePointRegistration chargePointRegistration
    ) {
        if (hasNoTripLeft()) {
            return;
        }

        double time_h = timeVariables.getT_h();
        double previousTime_h = time_h - timeParameters.getTimeStep_h();

        if (vehicle.getAvailability()) {
            // at start of timestep! check for multiple 'events' in timestep!
            if (startsInThisTimestep(eventIndex, time_h, previousTime_h)) {
                beginTrip(vehicle, timeVariables, chargePointRegistration);
                if (endsInThisTimestep(eventIndex, time_h, previousTime_h)) {
                    finishTrip(vehicle, timeVariables, chargePointRegistration);
                }
            }
        } else {
            if (vehicle instanceof J_EAFuelVehicle fuelVehicle) {
                fuelVehicle.progressTrip(tripDistance_km / currentTripTimesteps_n);
            }
            if (endsInThisTimestep(eventIndex, time_h, previousTime_h)) {
                finishTrip(vehicle, timeVariables, chargePointRegistration);
                if (!hasNoTripLeft() && startsInThisTimestep(eventIndex, time_h, previousTime_h)) {
                    beginTrip(vehicle, timeVariables, chargePointRegistration);
                }
            }
        }
    }

    /**
     * This method 'Forwards' to the activity at time in timeVariables It also immediately calls prepareNextActivity
     */
    public void setStartIndex(
            I_Vehicle vehicle,
            J_TimeVariables timeVariables,
            I_ChargePointRegistration chargePointRegistration
    ) {
        // A trip that is already underway is skipped, it is not executed.
        eventIndex = findFirstTripIndexStartingAtOrAfter(timeVariables.getT_h());
        prepareNextActivity(vehicle, timeVariables, chargePointRegistration);
    }

    /**
     * Starts the trips over at the time in timeVariables, for when the clock jumps back instead of stepping. A
     * vehicle that is away ends its trip first, so an EV still pays for it.
     */
    public void restartAt(
            I_Vehicle vehicle,
            J_TimeVariables timeVariables,
            I_ChargePointRegistration chargePointRegistration
    ) {
        if (!vehicle.getAvailability()) {
            vehicle.endTrip(tripDistance_km);
        } else if (vehicle instanceof J_EAEV ev && chargePointRegistration.isRegistered(ev)) {
            // setStartIndex registers it again.
            chargePointRegistration.deregisterChargingRequest(ev);
        }
        setStartIndex(vehicle, timeVariables, chargePointRegistration);
    }

    /**
     * This method is called after the previous trip ended. It calculates the time to and distance of the coming
     * trip. If the vehicle is an EV it also calculates the charging need, including possible future trips. The
     * function passes this information to the EV and registers the charging request at the chargepoint.
     */
    public void prepareNextActivity(
            I_Vehicle vehicle,
            J_TimeVariables timeVariables,
            I_ChargePointRegistration chargePointRegistration
    ) {
        prepareNextTrip(timeVariables.getT_h());
        if (vehicle instanceof J_EAEV ev) {
            prepareCharging(ev, chargePointRegistration);
        }
    }

    /**
     * Before any vehicle is driven: the trip to start with. A trip that is already underway is skipped.
     */
    private void setStartIndexBeforeAnyVehicle(J_TimeVariables timeVariables) {
        eventIndex = findFirstTripIndexStartingAtOrAfter(timeVariables.getT_h());
        prepareNextTrip(timeVariables.getT_h());
    }

    private void prepareNextTrip(double time_h) {
        if (hasNoTripLeft()) {
            // The vehicle has driven its last trip and stays available from here on.
            nextEventStartTime_h = timeParameters.getRunEndTime_h();
            idleTimeToNextTrip_h = max(0, nextEventStartTime_h - time_h);
            tripDistance_km = 0;
            return;
        }

        nextEventStartTime_h = startTime_h(eventIndex);
        idleTimeToNextTrip_h = max(0, nextEventStartTime_h - time_h);
        // Update upcoming trip distance
        tripDistance_km = distanceScaling_fr * distance_km(eventIndex);
    }

    private void prepareCharging(J_EAEV ev, I_ChargePointRegistration chargePointRegistration) {
        if (hasNoTripLeft()) {
            // Still registered, unlike the ISIE source, where the EV then never charged again. With no next trip
            // there is no need and no buffer for one, so demand-driven charging managements see nothing to do.
            ev.setEnergyNeedForNextTrip_kWh(0);
        } else {
            ev.traceIfTripIsNotFeasible(tripDistance_km, idleTimeToNextTrip_h);
            ev.setEnergyNeedForNextTrip_kWh(
                    ev.getEnergyNeedAtDeparture_kWh(tripOnTimeline(eventIndex), getTripAfter(eventIndex), distanceScaling_fr)
            );
        }
        // Register EV at the chargepoint
        chargePointRegistration.registerChargingRequest(ev);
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

        int firstStartingTrip = findFirstTripIndexStartingAtOrAfter(t1_h);
        // Trips do not overlap, so only the trip before can still be underway at t1_h.
        if (firstStartingTrip > 0 && endTime_h(firstStartingTrip - 1) > t1_h) {
            matchingTrips.add(tripOnTimeline(firstStartingTrip - 1));
        }
        matchingTrips.addAll(getTripsStartingBetween_h(t1_h, t2_h));
        return matchingTrips;
    }

    /**
     * The trips that start at or after from_h and before to_h, in hours since the start of the simulation. Distances
     * are not scaled.
     */
    public List<TripRecord> getTripsStartingBetween_h(double from_h, double to_h) {
        List<TripRecord> trips = new ArrayList<>();
        for (int trip = findFirstTripIndexStartingAtOrAfter(from_h); trip < this.numberOfTrips && startTime_h(trip) < to_h; trip++) {
            trips.add(tripOnTimeline(trip));
        }
        return trips;
    }

    /**
     * The first trip that starts at or after time_h, in hours since the start of the simulation; empty when there is
     * none left. Distances are not scaled.
     */
    public Optional<TripRecord> getFirstTripStartingAtOrAfter_h(double time_h) {
        int trip = findFirstTripIndexStartingAtOrAfter(time_h);
        return trip < this.numberOfTrips ? Optional.of(tripOnTimeline(trip)) : Optional.empty();
    }

    /**
     * 1 January is rarely a Monday, so the first week starts before the simulation does.
     * Its trips before hour 0 simply never come up.
     */
    private double firstWeekStart_h() {
        return -timeParameters.getHoursSinceMondayAt1jan_h();
    }

    private TripRecord sourceRecord(int trip) {
        return tripRecords.get(repeatsWeekly ? trip % tripRecords.size() : trip);
    }

    private double timelineOffset_h(int trip) {
        return repeatsWeekly ? firstWeekStart_h() + HOURS_PER_WEEK * (trip / tripRecords.size()) : 0;
    }

    private double startTime_h(int trip) {
        return timelineOffset_h(trip) + sourceRecord(trip).startTime_h();
    }

    private double endTime_h(int trip) {
        TripRecord record = sourceRecord(trip);
        double endTime_h = record.endTime_h();
        if (repeatsWeekly && endTime_h < record.startTime_h()) {
            // A trip over Sunday midnight ends in the next week.
            endTime_h += HOURS_PER_WEEK;
        }
        return timelineOffset_h(trip) + endTime_h;
    }

    private double distance_km(int trip) {
        return sourceRecord(trip).distance_km();
    }

    private TripRecord tripOnTimeline(int trip) {
        return new TripRecord(startTime_h(trip), endTime_h(trip), distance_km(trip));
    }

    private Optional<TripRecord> getTripAfter(int trip) {
        return trip + 1 < this.numberOfTrips ? Optional.of(tripOnTimeline(trip + 1)) : Optional.empty();
    }

    private boolean hasNoTripLeft() {
        return eventIndex >= this.numberOfTrips;
    }

    private boolean startsInThisTimestep(int trip, double time_h, double previousTime_h) {
        double startTime_h = startTime_h(trip);
        return time_h >= startTime_h && previousTime_h < startTime_h;
    }

    private boolean endsInThisTimestep(int trip, double time_h, double previousTime_h) {
        double endTime_h = endTime_h(trip);
        return time_h >= endTime_h && previousTime_h < endTime_h;
    }

    private void beginTrip(
            I_Vehicle vehicle,
            J_TimeVariables timeVariables,
            I_ChargePointRegistration chargePointRegistration
    ) {
        currentTripTimesteps_n = max(
                1,
                roundToInt((endTime_h(eventIndex) - startTime_h(eventIndex)) / timeParameters.getTimeStep_h())
        );

        vehicle.startTrip(timeVariables);
        if (vehicle instanceof J_EAEV EV) {
            chargePointRegistration.deregisterChargingRequest(EV);
        }
    }

    private void finishTrip(
            I_Vehicle vehicle,
            J_TimeVariables timeVariables,
            I_ChargePointRegistration chargePointRegistration
    ) {
        vehicle.endTrip(tripDistance_km);
        eventIndex++;
        prepareNextActivity(vehicle, timeVariables, chargePointRegistration);
    }

    /**
     * Used to set numberOfTrips, so needs an estimate for the upper bound.
     */
    private int countTripsInRun() {
        return findFirstTripIndexStartingAtOrAfter(timeParameters.getRunEndTime_h(), upperBoundOfTripsInRun());
    }

    /**
     * An upper bound on the trips that start before the run ends, for the search that finds the exact number: the
     * whole weeks that cover the run when one week repeats, or all trips of the run as given.
     */
    private int upperBoundOfTripsInRun() {
        if (!repeatsWeekly) {
            return tripRecords.size();
        }
        int numberOfWeeks = (int) ceil((timeParameters.getRunEndTime_h() - firstWeekStart_h()) / HOURS_PER_WEEK);
        return numberOfWeeks * tripRecords.size();
    }

    /**
     * Binary search rather than a scan: a year of trips could be a long list to walk
     */
    private int findFirstTripIndexStartingAtOrAfter(double time_h, int upperBoundOfTripsInRun) {
        int low = 0;
        int high = upperBoundOfTripsInRun;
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

    private int findFirstTripIndexStartingAtOrAfter(double time_h) {
        return findFirstTripIndexStartingAtOrAfter(time_h, this.numberOfTrips);
    }

    /**
     * A trip as it is given, without anything of the vehicle that drives it: the distance is not scaled.
     */
    public static record TripRecord(double startTime_h, double endTime_h, double distance_km) {}
}
