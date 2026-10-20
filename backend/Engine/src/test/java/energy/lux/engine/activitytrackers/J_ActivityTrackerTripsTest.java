package energy.lux.engine.activitytrackers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.I_AssetOwner;
import energy.lux.engine.activitytrackers.J_ActivityTrackerTrips.Departure;
import energy.lux.engine.activitytrackers.J_ActivityTrackerTrips.TripRecord;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.energyassets.I_Vehicle;
import energy.lux.engine.energyassets.J_EA;
import energy.lux.engine.energyassets.J_EAEV;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.I_ChargePointRegistration;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.I_ChargingRequest;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_VehicleType;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.lang3.tuple.Triple;
import org.junit.jupiter.api.Test;

/**
 * A repeated week and the same week given as the trips of the run must drive the vehicle identically. A run that
 * does not go from 1 January to 31 December must drive exactly the trips that fall inside it.
 */
public class J_ActivityTrackerTripsTest {
    private static final double timeStep_h = 0.25;
    private static final double runEnd_h = 3 * 168;

    // 1 January 2023 is a Sunday, so the run starts six days into the week.
    private static final J_TimeParameters timeParameters = new J_TimeParameters(timeStep_h, 2023, 0, runEnd_h, 26, 2);

    // Hours since Monday 00:00. The Friday trip starts and ends within one timestep.
    private static final List<TripRecord> week = List.of(
            new TripRecord(8.0, 8.5, 20),
            new TripRecord(17.0, 17.75, 20),
            new TripRecord(48 + 12.0, 48 + 14.0, 50),
            new TripRecord(96 + 9.1, 96 + 9.2, 5)
    );

    @Test
    void theRunTimelineDrivesTheSameTripsAsTheRepeatedWeek() {
        RecordingVehicle weekVehicle = new RecordingVehicle();
        RecordingVehicle runVehicle = new RecordingVehicle();
        J_TimeVariables timeVariables = new J_TimeVariables(0, timeParameters);
        J_ActivityTrackerTrips weekTracker = weekTracker(weekVehicle, timeVariables);
        J_ActivityTrackerTrips runTracker = runTimelineTracker(runVehicle, timeVariables);

        for (int step = 0; step * timeStep_h < runEnd_h; step++) {
            timeVariables.updateTimeVariables(step, timeParameters);
            weekVehicle.now_h = timeVariables.getT_h();
            runVehicle.now_h = timeVariables.getT_h();
            weekTracker.manageActivities(timeVariables, noChargePoint);
            runTracker.manageActivities(timeVariables, noChargePoint);
            assertEquals(weekTracker.getNextEventStartTime_h(), runTracker.getNextEventStartTime_h(), "at " + weekVehicle.now_h);
        }

        // Monday 2 January 08:00 is hour 32; three whole weeks of four trips fit in the run.
        assertEquals(32.0, weekVehicle.tripStarts_h.get(0));
        assertEquals(12, weekVehicle.tripStarts_h.size());
        assertEquals(weekVehicle.tripStarts_h, runVehicle.tripStarts_h);
        assertEquals(weekVehicle.tripEnds_h, runVehicle.tripEnds_h);
    }

    @Test
    void bothSourcesForecastTheSameTripsAcrossTheWeekBoundary() {
        RecordingVehicle weekVehicle = new RecordingVehicle();
        RecordingVehicle runVehicle = new RecordingVehicle();
        J_TimeVariables timeVariables = new J_TimeVariables(0, timeParameters);
        J_ActivityTrackerTrips weekTracker = weekTracker(weekVehicle, timeVariables);
        J_ActivityTrackerTrips runTracker = runTimelineTracker(runVehicle, timeVariables);

        // Step up to Sunday 8 January 23:45; the schedule is made for the day that starts at hour 192.
        int lastStep = (int) Math.round(191.75 / timeStep_h);
        for (int step = 0; step <= lastStep; step++) {
            timeVariables.updateTimeVariables(step, timeParameters);
            weekTracker.manageActivities(timeVariables, noChargePoint);
            runTracker.manageActivities(timeVariables, noChargePoint);
        }

        List<Triple<Double, Double, Double>> weekTrips = weekTracker.getTripsNext24Hours(192);
        assertEquals(List.of(Triple.of(8.0, 8.5, 20.0), Triple.of(17.0, 17.75, 20.0)), weekTrips);
        assertEquals(weekTrips, runTracker.getTripsNext24Hours(192));

        // The forecast reports the distance the vehicle will actually drive.
        weekTracker.setDistanceScaling_fr(0.5);
        runTracker.setDistanceScaling_fr(0.5);
        List<Triple<Double, Double, Double>> scaledTrips = List.of(Triple.of(8.0, 8.5, 10.0), Triple.of(17.0, 17.75, 10.0));
        assertEquals(scaledTrips, weekTracker.getTripsNext24Hours(192));
        assertEquals(scaledTrips, runTracker.getTripsNext24Hours(192));
    }

