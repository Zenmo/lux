package energy.lux.loader.gridconnectionbuilders;

import static java.time.DayOfWeek.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.zenmo.zummon.companysurvey.Cars;
import com.zenmo.zummon.companysurvey.DriveSchedule;
import com.zenmo.zummon.companysurvey.Trip;
import com.zenmo.zummon.companysurvey.Trucks;
import com.zenmo.zummon.companysurvey.Vans;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.activitytrackers.J_ActivityTrackerTrips;
import energy.lux.engine.activitytrackers.J_ActivityTrackerTrips.TripRecord;
import energy.lux.engine.dataclasses.J_AVGC_data;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.dataclasses.J_scenario_Current;
import energy.lux.engine.dataclasses.J_scenario_Future;
import energy.lux.engine.energyassets.J_EAEV;
import energy.lux.engine.energyassets.J_EAFuelVehicle;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_VehicleType;
import energy.lux.loader.EnergyAssetCreator;
import energy.lux.loader.RemainingTotalsManager;
import energy.lux.loader.temporary.LoaderRandom;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import kotlin.uuid.Uuid;
import kotlinx.datetime.LocalTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The drive schedules of the survey become the trips of the company's cars, vans and trucks.
 */
public class ZormDriveSchedulesTest {
    private static final double WEEKS_PER_YEAR = 8760.0 / 168;
    private static final int MONDAY_0800 = 8;

    private final ZormCompanyBuilder builder = new ZormCompanyBuilder();
    private final RecordingAssetCreator creator = new RecordingAssetCreator();
    private final GridConnection companyGC = new GCUtility();
    private final J_AVGC_data avgc = J_AVGC_data.builder()
            .hours_per_day(24)
            .hours_per_week(168)
            .hours_per_year(8760)
            .minAnnualTravelDistanceSurveyVehicle_km(1_000)
            .avgAnnualTravelDistancePrivateCar_km(13_000)
            .avgAnnualTravelDistanceVan_km(18_000)
            .avgAnnualTravelDistanceTruck_km(50_000)
            .build();
    private final RemainingTotalsManager remainingTotals = new RemainingTotalsManager(avgc) {
        @Override
        public void adjustRemainingNumberOfVehiclesCompanies(GridConnection gc, OL_VehicleType type, int delta) {
        }
    };
    private EnergyModel em;

    @BeforeEach
    void createModel() {
        em = new EnergyModel();
        em.p_timeParameters = new J_TimeParameters(0.25, 2025, 0.0, 8760.0, 18, 49);
        em.p_timeVariables = new J_TimeVariables(0, em.p_timeParameters);
    }

    @Test
    void tripsAreInHoursSinceMondayAndShareTheAnnualDistanceByDuration() {
        List<TripRecord> trips = tripRecords(50 * WEEKS_PER_YEAR,
                trip(SUNDAY, 10, 0, 11, 0),
                trip(MONDAY, 8, 0, 11, 0),
                trip(WEDNESDAY, 13, 30, 14, 30));

        assertEquals(3, trips.size());
        assertTrip(8, 11, 30, trips.get(0));
        assertTrip(2 * 24 + 13.5, 2 * 24 + 14.5, 10, trips.get(1));
        assertTrip(6 * 24 + 10, 6 * 24 + 11, 10, trips.get(2));
    }

    @Test
    void aTripThatEndsBeforeItStartsRunsIntoTheNextDay() {
        List<TripRecord> trips = tripRecords(1_000, trip(TUESDAY, 22, 0, 6, 0), trip(THURSDAY, 18, 0, 0, 0));

        assertEquals(2, trips.size());
        assertEquals(24 + 22, trips.get(0).startTime_h(), 1e-9);
        assertEquals(48 + 6, trips.get(0).endTime_h(), 1e-9);
        assertEquals(3 * 24 + 18, trips.get(1).startTime_h(), 1e-9);
        assertEquals(4 * 24, trips.get(1).endTime_h(), 1e-9);
    }

    @Test
    void aTripOverSundayMidnightContinuesOnMonday() {
        List<TripRecord> trips = tripRecords(8 * WEEKS_PER_YEAR, trip(SUNDAY, 22, 0, 6, 0));

        assertEquals(2, trips.size());
        assertTrip(0, 6, 6, trips.get(0));
        assertTrip(166, 168, 2, trips.get(1));
    }

    @Test
    void overlappingTripsBecomeOneTrip() {
        List<TripRecord> trips = tripRecords(1_000, trip(MONDAY, 10, 0, 12, 0), trip(MONDAY, 8, 0, 17, 0), trip(MONDAY, 16, 50, 18, 10));

        assertEquals(1, trips.size());
        assertEquals(8, trips.get(0).startTime_h(), 1e-9);
        assertEquals(18.25, trips.get(0).endTime_h(), 1e-9);
    }

    @Test
    void electricVehiclesGetTheSchedulesFirstAndTheRestGetsDefaultTrips() {
        Cars cars = new Cars(5, 2, null, null, 20_000, null, null, List.of(
                schedule(1, trip(MONDAY, 8, 0, 9, 0)),
                schedule(2, trip(TUESDAY, 8, 0, 9, 0))));

        addCars(cars, true);

        assertEquals(Arrays.asList(MONDAY_0800, 24 + 8), creator.electricStarts_h());
        assertEquals(Arrays.asList(24 + 8, null, null), creator.petroleumStarts_h());
        assertEquals(20_000, creator.electric.get(0).getAnnualDistance_km(), 1e-6);
        assertNotSame(creator.electric.get(1), creator.petroleum.get(0));
    }

