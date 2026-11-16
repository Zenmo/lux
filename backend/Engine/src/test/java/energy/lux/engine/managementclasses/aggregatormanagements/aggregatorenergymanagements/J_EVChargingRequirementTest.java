package energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements;

import static energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements.J_EVTimelineTest.commute;
import static energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements.J_EVTimelineTest.settings;
import static energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements.J_EVTimelineTest.timeStep_h;
import static energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements.J_EVTimelineTest.timeSteps;
import static energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements.J_EVTimelineTest.vehicle;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.energyassets.J_EAEV.EVTrip;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The commuter of J_EVTimelineTest, which charges 2.75 kWh per quarter hour at full power, over runs of one and two
 * days.
 */
public class J_EVChargingRequirementTest {
    // Tomorrow the EV leaves at 01:00 for 14 kWh, is back at 20:00 and leaves again at 20:30 for 30 kWh. The half
    // hour between charges nothing, so it has to leave at 01:00 with 54 kWh.
    private static final List<EVTrip> tripsWithAShortStayTomorrow =
            List.of(commute, new EVTrip(25.0, 44.0, 70, 24), new EVTrip(44.5, 47.5, 150, 40));

    @Test
    void theRequirementReachesTheTargetOneTimestepBeforeTheDeparture() {
        double[] required_kWh = oneDayOf(List.of(commute));

        assertEquals(30.0, required_kWh[31]);
        assertEquals(30.0, required_kWh[30]);
        assertEquals(30.0 - 2.75, required_kWh[29]);
        assertEquals(0.0, required_kWh[0], "the night can charge it all");
    }

    // At 90% a timestep at full power puts 2.475 kWh in the battery instead of 2.75 kWh, so the timesteps before
    // the departure have to hold more.
    @Test
    void chargingLossesMakeEarlierTimestepsRequireMore() {
        J_EVTimeline.Vehicle lossyVehicle = new J_EVTimeline.Vehicle(60, 11, 0.2, 0.9);

        double[] required_kWh = new J_EVChargingRequirement(List.of(commute), lossyVehicle, settings, runOfHours(24), 0)
                .getRequiredSOC_kWh(0, timeSteps);

        assertEquals(30.0, required_kWh[30]);
        assertEquals(30.0 - 2.475, required_kWh[29], 1e-9);
        assertEquals(30.0 - 2 * 2.475, required_kWh[28], 1e-9);
    }

    @Test
    void nothingIsRequiredAfterTheLastDepartureOfTheRun() {
        assertEquals(0.0, oneDayOf(List.of(commute))[95]);
    }

    // The run stands for a year that repeats, so the EV has to end it where it started.
    @Test
    void theRunEndsAtWhatTheEVStartedWith() {
        double[] required_kWh = new J_EVChargingRequirement(List.of(commute), vehicle, settings, runOfHours(24), 45)
                .getRequiredSOC_kWh(0, timeSteps);

        assertEquals(45.0, required_kWh[95]);
        assertEquals(45.0 - 2.75, required_kWh[94]);
        assertEquals(30.0, required_kWh[31], "the evening can charge it all");
    }

    // 08:00-09:00 for 10 kWh, then 09:30-17:00 for 40 kWh. The half hour in between is one timestep at home,
    // which is the margin before the second trip, so it charges nothing: the morning has to charge for both.
    @Test
    void aStayTooShortToChargeMakesTheStayBeforeItChargeMore() {
        double[] required_kWh = oneDayOf(List.of(new EVTrip(8.0, 9.0, 50, 20), new EVTrip(9.5, 17.0, 200, 50)));

        assertEquals(60.0, required_kWh[30]);
        assertEquals(50.0, required_kWh[36]);
    }

    @Test
    void theEveningRequiresWhatTheNightCanStillRefill() {
        // An early trip tomorrow, at 02:00 and needing 50 kWh: the target is due at the end of timestep 102,
        // seven timesteps after the end of today.
        J_EVChargingRequirement requirement = twoDaysOf(List.of(commute, new EVTrip(26.0, 27.0, 50, 50)));

        assertEquals(50.0 - 2.75 * 7, requirement.getRequiredSOC_kWh(23.75, 1)[0]);
    }

    // The night until 01:00 charges three timesteps. Looking only at tomorrow's first trip, the evening would
    // think 24 - 3 * 2.75 kWh is enough.
    @Test
    void aStayTooShortTomorrowMakesTheEveningChargeMore() {
        J_EVChargingRequirement requirement = twoDaysOf(tripsWithAShortStayTomorrow);

        assertEquals(54.0 - 3 * 2.75, requirement.getRequiredSOC_kWh(23.75, 1)[0], 1e-9);
    }

    @Test
    void nothingIsRequiredAfterTheRun() {
        double[] required_kWh = twoDaysOf(tripsWithAShortStayTomorrow).getRequiredSOC_kWh(47.75, 2);

        assertEquals(0.0, required_kWh[1]);
    }

    @Test
    void aTimestepBeforeTheRunIsRejected() {
        J_EVChargingRequirement requirement = twoDaysOf(tripsWithAShortStayTomorrow);

        assertThrows(IllegalArgumentException.class, () -> requirement.getRequiredSOC_kWh(-0.25, 1));
    }

    static double[] oneDayOf(List<EVTrip> trips) {
        return new J_EVChargingRequirement(trips, vehicle, settings, runOfHours(24), 0).getRequiredSOC_kWh(0, timeSteps);
    }

    private static J_EVChargingRequirement twoDaysOf(List<EVTrip> trips) {
        return new J_EVChargingRequirement(trips, vehicle, settings, runOfHours(48), 0);
    }

    private static J_TimeParameters runOfHours(double runEnd_h) {
        return new J_TimeParameters(timeStep_h, 2023, 0, runEnd_h, 26, 2);
    }
}