    @Test
    void bothSourcesReportWhenTheCurrentTripEnds() {
        RecordingVehicle weekVehicle = new RecordingVehicle();
        RecordingVehicle runVehicle = new RecordingVehicle();
        J_TimeVariables timeVariables = new J_TimeVariables(0, timeParameters);
        J_ActivityTrackerTrips weekTracker = weekTracker(weekVehicle, timeVariables);
        J_ActivityTrackerTrips runTracker = runTimelineTracker(runVehicle, timeVariables);

        // Into the Wednesday trip of the second week, 12:00-14:00 from hour 252
        int lastStep = (int) Math.round(253.0 / timeStep_h);
        for (int step = 0; step <= lastStep; step++) {
            timeVariables.updateTimeVariables(step, timeParameters);
            weekTracker.manageActivities(timeVariables, noChargePoint);
            runTracker.manageActivities(timeVariables, noChargePoint);
        }

        assertTrue(!weekVehicle.getAvailability() && !runVehicle.getAvailability());
        assertEquals(14.0, weekTracker.getEndTimeOfCurrentTripHourOfDay_h());
        assertEquals(14.0, runTracker.getEndTimeOfCurrentTripHourOfDay_h());
        assertEquals(List.of(), weekTracker.getTripsNext24Hours(253.25));
        assertEquals(List.of(), runTracker.getTripsNext24Hours(253.25));
    }

    // Row 199 of the household trip CSV arrives on Sunday 23:46. Folded into a week, that moment never came and the
    // vehicle stayed away. A trip over Sunday midnight likewise ends in the next week.
    @Test
    void tripsAtTheEndOfTheWeekEnd() {
        RecordingVehicle vehicle = new RecordingVehicle();
        J_TimeVariables timeVariables = new J_TimeVariables(0, timeParameters);
        List<TripRecord> week = List.of(new TripRecord(160.55, 167.7666, 38), new TripRecord(167.9, 2.0, 10));
        J_ActivityTrackerTrips tracker = new J_ActivityTrackerTrips(week, vehicle, noChargePoint, timeParameters, timeVariables);

        for (int step = 0; step * timeStep_h < 72; step++) {
            timeVariables.updateTimeVariables(step, timeParameters);
            vehicle.now_h = timeVariables.getT_h();
            tracker.manageActivities(timeVariables, noChargePoint);
        }

        // The run starts on Sunday 1 January, 144 hours into the week, so the first week's trips are at hours 16.55
        // and 23.9.
        assertEquals(List.of(16.75, 24.0), vehicle.tripStarts_h);
        assertEquals(List.of(24.0, 26.0), vehicle.tripEnds_h);
        assertEquals(
                List.of(new TripRecord(-144 + 160.55, -144 + 167.7666, 38), new TripRecord(-144 + 167.9, 26.0, 10)),
                tracker.getTripsActiveBetween_h(20, 25)
        );
    }

    @Test
    void theVehicleStaysHomeOnceTheRunTimelineHasNoTripLeft() {
        RecordingVehicle vehicle = new RecordingVehicle();
        J_TimeVariables timeVariables = new J_TimeVariables(0, timeParameters);
        J_ActivityTrackerTrips tracker = new J_ActivityTrackerTrips(
                timeParameters,
                List.of(new TripRecord(10.0, 11.0, 30), new TripRecord(2.0, 3.0, 30))
        );
        tracker.setVehicle(vehicle);
        tracker.setStartIndex(timeVariables, noChargePoint);

        for (int step = 0; step * timeStep_h < 48; step++) {
            timeVariables.updateTimeVariables(step, timeParameters);
            vehicle.now_h = timeVariables.getT_h();
            tracker.manageActivities(timeVariables, noChargePoint);
        }

        assertEquals(List.of(2.0, 10.0), vehicle.tripStarts_h);
        assertEquals(List.of(3.0, 11.0), vehicle.tripEnds_h);
        assertTrue(vehicle.getAvailability());
        assertEquals(runEnd_h, tracker.getNextEventStartTime_h());
        assertEquals(List.of(), tracker.getTripsNext24Hours(48));
        assertEquals(60.0, tracker.getAnnualDistance_km());
    }

