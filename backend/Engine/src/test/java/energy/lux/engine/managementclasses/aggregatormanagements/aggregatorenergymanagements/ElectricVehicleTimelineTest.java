package energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.energyassets.EAElectricVehicle.ElectricVehicleTrip;
import energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements.ElectricVehicleTimeline.DepartureTarget;
import energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements.ElectricVehicleTimeline.Stay;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * A commuter with a 60 kWh, 11 kW EV at 30 kWh: home until 08:00, away until 17:30 on a 100 km trip of 20 kWh.
 * In quarter hours its last timestep at home is 31 (07:45), and the first the aggregator can steer after the trip
 * is 71: in timestep 70 (17:30) it comes home after the setpoints were set. The target must be reached one
 * timestep early.
 */
public class ElectricVehicleTimelineTest {
    static final double timeStep_h = 0.25;
    static final int timeSteps = 96;
    static final double currentStateOfCharge_kWh = 30;
    static final ElectricVehicleTimeline.Vehicle vehicle = new ElectricVehicleTimeline.Vehicle(60, 11, 0.2);
    static final ElectricVehicleTimeline.Settings settings = new ElectricVehicleTimeline.Settings(0, 1, 1, 1);
    // An EMS whose setpoint is carried out as soon as the EV is home, but that still decides at the end of the
    // timestep before.
    static final ElectricVehicleTimeline.Settings steeredOnArrival = new ElectricVehicleTimeline.Settings(0, 1, 0, 1);
    static final ElectricVehicleTrip commute = new ElectricVehicleTrip(8.0, 17.5, 100, 30);

    @Test
    void theElectricVehicleIsPluggedInBeforeAndAfterItsTrip() {
        boolean[] pluggedIn = commuterDay().getPluggedIn();

        assertTrue(pluggedIn[31], "its last timestep at home");
        assertFalse(pluggedIn[32], "the timestep it leaves in");
        assertFalse(pluggedIn[70], "the timestep it comes home in, which has no setpoint for it");
        assertTrue(pluggedIn[71]);
    }

    @Test
    void withoutPluggedInDelayTheElectricVehicleIsPluggedInFromTheTimestepItComesHomeIn() {
        boolean[] pluggedIn =
                new ElectricVehicleTimeline(0, List.of(commute), vehicle, steeredOnArrival, timeStep_h, timeSteps).getPluggedIn();

        assertFalse(pluggedIn[32], "the timestep it leaves in");
        assertFalse(pluggedIn[69]);
        assertTrue(pluggedIn[70], "the timestep it comes home in");
    }

    @Test
    void theTripsEnergyIsGoneFromTheTimestepAfterTheDeparture() {
        double[] stateOfCharge_kWh = commuterDay().getStateOfChargeWithoutCharging_kWh(0, currentStateOfCharge_kWh);

        assertEquals(30.0, stateOfCharge_kWh[31]);
        assertEquals(10.0, stateOfCharge_kWh[32]);
        assertEquals(10.0, stateOfCharge_kWh[95]);
    }

    @Test
    void fromTheMiddleOfATripItsEnergyIsStillToBeTaken() {
        double[] stateOfCharge_kWh = commuterDay().getStateOfChargeWithoutCharging_kWh(12.0, 25);

        assertEquals(48, stateOfCharge_kWh.length, "from 12:00 to the end of the day");
        assertEquals(5.0, stateOfCharge_kWh[0]);
        assertEquals(5.0, stateOfCharge_kWh[47]);
    }

    @Test
    void aTripThatHasEndedIsInTheCurrentStateOfChargeAlready() {
        double[] stateOfCharge_kWh = commuterDay().getStateOfChargeWithoutCharging_kWh(18.0, 10);

        assertEquals(10.0, stateOfCharge_kWh[0]);
        assertEquals(10.0, stateOfCharge_kWh[stateOfCharge_kWh.length - 1]);
    }

    @Test
    void everyStayIsDueOneTimestepBeforeItsDeparture() {
        assertEquals(List.of(new Stay(0, 30), new Stay(71, 95)), commuterDay().getStays());
        assertEquals(List.of(new DepartureTarget(31, 30.0)), commuterDay().getDepartureTargets());
    }

