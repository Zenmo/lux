package energy.lux.engine.activitytrackers;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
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
 * J_ActivityTrackerTrips
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public class J_ActivityTrackerTrips extends J_ActivityTracker {
    private static final double hoursPerDay = 24;

    private J_TimeParameters timeParameters;
    private List<TripRecord> tripRecords = new ArrayList<>();
    // False: one week of trips, in hours since Monday 00:00, repeated. True: trips that do not repeat, in hours
    // since the start of the simulation, such as a year of charging sessions from an ESDL. The two run on separate
    // code paths, so that the week path keeps its exact results.
    private boolean tripsOnRunTimeline = false;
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
     * Constructor using defined trips as input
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
        this.tripsOnRunTimeline = true;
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
        if (tripsOnRunTimeline) {
            return getTripsNext24HoursOnRunTimeline(timeAtStartForecast_h);
        }
        List<Triple<Double, Double, Double>> upcomingTrips = new ArrayList<>();
        if (nextEventStartTime_h < timeAtStartForecast_h) {
            return upcomingTrips;
        }

        double cutoffTime_h = timeAtStartForecast_h + 24;
        double weekStart_h = nextEventStartTime_h - tripRecords.get(eventIndex).startTime_h();
        int tripIndex = eventIndex;
        while (true) {
            TripRecord trip = tripRecords.get(tripIndex);
            double startTime_h = weekStart_h + trip.startTime_h();
            if (startTime_h > cutoffTime_h) {
                break;
            }
            upcomingTrips.add(Triple.of(
                    startTime_h - timeAtStartForecast_h,
                    weekStart_h + trip.endTime_h() - timeAtStartForecast_h,
                    distanceScaling_fr * trip.distance_km()
            ));
            tripIndex++;
            if (tripIndex == tripRecords.size()) {
                tripIndex = 0;
                weekStart_h += 168;
            }
        }
        return upcomingTrips;
    }

    /**
     * The hour of the day at which the trip the vehicle is on right now ends, assuming no trip lasts longer than a
     * day.
     */
    public double getEndTimeOfCurrentTripHourOfDay_h() {
        if (tripsOnRunTimeline) {
            if (hasNoTripLeft()) {
                return 0.0;
            }
            return tripRecords.get(eventIndex).endTime_h() % hoursPerDay;
        }
        TripRecord trip = tripRecords.get(eventIndex);
        double endTime_h = nextEventStartTime_h - trip.startTime_h() + trip.endTime_h();
        return endTime_h % 24;
    }

    public double getDistanceScaling_fr() {
        return this.distanceScaling_fr;
    }

    public double getAnnualDistance_km() {
        if (tripsOnRunTimeline) {
            // The trips cover a year themselves
            return tripRecords.stream().mapToDouble(TripRecord::distance_km).sum();
        }
        // assumed
        double currentAnnualDistance_km = 52 * tripRecords.stream().mapToDouble(TripRecord::distance_km).sum();
        // trip-data
        // is
        // one
        // week
        // long!!
        // Hence
        // the
        // 52,
        // for
        // 52
        // weeks
        // in a
        // year.
        return currentAnnualDistance_km;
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
        if (hasNoTripLeft()) {
            tripDistance_km = 0;
            return;
        }
        // Update upcoming trip
        tripDistance_km = distanceScaling_fr * tripRecords.get(eventIndex).distance_km();
        // distance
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
	 * Main method that is called every timestep. The function checks if a trip is
	 * starting this timestep. If so, it calls startTrip on the vehicle. It also
	 * immediately checks in the trip ends in that same timestep. If the vehicle is
	 * already on a trip it progresses the trip to check if the trip ends this
	 * timestep. If so, it also checks if a new trip is starting in that same
	 * timestep.
	 */
    public void manageActivities(J_TimeVariables timeVariables, I_ChargePointRegistration chargePointRegistration) {
        if (tripsOnRunTimeline) {
            manageActivitiesOnRunTimeline(timeVariables, chargePointRegistration);
            return;
        }
        double time_h = timeVariables.getT_h();
        // Trip start/end-times are all defined as
        double timeSinceWeekStart_h = getTimeSinceWeekStart_h(time_h);
        // minutes since monday 00:00h, trips
        // are looped indefinitely
        if (vehicle.getAvailability()) {
            // at start of timestep! check for multiple 'events' in timestep!
            if (timeSinceWeekStart_h >= tripRecords.get(eventIndex).startTime_h()
                    && (timeSinceWeekStart_h - timeParameters.getTimeStep_h()) < tripRecords
                .get(eventIndex)
                .startTime_h()) {
                // is a trip starting this timestep?
                currentTripTimesteps_n = max(
                        1,
                        roundToInt(
                                ((tripRecords.get(eventIndex).endTime_h() - tripRecords.get(eventIndex).startTime_h()) / (timeParameters.getTimeStep_h()))
                        )
                );

                vehicle.startTrip(timeVariables);
                if (vehicle instanceof J_EAEV EV) {
                    chargePointRegistration.deregisterChargingRequest(EV);
                }
                if (timeSinceWeekStart_h >= tripRecords.get(eventIndex).endTime_h()
                        && (timeSinceWeekStart_h - timeParameters.getTimeStep_h()) < tripRecords
                    .get(eventIndex)
                    .endTime_h()) {
                    // is the trip also ending this timestep?
                    vehicle.endTrip(tripDistance_km);
                    setNextTrip();
                    prepareNextActivity(timeVariables, chargePointRegistration);
                }
            }
        } else {
            if (vehicle instanceof J_EAFuelVehicle fuelVehicle) {
                fuelVehicle.progressTrip(tripDistance_km / currentTripTimesteps_n);
            }
            if (timeSinceWeekStart_h >= tripRecords.get(eventIndex).endTime_h()
                    && (timeSinceWeekStart_h - timeParameters.getTimeStep_h()) < tripRecords
                .get(eventIndex)
                .endTime_h()) {
                // is a trip ending this timestep?
                vehicle.endTrip(tripDistance_km);
                setNextTrip();
                prepareNextActivity(timeVariables, chargePointRegistration);
                if (timeSinceWeekStart_h >= tripRecords.get(eventIndex).startTime_h()
                        && (timeSinceWeekStart_h - timeParameters.getTimeStep_h()) < tripRecords
                    .get(eventIndex)
                    .startTime_h()) {
                    // is the next trip also starting this timestep?
                    currentTripTimesteps_n = max(
                            1,
                            roundToInt(
                                    ((tripRecords.get(eventIndex).endTime_h() - tripRecords
                                        .get(eventIndex)
                                        .startTime_h()) / timeParameters.getTimeStep_h())
                            )
                    );
                    vehicle.startTrip(timeVariables);
                    if (vehicle instanceof J_EAEV EV) {
                        chargePointRegistration.deregisterChargingRequest(EV);
                    }
                }
            }
        }
    }

    /*
	 * This method 'Forwards' to the activity at time in timeVariables It also
	 * immediately calls prepareNextActivity
	 */
    public void setStartIndex(J_TimeVariables timeVariables, I_ChargePointRegistration chargePointRegistration) {
        if (tripsOnRunTimeline) {
            // A trip that is already underway is skipped, it is not executed.
            eventIndex = findFirstTripStartingAtOrAfter(timeVariables.getT_h());
            prepareNextActivity(timeVariables, chargePointRegistration);
            return;
        }
        double time_h = timeVariables.getT_h();
        double timeSinceWeekStart_h = getTimeSinceWeekStart_h(time_h);
        boolean looped = false;
        while (tripRecords.get(eventIndex).startTime_h() < (timeSinceWeekStart_h)) {
            // If this occurs 'during' a trip,
            // that trip is ignored, it is
            // not executed.
            // Skip to the next trip.
            setNextTrip();

            if (eventIndex == tripRecords.size() - 1) {
                if (looped) {
                    // Increments eventIndex, reverts to first trip of week when 'overflowing'
                    setNextTrip();
                    break;
                } else {
                    looped = true;
                }
            }
        }
        prepareNextActivity(timeVariables, chargePointRegistration);
    }

    /*
	 * This method is called after the previous trip ended. It calculates the time
	 * to and distance of the coming trip. If the vehicle is an EV it also
	 * calculates the charging need, including possible future trips. The function
	 * passes this information to the EV and registers the charging request at the
	 * chargepoint.
	 */
    public void prepareNextActivity(J_TimeVariables timeVariables, I_ChargePointRegistration chargePointRegistration) {
        if (tripsOnRunTimeline) {
            prepareNextActivityOnRunTimeline(timeVariables.getT_h(), chargePointRegistration);
            return;
        }
        double time_h = timeVariables.getT_h();
        // Trip start/end-times are all defined as hours since monday 00:00h
        double timeSinceWeekStart_h = getTimeSinceWeekStart_h(time_h);
        nextEventStartTime_h = tripRecords.get(eventIndex).startTime_h();
        if (eventIndex == 0 && timeSinceWeekStart_h > nextEventStartTime_h) {
            // Next week's trip!
            nextEventStartTime_h = (nextEventStartTime_h + time_h - timeSinceWeekStart_h) + 168;
        } else {
            nextEventStartTime_h = (nextEventStartTime_h + time_h - timeSinceWeekStart_h);
        }
        // Modulo 24*7 needed because
        idleTimeToNextTrip_h = (nextEventStartTime_h - timeSinceWeekStart_h) % (24 * 7);
        // otherwise negative values
        // can occur when trip
        // starts 'next week'.
        // Update upcoming trip
        tripDistance_km = distanceScaling_fr * tripRecords.get(eventIndex).distance_km();
        // distance
        if (vehicle instanceof J_EAEV ev) {
            double energyNeedForNextTrip_kWh = ev.getEnergyConsumption_kWhpkm() * tripDistance_km;
            if (idleTimeToNextTrip_h > 0
                    && (energyNeedForNextTrip_kWh - ev.getCurrentSOC_kWh()) > idleTimeToNextTrip_h * ev.getVehicleChargingCapacity_kW()) {
                traceln(
                        "TripTracker reports: charging need for next trip is not feasible! Time till next trip: %s hours, chargeNeed_kWh: %s",
                        roundToDecimal(idleTimeToNextTrip_h, 2),
                        roundToDecimal(energyNeedForNextTrip_kWh - ev.getCurrentSOC_kWh(), 2)
                );
            }
            // Check if more charging is needed for next trip!
            double nextTripDist_km = 0;
            double nextTripStartTime_h = 0;

            if (eventIndex == tripRecords.size() - 1) {
                nextTripDist_km = tripRecords.get(0).distance_km();
                nextTripStartTime_h = tripRecords.get(0).endTime_h();
            } else {
                nextTripDist_km = distanceScaling_fr * tripRecords.get(eventIndex + 1).distance_km();
                nextTripStartTime_h = tripRecords.get(eventIndex + 1).startTime_h();
            }
            double additionalChargingNeededForNextTrip_kWh = max(
                    0,
                    nextTripDist_km * ev.getEnergyConsumption_kWhpkm() - (nextTripStartTime_h - tripRecords
                        .get(eventIndex)
                        .endTime_h()) * ev.getVehicleChargingCapacity_kW()
            );

            energyNeedForNextTrip_kWh += additionalChargingNeededForNextTrip_kWh;
            energyNeedForNextTrip_kWh = min(energyNeedForNextTrip_kWh + 10, ev.getStorageCapacity_kWh());
            ev.setEnergyNeedForNextTrip_kWh(energyNeedForNextTrip_kWh);
            // Register EV at the chargepoint
            chargePointRegistration.registerChargingRequest(ev);
        }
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

    public List<TripRecord> getTripRecords() {
        return this.tripRecords;
    }

    // Subject to change: this function will be replaced by the version from the isie branch.
    public List<TripRecord> getTripsActiveBetween_h(double t1_h, double t2_h) {
        if (tripsOnRunTimeline) {
            // Its callers fold the returned times into a week.
            throw new UnsupportedOperationException("getTripsActiveBetween_h only supports a week of trips");
        }
        List<TripRecord> matchingTrips = new ArrayList<>();
        if (tripRecords.isEmpty() || t2_h <= t1_h) {
            return matchingTrips;
        }

        double weekStartOffset_h = t1_h - getTimeSinceWeekStart_h(t1_h);

        for (double weekOffset_h = weekStartOffset_h - 168.0; weekOffset_h < t2_h; weekOffset_h += 168.0) {
            for (TripRecord tripRecord : tripRecords) {
                double absoluteStartTime_h = tripRecord.startTime_h() + weekOffset_h;

                double duration_h = tripRecord.endTime_h() - tripRecord.startTime_h();
                if (duration_h < 0) {
                    duration_h += 168.0;
                }
                double absoluteEndTime_h = absoluteStartTime_h + duration_h;

                boolean startsInWindow = absoluteStartTime_h >= t1_h && absoluteStartTime_h < t2_h;
                boolean inProgressAtT1 = absoluteStartTime_h < t1_h && absoluteEndTime_h > t1_h;

                if (startsInWindow || inProgressAtT1) {
                    matchingTrips.add(tripRecord);
                }
            }
        }
        return matchingTrips;
    }

    // Getters
    public I_Vehicle getVehicle() {
        return this.vehicle;
    }

    private double getTimeSinceWeekStart_h(double time_h) {
        double timeSinceWeekStart_h = (time_h + timeParameters.getHoursSinceMondayAt1jan_h()) % (7 * 24);
        return timeSinceWeekStart_h;
    }

    private void setNextTrip() {
        eventIndex++;
        if (eventIndex > tripRecords.size() - 1) {
            eventIndex = 0;
        }
    }

    // Only trips on the run timeline run out: a week of trips repeats.
    private boolean hasNoTripLeft() {
        return eventIndex >= tripRecords.size();
    }

    private void manageActivitiesOnRunTimeline(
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
            if (startsInThisTimestep(tripRecords.get(eventIndex), time_h, previousTime_h)) {
                beginTrip(timeVariables, chargePointRegistration);
                if (!hasNoTripLeft() && endsInThisTimestep(tripRecords.get(eventIndex), time_h, previousTime_h)) {
                    finishTrip(timeVariables, chargePointRegistration);
                }
            }
        } else {
            if (vehicle instanceof J_EAFuelVehicle fuelVehicle) {
                fuelVehicle.progressTrip(tripDistance_km / currentTripTimesteps_n);
            }
            if (endsInThisTimestep(tripRecords.get(eventIndex), time_h, previousTime_h)) {
                finishTrip(timeVariables, chargePointRegistration);
                if (!hasNoTripLeft() && startsInThisTimestep(tripRecords.get(eventIndex), time_h, previousTime_h)) {
                    beginTrip(timeVariables, chargePointRegistration);
                }
            }
        }
    }

    private boolean startsInThisTimestep(TripRecord trip, double time_h, double previousTime_h) {
        return time_h >= trip.startTime_h() && previousTime_h < trip.startTime_h();
    }

    private boolean endsInThisTimestep(TripRecord trip, double time_h, double previousTime_h) {
        return time_h >= trip.endTime_h() && previousTime_h < trip.endTime_h();
    }

    private void beginTrip(J_TimeVariables timeVariables, I_ChargePointRegistration chargePointRegistration) {
        TripRecord trip = tripRecords.get(eventIndex);
        currentTripTimesteps_n = max(
                1,
                roundToInt((trip.endTime_h() - trip.startTime_h()) / timeParameters.getTimeStep_h())
        );

        vehicle.startTrip(timeVariables);
        if (vehicle instanceof J_EAEV EV) {
            chargePointRegistration.deregisterChargingRequest(EV);
        }
    }

    private void finishTrip(J_TimeVariables timeVariables, I_ChargePointRegistration chargePointRegistration) {
        vehicle.endTrip(tripDistance_km);
        eventIndex++;
        prepareNextActivityOnRunTimeline(timeVariables.getT_h(), chargePointRegistration);
    }

    // Binary search rather than a scan: a year of trips is a long list to walk, and this runs on every rapid run
    // reset.
    private int findFirstTripStartingAtOrAfter(double time_h) {
        int low = 0;
        int high = tripRecords.size();
        while (low < high) {
            int middle = (low + high) >>> 1;
            if (tripRecords.get(middle).startTime_h() < time_h) {
                low = middle + 1;
            } else {
                high = middle;
            }
        }
        return low;
    }

    private void prepareNextActivityOnRunTimeline(double time_h, I_ChargePointRegistration chargePointRegistration) {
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

        TripRecord trip = tripRecords.get(eventIndex);
        nextEventStartTime_h = trip.startTime_h();
        idleTimeToNextTrip_h = max(0, nextEventStartTime_h - time_h);
        // Update upcoming trip distance
        tripDistance_km = distanceScaling_fr * trip.distance_km();

        if (vehicle instanceof J_EAEV ev) {
            double energyNeedForNextTrip_kWh = ev.getEnergyConsumption_kWhpkm() * tripDistance_km;
            if (idleTimeToNextTrip_h > 0
                    && (energyNeedForNextTrip_kWh - ev.getCurrentSOC_kWh()) > idleTimeToNextTrip_h * ev.getVehicleChargingCapacity_kW()) {
                traceln(
                        "TripTracker reports: charging need for next trip is not feasible! Time till next trip: %s hours, chargeNeed_kWh: %s",
                        roundToDecimal(idleTimeToNextTrip_h, 2),
                        roundToDecimal(energyNeedForNextTrip_kWh - ev.getCurrentSOC_kWh(), 2)
                );
            }

            // Check if more charging is needed for the trip after this one!
            double followingTripDistance_km = 0;
            double followingTripStartTime_h = trip.endTime_h();
            if (eventIndex + 1 < tripRecords.size()) {
                TripRecord followingTrip = tripRecords.get(eventIndex + 1);
                followingTripDistance_km = distanceScaling_fr * followingTrip.distance_km();
                followingTripStartTime_h = followingTrip.startTime_h();
            }
            double additionalChargingNeededForNextTrip_kWh = max(
                    0,
                    followingTripDistance_km * ev.getEnergyConsumption_kWhpkm()
                    - (followingTripStartTime_h - trip.endTime_h()) * ev.getVehicleChargingCapacity_kW()
            );

            energyNeedForNextTrip_kWh += additionalChargingNeededForNextTrip_kWh;
            energyNeedForNextTrip_kWh = min(energyNeedForNextTrip_kWh + 10, ev.getStorageCapacity_kWh());
            ev.setEnergyNeedForNextTrip_kWh(energyNeedForNextTrip_kWh);
            // Register EV at the chargepoint
            chargePointRegistration.registerChargingRequest(ev);
        }
    }

    private List<Triple<Double, Double, Double>> getTripsNext24HoursOnRunTimeline(double timeAtStartForecast_h) {
        List<Triple<Double, Double, Double>> upcomingTrips = new ArrayList<>();

        if (hasNoTripLeft() || tripRecords.get(eventIndex).startTime_h() < timeAtStartForecast_h) {
            // The vehicle is away, the schedule for it is made without trips.
            return upcomingTrips;
        }

        double cutoffTime_h = timeAtStartForecast_h + hoursPerDay;
        for (int tripIndex = eventIndex; tripIndex < tripRecords.size(); tripIndex++) {
            TripRecord trip = tripRecords.get(tripIndex);
            if (trip.startTime_h() > cutoffTime_h) {
                break;
            }
            upcomingTrips.add(Triple.of(
                    trip.startTime_h() - timeAtStartForecast_h,
                    trip.endTime_h() - timeAtStartForecast_h,
                    distanceScaling_fr * trip.distance_km()
            ));
        }

        return upcomingTrips;
    }

    public static record TripRecord(double startTime_h, double endTime_h, double distance_km) {}
}