    // An ESDL with a single charging session gives an EV no trips at all.
    @Test
    void anEVWithoutATripLeftIsStillRegisteredAtItsChargePoint() {
        J_ActivityTrackerTrips tracker = new J_ActivityTrackerTrips(timeParameters, List.of());
        new J_EAEV(new StubOwner(), 11, 60, 0.5, timeParameters, 0.2, 1, OL_VehicleType.CAR, tracker);
        List<I_ChargingRequest> registered = new ArrayList<>();

        tracker.setStartIndex(new J_TimeVariables(0, timeParameters), recordingChargePoint(registered));

        assertEquals(1, registered.size());
        assertEquals(0.0, registered.get(0).getEnergyNeedForNextTrip_kWh());
        assertEquals(runEnd_h, registered.get(0).getLeaveTime_h());
    }

    @Test
    void aShortRunDrivesOnlyTheTripsInsideIt() {
        assertRunDrivesTheTripsInsideIt(2025, 0, 1000);
    }

    // Tuesday 11 April 2023
    @Test
    void aRunStartingInAprilDrivesFromItsFirstTripOn() {
        assertRunDrivesTheTripsInsideIt(2023, 2400, 2400 + 3 * 168);
    }

    // Wednesday 12 April 2023 12:00, the moment the Wednesday trip starts
    @Test
    void aRunStartingAtATripsStartDrivesThatTrip() {
        assertRunDrivesTheTripsInsideIt(2023, 2436, 2436 + 200);
    }

    // 1 July 2025 to 1 July 2026
    @Test
    void aYearFromJulyDrivesOnThroughNewYear() {
        assertRunDrivesTheTripsInsideIt(2025, 4344, 4344 + 8760);
    }

    // The live simulation loops back to the start of the run while the vehicle is on the Wednesday trip.
    @Test
    void aRestartEndsTheTripUnderwayAndDrivesTheRunAgain() {
        J_TimeParameters loopParameters = new J_TimeParameters(timeStep_h, 2023, 0, 85, 26, 2);
        J_TimeVariables timeVariables = new J_TimeVariables(0, loopParameters);
        RecordingVehicle vehicle = new RecordingVehicle();
        J_ActivityTrackerTrips tracker = new J_ActivityTrackerTrips(week, vehicle, noChargePoint, loopParameters, timeVariables);

        for (int loop = 0; loop < 2; loop++) {
            for (int step = 0; step * timeStep_h < 85; step++) {
                timeVariables.updateTimeVariables(step, loopParameters);
                vehicle.now_h = timeVariables.getT_h();
                tracker.manageActivities(timeVariables, noChargePoint);
            }
            assertFalse(vehicle.getAvailability());
            timeVariables.updateTimeVariables(0, loopParameters);
            tracker.restartAt(timeVariables, noChargePoint);
            assertTrue(vehicle.getAvailability());
        }

        assertEquals(List.of(32.0, 41.0, 84.0, 32.0, 41.0, 84.0), vehicle.tripStarts_h);
        assertEquals(List.of(32.5, 41.75, 84.75, 32.5, 41.75, 84.75), vehicle.tripEnds_h);
    }

    @Test
    void aRestartLeavesAnEVAtHomeRegisteredOnce() {
        J_ActivityTrackerTrips tracker = new J_ActivityTrackerTrips(timeParameters, List.of(new TripRecord(10.0, 11.0, 30)));
        new J_EAEV(new StubOwner(), 11, 60, 0.5, timeParameters, 0.2, 1, OL_VehicleType.CAR, tracker);
        List<I_ChargingRequest> registered = new ArrayList<>();
        J_TimeVariables timeVariables = new J_TimeVariables(0, timeParameters);
        tracker.setStartIndex(timeVariables, recordingChargePoint(registered));

        tracker.restartAt(timeVariables, recordingChargePoint(registered));

        assertEquals(1, registered.size());
    }

    // 11 kW, 60 kWh, 0.2 kWh/km. The 30 km trip needs 6 kWh, plus the 9 kWh of the 100 km trip that the hour in
    // between cannot charge, plus the 10 kWh buffer. The 100 km trip needs 20 kWh plus the buffer.
    @Test
    void departuresCarryTheEnergyNeedTheEVGetsWhenItLeaves() {
        J_ActivityTrackerTrips tracker = new J_ActivityTrackerTrips(
                timeParameters,
                List.of(new TripRecord(10.0, 11.0, 30), new TripRecord(12.0, 13.0, 100))
        );
        J_EAEV ev = new J_EAEV(new StubOwner(), 11, 60, 0.5, timeParameters, 0.2, 1, OL_VehicleType.CAR, tracker);
        tracker.setStartIndex(new J_TimeVariables(0, timeParameters), noChargePoint);

        List<Departure> departures = tracker.getDeparturesStartingBetween(0, 24);

        assertEquals(List.of(new Departure(10.0, 11.0, 30, 25.0), new Departure(12.0, 13.0, 100, 30.0)), departures);
        assertEquals(ev.getEnergyNeedForNextTrip_kWh(), departures.get(0).energyNeed_kWh());
    }