    @Test
    void withoutElectricVehiclesInTheModelThePetroleumVehiclesGetTheSchedules() {
        Cars cars = new Cars(3, 2, null, null, 20_000, null, null, List.of(schedule(2, trip(MONDAY, 8, 0, 9, 0))));

        addCars(cars, false);

        assertTrue(creator.electric.isEmpty());
        assertEquals(List.of(MONDAY_0800), creator.petroleumStarts_h());
    }

    @Test
    void schedulesWithoutTripsAndForTooManyVehiclesAreIgnored() {
        Cars cars = new Cars(2, 0, null, null, null, null, null, List.of(schedule(2), schedule(9, trip(MONDAY, 8, 0, 9, 0))));

        addCars(cars, true);

        assertEquals(List.of(MONDAY_0800, MONDAY_0800), creator.petroleumStarts_h());
    }

    @Test
    void eachVehicleTypeUsesItsOwnSchedulesAndAverageDistance() {
        List<DriveSchedule> schedules = List.of(schedule(1, trip(MONDAY, 8, 0, 9, 0)));
        J_scenario_Current current = new J_scenario_Current();
        J_scenario_Future future = new J_scenario_Future();

        addCars(new Cars(1, 0, null, null, null, null, null, schedules), true);
        builder.addVans(companyGC, new Vans(1, 0, null, null, null, null, null, schedules), true, current, future, em, creator, avgc, remainingTotals, null);
        builder.addTrucks(companyGC, new Trucks(1, 0, null, null, 500, null, null, schedules), true, current, future, em, creator, avgc, remainingTotals, null);

        assertEquals(List.of(OL_VehicleType.CAR, OL_VehicleType.VAN, OL_VehicleType.TRUCK), creator.petroleumTypes);
        assertEquals(13_000, creator.petroleum.get(0).getAnnualDistance_km(), 1e-6);
        assertEquals(18_000, creator.petroleum.get(1).getAnnualDistance_km(), 1e-6);
        assertEquals(50_000, creator.petroleum.get(2).getAnnualDistance_km(), 1e-6);
    }

    @Test
    void withoutSchedulesEveryVehicleGetsDefaultTrips() {
        addCars(new Cars(2, 1, null, null, 20_000, null, null, List.of()), true);

        assertNull(creator.electric.get(0));
        assertNull(creator.petroleum.get(0));
    }

    private void addCars(Cars cars, boolean createElectricEA) {
        builder.addCars(companyGC, cars, createElectricEA, new J_scenario_Current(), new J_scenario_Future(), em, creator, avgc, remainingTotals, null);
    }

    private List<TripRecord> tripRecords(double annualDistance_km, Trip... trips) {
        return builder.createCustomTripTracker(schedule(1, trips), annualDistance_km, em, avgc).getTripRecords();
    }

    private static void assertTrip(double start_h, double end_h, double distance_km, TripRecord trip) {
        assertEquals(start_h, trip.startTime_h(), 1e-9);
        assertEquals(end_h, trip.endTime_h(), 1e-9);
        assertEquals(distance_km, trip.distance_km(), 1e-9);
    }

    private static DriveSchedule schedule(int nVehicles, Trip... trips) {
        return new DriveSchedule(Uuid.Companion.random(), nVehicles, List.of(trips));
    }

    private static Trip trip(DayOfWeek day, int startHour, int startMinute, int endHour, int endMinute) {
        return new Trip(day, new LocalTime(startHour, startMinute, 0, 0), new LocalTime(endHour, endMinute, 0, 0));
    }

    private static final class RecordingAssetCreator extends EnergyAssetCreator {
        private final List<J_ActivityTrackerTrips> electric = new ArrayList<>();
        private final List<J_ActivityTrackerTrips> petroleum = new ArrayList<>();
        private final List<OL_VehicleType> petroleumTypes = new ArrayList<>();

        @Override
        public J_EAEV f_addElectricVehicle(GridConnection gc, OL_VehicleType type, boolean isDefault, double distance_km, double power_kW,
                                           EnergyModel em, J_AVGC_data avgc, J_ActivityTrackerTrips tripTracker) {
            electric.add(tripTracker);
            return null;
        }

        @Override
        public J_EAFuelVehicle f_addFuelVehicle(GridConnection gc, OL_VehicleType type, Boolean isDefault, double distance_km, OL_EnergyCarriers fuel,
                                                EnergyModel em, J_AVGC_data avgc, LoaderRandom random, J_ActivityTrackerTrips tripTracker) {
            petroleum.add(tripTracker);
            petroleumTypes.add(type);
            return null;
        }

        private List<Integer> electricStarts_h() {
            return starts_h(electric);
        }

        private List<Integer> petroleumStarts_h() {
            return starts_h(petroleum);
        }

        private static List<Integer> starts_h(List<J_ActivityTrackerTrips> trackers) {
            List<Integer> starts_h = new ArrayList<>();
            for (J_ActivityTrackerTrips tracker : trackers) {
                starts_h.add(tracker == null ? null : (int) tracker.getTripRecords().get(0).startTime_h());
            }
            return starts_h;
        }
    }
}