    // 08:00-09:00, then 09:30-17:00: the half hour in between is one timestep at home, which is the margin before
    // the second trip, so its stay is due before it starts.
    @Test
    void aStayShorterThanTheMarginIsDueBeforeItStarts() {
        ElectricVehicleTimeline day = new ElectricVehicleTimeline(
                0,
                List.of(new ElectricVehicleTrip(8.0, 9.0, 50, 20), new ElectricVehicleTrip(9.5, 17.0, 200, 50)),
                vehicle,
                settings,
                timeStep_h,
                timeSteps
        );

        assertEquals(List.of(new Stay(0, 30), new Stay(37, 36), new Stay(69, 95)), day.getStays());
    }

    @Test
    void aTripUnderwayAtTheStartKeepsTheElectricVehicleAwayUntilItEnds() {
        // Left at 23:00 yesterday, back at 01:00.
        ElectricVehicleTimeline day = new ElectricVehicleTimeline(
                24,
                List.of(new ElectricVehicleTrip(23.0, 25.0, 50, 20)),
                vehicle,
                settings,
                timeStep_h,
                timeSteps
        );

        boolean[] pluggedIn = day.getPluggedIn();
        assertFalse(pluggedIn[0]);
        assertFalse(pluggedIn[4], "the timestep it comes home in");
        assertTrue(pluggedIn[5]);
        assertEquals(20.0, day.getStateOfChargeWithoutCharging_kWh(24, currentStateOfCharge_kWh)[5]);
        assertTrue(day.getDepartureTargets().isEmpty(), "it left before the timeline");
    }

    // Left at 20:00 yesterday, back at exactly midnight. With a read delay of one timestep the state of charge was read
    // at 23:45, before the trip ended, so its energy is still to be taken.
    @Test
    void aTripEndingAsTheTimelineStartsIsNotInTheStateOfChargeReadBeforeIt() {
        ElectricVehicleTimeline day = tripEndingAtMidnight(settings);

        assertEquals(10.0, day.getStateOfChargeWithoutCharging_kWh(24, currentStateOfCharge_kWh)[0]);
        assertFalse(day.getPluggedIn()[0], "the timestep it comes home in");
        assertTrue(day.getPluggedIn()[1]);
    }

    @Test
    void withoutDelaysATripEndingAsTheTimelineStartsIsInTheStateOfChargeAlready() {
        ElectricVehicleTimeline day = tripEndingAtMidnight(new ElectricVehicleTimeline.Settings(0, 1, 0, 0));

        assertEquals(30.0, day.getStateOfChargeWithoutCharging_kWh(24, currentStateOfCharge_kWh)[0]);
        assertTrue(day.getPluggedIn()[0], "the EMS steers the timestep it comes home in");
    }

    // The EV is home and steered from midnight on, with the state of charge it comes home with: the one read at 23:45
    // less the trip's energy.
    @Test
    void steeredOnArrivalATripEndingAsTheTimelineStartsIsStillToBeTakenFromTheStateOfChargeRead() {
        ElectricVehicleTimeline day = tripEndingAtMidnight(steeredOnArrival);

        assertEquals(10.0, day.getStateOfChargeWithoutCharging_kWh(24, currentStateOfCharge_kWh)[0]);
        assertTrue(day.getPluggedIn()[0], "the timestep it comes home in");
    }

    @Test
    void anElectricVehicleLeavesWithAtLeastTheMinimumDepartureCharge() {
        ElectricVehicleTimeline day = new ElectricVehicleTimeline(
                0,
                List.of(commute),
                vehicle,
                new ElectricVehicleTimeline.Settings(45, 1, 1, 1),
                timeStep_h,
                timeSteps
        );

        assertEquals(45.0, day.getDepartureTargets().get(0).target_kWh());
    }

    @Test
    void aTripThatStartsAfterTheTimelineIsRejected() {
        List<ElectricVehicleTrip> trips = List.of(commute, new ElectricVehicleTrip(26.0, 27.0, 50, 50));

        assertThrows(
                IllegalArgumentException.class,
                () -> new ElectricVehicleTimeline(0, trips, vehicle, settings, timeStep_h, timeSteps)
        );
    }

    static ElectricVehicleTimeline commuterDay() {
        return new ElectricVehicleTimeline(0, List.of(commute), vehicle, settings, timeStep_h, timeSteps);
    }

    static ElectricVehicleTimeline tripEndingAtMidnight(ElectricVehicleTimeline.Settings settings) {
        return new ElectricVehicleTimeline(24, List.of(new ElectricVehicleTrip(20.0, 24.0, 100, 30)), vehicle, settings, timeStep_h, timeSteps);
    }
}