    @Test
    void departuresReportTheScaledDistance() {
        J_ActivityTrackerTrips tracker = new J_ActivityTrackerTrips(
                timeParameters,
                List.of(new TripRecord(10.0, 11.0, 30), new TripRecord(12.0, 13.0, 100))
        );
        new J_EAEV(new StubOwner(), 11, 60, 0.5, timeParameters, 0.2, 1, OL_VehicleType.CAR, tracker);
        tracker.setDistanceScaling_fr(0.5);

        // 15 km is 3 kWh; the 50 km trip after it fits in the hour between.
        assertEquals(
                List.of(new Departure(10.0, 11.0, 15, 13.0), new Departure(12.0, 13.0, 50, 20.0)),
                tracker.getDeparturesStartingBetween(0, 24)
        );
    }

    @Test
    void theFirstDepartureAtOrAfterATime() {
        J_ActivityTrackerTrips tracker = new J_ActivityTrackerTrips(
                timeParameters,
                List.of(new TripRecord(10.0, 11.0, 30), new TripRecord(12.0, 13.0, 100))
        );
        new J_EAEV(new StubOwner(), 11, 60, 0.5, timeParameters, 0.2, 1, OL_VehicleType.CAR, tracker);

        assertEquals(12.0, tracker.getFirstDepartureAtOrAfter(11.5).orElseThrow().startTime_h());
        assertEquals(12.0, tracker.getFirstDepartureAtOrAfter(12.0).orElseThrow().startTime_h());
        assertTrue(tracker.getFirstDepartureAtOrAfter(12.5).isEmpty());
    }

    // The run starts on Sunday 1 January, so the first departure after it is Monday 08:00, hour 32. The Monday
    // evening trip after it fits in the 8.5 hours between, so only the buffer is added.
    @Test
    void aRepeatedWeekDepartsOnTheTimeline() {
        J_TimeVariables timeVariables = new J_TimeVariables(0, timeParameters);
        J_ActivityTrackerTrips tracker =
                new J_ActivityTrackerTrips(week, new RecordingVehicle(), noChargePoint, timeParameters, timeVariables);
        new J_EAEV(new StubOwner(), 11, 60, 0.5, timeParameters, 0.2, 1, OL_VehicleType.CAR, tracker);

        assertEquals(new Departure(32.0, 32.5, 20, 14.0), tracker.getFirstDepartureAtOrAfter(0).orElseThrow());
    }

    @Test
    void onlyAnEVHasDepartures() {
        J_TimeVariables timeVariables = new J_TimeVariables(0, timeParameters);
        J_ActivityTrackerTrips tracker =
                new J_ActivityTrackerTrips(week, new RecordingVehicle(), noChargePoint, timeParameters, timeVariables);

        assertThrows(IllegalStateException.class, () -> tracker.getFirstDepartureAtOrAfter(0));
    }

    private static void assertRunDrivesTheTripsInsideIt(int year, double runStart_h, double runEnd_h) {
        J_TimeParameters runParameters = new J_TimeParameters(timeStep_h, year, runStart_h, runEnd_h, 26, 2);
        // Built at hour 0 as the loader does; only the reset at the start of the rapid run moves it to the run start.
        J_TimeVariables timeVariables = new J_TimeVariables();
        RecordingVehicle vehicle = new RecordingVehicle();
        J_ActivityTrackerTrips tracker = new J_ActivityTrackerTrips(week, vehicle, noChargePoint, runParameters, timeVariables);
        timeVariables.updateTimeVariables(0, runParameters);
        tracker.storeStatesAndReset();
        tracker.setStartIndex(timeVariables, noChargePoint);

        for (int step = 0; step < (runEnd_h - runStart_h) / timeStep_h; step++) {
            timeVariables.updateTimeVariables(step, runParameters);
            vehicle.now_h = timeVariables.getT_h();
            tracker.manageActivities(timeVariables, noChargePoint);
        }

        // The week laid out on the calendar by java.time, not by the tracker's own arithmetic.
        List<Double> expectedStarts_h = new ArrayList<>();
        List<Double> expectedEnds_h = new ArrayList<>();
        int daysSinceMondayAt1jan = LocalDate.of(year, 1, 1).getDayOfWeek().getValue() - 1;
        for (double weekStart_h = -24.0 * daysSinceMondayAt1jan; weekStart_h < runEnd_h; weekStart_h += 168) {
            for (TripRecord trip : week) {
                double start_h = firstTimestepAtOrAfter(weekStart_h + trip.startTime_h());
                double end_h = firstTimestepAtOrAfter(weekStart_h + trip.endTime_h());
                if (weekStart_h + trip.startTime_h() >= runStart_h && start_h < runEnd_h) {
                    expectedStarts_h.add(start_h);
                    if (end_h < runEnd_h) {
                        expectedEnds_h.add(end_h);
                    }
                }
            }
        }
        assertEquals(expectedStarts_h, vehicle.tripStarts_h);
        assertEquals(expectedEnds_h, vehicle.tripEnds_h);
    }

