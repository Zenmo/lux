package energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import energy.lux.engine.activitytrackers.J_ActivityTrackerTrips.EVTrip;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * A run of two days with the commuter of J_V2GDayTest: a 60 kWh, 11 kW EV that charges 2.75 kWh per quarter hour
 * and must reach its targets one timestep early. Today it commutes from 08:00 to 17:30.
 */
public class J_V2GRequirementTest {
    private static final double timeStep_h = 0.25;
    private static final int timeStepsPerDay = 96;
    private static final J_V2GDay.Vehicle vehicle = new J_V2GDay.Vehicle(30, 60, 11, 0.2);
    private static final J_V2GDay.Settings settings = new J_V2GDay.Settings(12, 0, 1);

    private static final EVTrip commute = new EVTrip(8.0, 17.5, 100, 30);
    // Tomorrow the EV leaves at 01:00 for 14 kWh, is back at 20:00 and leaves again at 20:30 for 30 kWh. Of the half
    // hour between, the second timestep is the margin, so it charges 2.75 kWh: it has to leave at 01:00 with
    // 40 - 2.75 + 14 kWh.
    private static final List<EVTrip> tripsWithAShortStayTomorrow =
            List.of(commute, new EVTrip(25.0, 44.0, 70, 24), new EVTrip(44.5, 47.5, 150, 40));

    @Test
    void theEveningRequiresWhatTheNightCanStillRefill() {
        // An early trip tomorrow, at 02:00 and needing 50 kWh: the target is due at the end of timestep 102,
        // seven timesteps after the end of today.
        J_V2GRequirement requirement = twoDaysOf(List.of(commute, new EVTrip(26.0, 27.0, 50, 50)));

        assertEquals(50.0 - 2.75 * 7, requirement.getRequiredSOCAtEndOf_kWh(23.75));
    }

    // The night until 01:00 charges three timesteps. Looking only at tomorrow's first trip, the evening would
    // think 24 - 3 * 2.75 kWh is enough.
    @Test
    void aStayTooShortTomorrowMakesTheEveningChargeMore() {
        J_V2GRequirement requirement = twoDaysOf(tripsWithAShortStayTomorrow);

        assertEquals(40.0 - 2.75 + 14.0 - 3 * 2.75, requirement.getRequiredSOCAtEndOf_kWh(23.75), 1e-9);
    }

    @Test
    void eachDayStartingFromTheRequirementRequiresWhatTheWholeRunDoes() {
        J_V2GRequirement requirement = twoDaysOf(tripsWithAShortStayTomorrow);

        assertDayAgrees(requirement, 0, List.of(commute));
        assertDayAgrees(requirement, 24, tripsWithAShortStayTomorrow.subList(1, 3));
    }

    @Test
    void nothingIsRequiredAfterTheRun() {
        assertEquals(0.0, twoDaysOf(tripsWithAShortStayTomorrow).getRequiredSOCAtEndOf_kWh(48.0));
    }

    @Test
    void aTimestepBeforeTheRunIsRejected() {
        J_V2GRequirement requirement = twoDaysOf(tripsWithAShortStayTomorrow);

        assertThrows(IllegalArgumentException.class, () -> requirement.getRequiredSOCAtEndOf_kWh(-0.25));
    }

    private static void assertDayAgrees(J_V2GRequirement requirement, double timeAtStartDay_h, List<EVTrip> tripsOfDay) {
        double timeAtLastTimeStep_h = timeAtStartDay_h + (timeStepsPerDay - 1) * timeStep_h;
        J_V2GDay day = new J_V2GDay(
                timeAtStartDay_h,
                tripsOfDay,
                requirement.getRequiredSOCAtEndOf_kWh(timeAtLastTimeStep_h),
                vehicle,
                settings,
                timeStep_h,
                timeStepsPerDay
        );

        assertArrayEquals(requiredDuring(requirement, timeAtStartDay_h), day.getRequiredSOC_kWh());
    }

    private static double[] requiredDuring(J_V2GRequirement requirement, double timeAtStartDay_h) {
        double[] required_kWh = new double[timeStepsPerDay];
        for (int i = 0; i < timeStepsPerDay; i++) {
            required_kWh[i] = requirement.getRequiredSOCAtEndOf_kWh(timeAtStartDay_h + i * timeStep_h);
        }
        return required_kWh;
    }

    private static J_V2GRequirement twoDaysOf(List<EVTrip> trips) {
        return new J_V2GRequirement(0, 48, trips, vehicle, settings, timeStep_h);
    }
}
