package energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.activitytrackers.J_ActivityTrackerTrips.EVTrip;
import energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements.J_V2GDay.DepartureTarget;
import energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements.J_V2GDay.StayRequirement;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * A commuter with a 60 kWh, 11 kW EV at 30 kWh: home until 08:00, away until 17:30 on a 100 km trip of 20 kWh.
 * In quarter hours its last timestep at home is 31 (07:45), and the first the aggregator can steer after the trip
 * is 71: in timestep 70 (17:30) it comes home after the setpoints were set. Each timestep at full power charges
 * 2.75 kWh. The V2G minimum is 12 kWh and the target must be reached one timestep early. Unless a test says
 * otherwise, the rest of the run requires nothing at the end of the day.
 */
public class J_V2GDayTest {
    private static final double timeStep_h = 0.25;
    private static final int timeSteps = 96;
    private static final J_V2GDay.Vehicle vehicle = new J_V2GDay.Vehicle(30, 60, 11, 0.2);
    private static final J_V2GDay.Settings settings = new J_V2GDay.Settings(12, 0, 1);

    private static final EVTrip commute = new EVTrip(8.0, 17.5, 100, 30);

    @Test
    void theEVIsPluggedInBeforeAndAfterItsTrip() {
        boolean[] pluggedIn = commuterDay().getPluggedIn();

        assertTrue(pluggedIn[31], "its last timestep at home");
        assertFalse(pluggedIn[32], "the timestep it leaves in");
        assertFalse(pluggedIn[70], "the timestep it comes home in, which has no setpoint for it");
        assertTrue(pluggedIn[71]);
    }

    @Test
    void theTripsEnergyIsGoneFromTheTimestepAfterTheDeparture() {
        double[] stateOfCharge_kWh = commuterDay().getStateOfChargeWithoutCharging_kWh();

        assertEquals(30.0, stateOfCharge_kWh[31]);
        assertEquals(10.0, stateOfCharge_kWh[32]);
        assertEquals(10.0, stateOfCharge_kWh[95]);
    }

    @Test
    void theFloorReachesTheTargetOneTimestepBeforeTheDeparture() {
        double[] floor_kWh = commuterDay().getFloorAfter(fullBattery());

        assertEquals(30.0, floor_kWh[31]);
        assertEquals(30.0, floor_kWh[30]);
        assertEquals(30.0 - 2.75, floor_kWh[29]);
        assertEquals(12.0, floor_kWh[0], "never below the V2G minimum");
        assertEquals(0.0, floor_kWh[50], "no floor while away");
    }

    @Test
    void everyStayRequiresWhatItsDepartureNeeds() {
        assertEquals(
                List.of(new StayRequirement(0, 30, 30.0), new StayRequirement(71, 95, 0.0)),
                commuterDay().getStayRequirements()
        );
        assertEquals(List.of(new DepartureTarget(31, 30.0)), commuterDay().getDepartureTargets());
    }

    @Test
    void anEVThatComesHomeBelowTheMinimumKeepsItsOwnStateOfCharge() {
        J_V2GDay day = commuterDay();

        double[] floor_kWh = day.getFloorAfter(day.getStateOfChargeWithoutCharging_kWh());

        assertEquals(10.0, floor_kWh[80], "home with 10 kWh, under the 12 kWh minimum");
    }

    @Test
    void theEveningEndsWithWhatTheRestOfTheRunRequires() {
        double requiredAtEndOfDay_kWh = 50.0 - 2.75 * 7;
        J_V2GDay day = new J_V2GDay(0, List.of(commute), requiredAtEndOfDay_kWh, vehicle, settings, timeStep_h, timeSteps);

        double[] floor_kWh = day.getFloorAfter(fullBattery());

        assertEquals(requiredAtEndOfDay_kWh, floor_kWh[95]);
        assertEquals(new StayRequirement(71, 95, requiredAtEndOfDay_kWh), day.getStayRequirements().get(1));
    }

    @Test
    void withoutARequirementAfterTheDayOnlyTheMinimumHolds() {
        J_V2GDay day = commuterDay();

        assertEquals(12.0, day.getFloorAfter(fullBattery())[95]);
        assertEquals(0.0, day.getStayRequirements().get(1).requiredSOC_kWh());
    }

    // 08:00-09:00 for 10 kWh, then 09:30-17:00 for 40 kWh. The half hour in between is one timestep at home,
    // which is the margin before the second trip, so it charges nothing: the morning has to charge for both.
    @Test
    void aStayTooShortToChargeMakesTheStayBeforeItChargeMore() {
        J_V2GDay day = new J_V2GDay(
                0,
                List.of(new EVTrip(8.0, 9.0, 50, 20), new EVTrip(9.5, 17.0, 200, 50)),
                0,
                vehicle,
                settings,
                timeStep_h,
                timeSteps
        );

        assertEquals(
                List.of(new StayRequirement(0, 30, 60.0), new StayRequirement(37, 36, 50.0), new StayRequirement(69, 95, 0.0)),
                day.getStayRequirements()
        );
    }

    @Test
    void aTripUnderwayAtTheStartKeepsTheEVAwayUntilItEnds() {
        // Left at 23:00 yesterday, back at 01:00.
        J_V2GDay day = new J_V2GDay(
                24,
                List.of(new EVTrip(23.0, 25.0, 50, 20)),
                0,
                vehicle,
                settings,
                timeStep_h,
                timeSteps
        );

        boolean[] pluggedIn = day.getPluggedIn();
        assertFalse(pluggedIn[0]);
        assertFalse(pluggedIn[4], "the timestep it comes home in");
        assertTrue(pluggedIn[5]);
        assertEquals(20.0, day.getStateOfChargeWithoutCharging_kWh()[5]);
        assertTrue(day.getDepartureTargets().isEmpty(), "it left before the forecast");
    }

    @Test
    void anEVLeavesWithAtLeastTheMinimumDepartureCharge() {
        J_V2GDay day = new J_V2GDay(
                0,
                List.of(commute),
                0,
                vehicle,
                new J_V2GDay.Settings(12, 45, 1),
                timeStep_h,
                timeSteps
        );

        assertEquals(45.0, day.getDepartureTargets().get(0).target_kWh());
    }

    @Test
    void aTripThatStartsAfterTheForecastIsLeftToTheRequirementAtItsEnd() {
        List<EVTrip> trips = List.of(commute, new EVTrip(26.0, 27.0, 50, 50));

        assertThrows(
                IllegalArgumentException.class,
                () -> new J_V2GDay(0, trips, 0, vehicle, settings, timeStep_h, timeSteps)
        );
    }

    private static J_V2GDay commuterDay() {
        return new J_V2GDay(0, List.of(commute), 0, vehicle, settings, timeStep_h, timeSteps);
    }

    private static double[] fullBattery() {
        double[] stateOfCharge_kWh = new double[timeSteps];
        Arrays.fill(stateOfCharge_kWh, 60);
        return stateOfCharge_kWh;
    }
}