    private static double firstTimestepAtOrAfter(double time_h) {
        return Math.ceil(time_h / timeStep_h) * timeStep_h;
    }

    private static J_ActivityTrackerTrips weekTracker(I_Vehicle vehicle, J_TimeVariables timeVariables) {
        return new J_ActivityTrackerTrips(week, vehicle, noChargePoint, timeParameters, timeVariables);
    }

    // The week laid out the way the ISIE branch does: from the Monday on or before 1 January, once per week.
    private static J_ActivityTrackerTrips runTimelineTracker(I_Vehicle vehicle, J_TimeVariables timeVariables) {
        List<TripRecord> trips = new ArrayList<>();
        for (double weekStart_h = -timeParameters.getHoursSinceMondayAt1jan_h(); weekStart_h < runEnd_h; weekStart_h += 168) {
            for (TripRecord trip : week) {
                trips.add(new TripRecord(weekStart_h + trip.startTime_h(), weekStart_h + trip.endTime_h(), trip.distance_km()));
            }
        }
        J_ActivityTrackerTrips tracker = new J_ActivityTrackerTrips(timeParameters, trips);
        tracker.setVehicle(vehicle);
        tracker.setStartIndex(timeVariables, noChargePoint);
        return tracker;
    }

    private static final I_ChargePointRegistration noChargePoint = new I_ChargePointRegistration() {
        public void registerChargingRequest(I_ChargingRequest chargingRequest) {}

        public void deregisterChargingRequest(I_ChargingRequest chargingRequest) {}

        public boolean isRegistered(I_ChargingRequest chargingRequest) {
            return false;
        }
    };

    private static I_ChargePointRegistration recordingChargePoint(List<I_ChargingRequest> registered) {
        return new I_ChargePointRegistration() {
            public void registerChargingRequest(I_ChargingRequest chargingRequest) {
                registered.add(chargingRequest);
            }

            public void deregisterChargingRequest(I_ChargingRequest chargingRequest) {
                registered.remove(chargingRequest);
            }

            public boolean isRegistered(I_ChargingRequest chargingRequest) {
                return registered.contains(chargingRequest);
            }
        };
    }

    private static final class StubOwner implements I_AssetOwner {
        public void f_connectToJ_EA(J_EA ea, J_TimeParameters timeParameters) {}

        public void f_removeTheJ_EA(J_EA ea) {}

        public boolean f_isActive() {
            return true;
        }
    }

    private static final class RecordingVehicle implements I_Vehicle {
        private boolean available = true;
        private double now_h;
        private final List<Double> tripStarts_h = new ArrayList<>();
        private final List<Double> tripEnds_h = new ArrayList<>();
        private J_ActivityTrackerTrips tripTracker;

        public boolean startTrip(J_TimeVariables timeVariables) {
            available = false;
            tripStarts_h.add(timeVariables.getT_h());
            return true;
        }

        public boolean endTrip(double tripDist_km) {
            available = true;
            tripEnds_h.add(now_h);
            return true;
        }

        public I_AssetOwner getOwner() {
            return null;
        }

        public void setVehicleScaling(double vehicleScaling) {}

        public void setTripTracker(J_ActivityTrackerTrips tracker) {
            this.tripTracker = tracker;
        }

        public void setAvailability(boolean available) {
            this.available = available;
        }

        public J_ActivityTrackerTrips getTripTracker() {
            return tripTracker;
        }

        public boolean getAvailability() {
            return available;
        }

        public double getVehicleScaling_fr() {
            return 1;
        }

        public double getEnergyConsumption_kWhpkm() {
            return 0.2;
        }

        public OL_VehicleType getVehicleType() {
            return null;
        }

        public OL_EnergyCarriers getFuelType() {
            return null;
        }

        public OL_EnergyAssetType getEAType() {
            return null;
        }
    }
}
