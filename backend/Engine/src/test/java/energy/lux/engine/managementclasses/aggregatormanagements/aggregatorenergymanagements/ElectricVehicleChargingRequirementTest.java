package energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements;

import static energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements.ElectricVehicleTimelineTest.commute;
import static energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements.ElectricVehicleTimelineTest.settings;
import static energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements.ElectricVehicleTimelineTest.timeStep_h;
import static energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements.ElectricVehicleTimelineTest.timeSteps;
import static energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements.ElectricVehicleTimelineTest.vehicle;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import energy.lux.engine.dataclasses.TimeParameters;
import energy.lux.engine.energyassets.EAElectricVehicle.ElectricVehicleTrip;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The commuter of ElectricVehicleTimelineTest, which charges 2.75 kWh per quarter hour at full power, over runs of one and two
 * days.
 */
public class ElectricVehicleChargingRequirementTest {
    // Tomorrow the EV leaves at 01:00 for 14 kWh, is back at 20:00 and leaves again at 20:30 for 30 kWh. The half
    // hour between charges nothing, so it has to leave at 01:00 with 54 kWh.
    private static final List<ElectricVehicleTrip> tripsWithAShortStayTomorrow =
            List.of(commute, new ElectricVehicleTrip(25.0, 44.0, 70, 24), new ElectricVehicleTrip(44.5, 47.5, 150, 40));

    @Test
    void theRequirementReachesTheTargetOneTimestepBeforeTheDeparture() {
        double[] required_kWh = oneDayOf(List.of(commute));

        assertEquals(30.0, required_kWh[31]);
        assertEquals(30.0, required_kWh[30]);
        assertEquals(30.0 - 2.75, required_kWh[29]);
        assertEquals(0.0, required_kWh[0], "the night can charge it all");
    }

    @Test
    void nothingIsRequiredAfterTheLastDepartureOfTheRun() {
        assertEquals(0.0, oneDayOf(List.of(commute))[95]);
    }

    // 08:00-09:00 for 10 kWh, then 09:30-17:00 for 40 kWh. The half hour in between is one timestep at home,
    // which is the margin before the second trip, so it charges nothing: the morning has to charge for both.
    @Test
    void aStayTooShortToChargeMakesTheStayBeforeItChargeMore() {
        double[] required_kWh = oneDayOf(List.of(new ElectricVehicleTrip(8.0, 9.0, 50, 20), new ElectricVehicleTrip(9.5, 17.0, 200, 50)));

        assertEquals(60.0, required_kWh[30]);
        assertEquals(50.0, required_kWh[36]);
    }

    @Test
    void theEveningRequiresWhatTheNightCanStillRefill() {
        // An early trip tomorrow, at 02:00 and needing 50 kWh: the target is due at the end of timestep 102,
        // seven timesteps after the end of today.
        ElectricVehicleChargingRequirement requirement = twoDaysOf(List.of(commute, new ElectricVehicleTrip(26.0, 27.0, 50, 50)));

        assertEquals(50.0 - 2.75 * 7, requirement.getRequiredStateOfCharge_kWh(23.75, 1)[0]);
    }

    // The night until 01:00 charges three timesteps. Looking only at tomorrow's first trip, the evening would
    // think 24 - 3 * 2.75 kWh is enough.
    @Test
    void aStayTooShortTomorrowMakesTheEveningChargeMore() {
        ElectricVehicleChargingRequirement requirement = twoDaysOf(tripsWithAShortStayTomorrow);

        assertEquals(54.0 - 3 * 2.75, requirement.getRequiredStateOfCharge_kWh(23.75, 1)[0], 1e-9);
    }

    @Test
    void nothingIsRequiredAfterTheRun() {
        double[] required_kWh = twoDaysOf(tripsWithAShortStayTomorrow).getRequiredStateOfCharge_kWh(47.75, 2);

        assertEquals(0.0, required_kWh[1]);
    }

    @Test
    void aTimestepBeforeTheRunIsRejected() {
        ElectricVehicleChargingRequirement requirement = twoDaysOf(tripsWithAShortStayTomorrow);

        assertThrows(IllegalArgumentException.class, () -> requirement.getRequiredStateOfCharge_kWh(-0.25, 1));
    }

    static double[] oneDayOf(List<ElectricVehicleTrip> trips) {
        return new ElectricVehicleChargingRequirement(trips, vehicle, settings, runOfHours(24)).getRequiredStateOfCharge_kWh(0, timeSteps);
    }

    private static ElectricVehicleChargingRequirement twoDaysOf(List<ElectricVehicleTrip> trips) {
        return new ElectricVehicleChargingRequirement(trips, vehicle, settings, runOfHours(48));
    }

    private static TimeParameters runOfHours(double runEnd_h) {
        return new TimeParameters(timeStep_h, 2023, 0, runEnd_h, 26, 2);
    }
}
