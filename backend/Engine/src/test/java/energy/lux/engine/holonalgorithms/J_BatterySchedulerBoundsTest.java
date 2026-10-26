package energy.lux.engine.holonalgorithms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * An EV as the V2G design describes it: eight one-hour timesteps, plugged in for 0 to 4, away on a 15 kWh trip in
 * 5 and 6, home again in 7. V1G has already charged the 10 kWh the departure needs in timestep 2. The floor keeps
 * 40 kWh reachable for the departure after timestep 4, never goes below the 20 kWh V2G minimum, and at the end
 * of the day is what the night can still refill.
 * <p>
 * The golden master proves that a battery without bounds still behaves as before; this test proves the bounds
 * themselves.
 */
public class J_BatterySchedulerBoundsTest {
    private static final double timeStep_h = 1.0;
    private static final double maxPower_kW = 10.0;
    private static final double storageCapacity_kWh = 60.0;
    private static final double departureTarget_kWh = 40.0;
    private static final int departureTimeStep = 4;
    private static final double tolerance_kWh = 1e-9;

    private static final boolean[] allowedOperatingTimes = {true, true, true, true, true, false, false, true};
    private static final double[] stateOfChargeAfterV1G_kWh = {30, 30, 40, 40, 40, 40, 25, 25};
    private static final double[] profileAfterV1G_kW = {0, 0, 10, 0, 0, 0, 0, 0};
    private static final double[] floor_kWh = {20, 20, 20, 30, 40, 0, 0, 20};
    private static final double[] ceiling_kWh = {60, 60, 60, 60, 60, 60, 60, 60};

    // Cheapest while the car is away, so a scheduler that ignored availability would charge then.
    private static final double[] priceCurve_eurpMWh = {20, 30, 40, 200, 50, 10, 10, 150};

    @Test
    void theTightestLaterTimestepDecidesTheRoom() {
        J_VirtualBattery electricVehicle = createElectricVehicleAfterV1G();

        // Discharging at 07:00 would come straight out of the departure, which sits on its floor.
        assertEquals(0.0, J_BatteryScheduler.calculateRoomToDischarge_kWh(electricVehicle, 3, 8), tolerance_kWh);
        // Charging at night raises the whole day; the least room under the ceiling is 20 kWh.
        assertEquals(20.0, J_BatteryScheduler.calculateRoomToCharge_kWh(electricVehicle, 0, 8), tolerance_kWh);
        // After the last arrival the evening may go down to what the night can refill.
        assertEquals(5.0, J_BatteryScheduler.calculateRoomToDischarge_kWh(electricVehicle, 7, 8), tolerance_kWh);
    }

    @Test
    void theScheduleRespectsAvailabilityAndBounds() {
        J_VirtualBattery electricVehicle = createElectricVehicleAfterV1G();
        J_VirtualMarket market = new J_VirtualMarket(priceCurve_eurpMWh, 0.0, 0.0, Double.MAX_VALUE, 0.0);

        double[] profile_kW = J_BatteryScheduler.scheduleWrapper(
                new double[priceCurve_eurpMWh.length],
                electricVehicle,
                market,
                timeStep_h,
                10.0,
                true
        );

        assertEquals(0.0, profile_kW[5], "charged while away");
        assertEquals(0.0, profile_kW[6], "charged while away");
        assertTrue(profile_kW[7] < 0, "the evening peak should be discharged");
        assertTrue(electricVehicle.SOC_kWh[departureTimeStep] >= departureTarget_kWh - tolerance_kWh, "departure missed");
        for (int i = 0; i < profile_kW.length; i++) {
            assertTrue(electricVehicle.SOC_kWh[i] >= floor_kWh[i] - tolerance_kWh, "below the floor at " + i);
            assertTrue(electricVehicle.SOC_kWh[i] <= ceiling_kWh[i] + tolerance_kWh, "above the ceiling at " + i);
            assertTrue(Math.abs(profile_kW[i]) <= maxPower_kW + tolerance_kWh, "over the power at " + i);
        }
        assertStateOfChargeFollowsProfile(electricVehicle);
    }

    /**
     * A car that is full before it leaves cannot pair a discharge with a charge before the departure: there is no
     * room under the ceiling. Only the floor stops the expensive morning from emptying it below its departure.
     */
    @Test
    void aFullCarDischargesNoFurtherThanItsDeparture() {
        double[] stateOfChargeWhenFull_kWh = {60, 60, 60, 60, 60, 60, 45, 45};
        double[] expensiveMorning_eurpMWh = {100, 300, 300, 300, 300, 10, 10, 100};
        J_VirtualBattery electricVehicle = createElectricVehicle(stateOfChargeWhenFull_kWh, new double[8]);
        J_VirtualMarket market = new J_VirtualMarket(expensiveMorning_eurpMWh, 0.0, 0.0, Double.MAX_VALUE, 0.0);

        double[] profile_kW = J_BatteryScheduler.scheduleWrapper(
                new double[expensiveMorning_eurpMWh.length],
                electricVehicle,
                market,
                timeStep_h,
                10.0,
                true
        );

        assertTrue(profile_kW[1] + profile_kW[2] + profile_kW[3] + profile_kW[4] < 0, "the morning should be discharged");
        assertTrue(electricVehicle.SOC_kWh[departureTimeStep] >= departureTarget_kWh - tolerance_kWh, "departure missed");
    }

    @Test
    void aFloorAboveTheCeilingIsRefused() {
        J_VirtualBattery electricVehicle = createElectricVehicleAfterV1G();
        double[] floorAboveCeiling_kWh = floor_kWh.clone();
        floorAboveCeiling_kWh[2] = 61;

        assertThrows(
                IllegalArgumentException.class,
                () -> electricVehicle.setStateOfChargeBounds(floorAboveCeiling_kWh, ceiling_kWh)
        );
    }

    private static J_VirtualBattery createElectricVehicleAfterV1G() {
        return createElectricVehicle(stateOfChargeAfterV1G_kWh, profileAfterV1G_kW);
    }

    /**
     * The car of this test with the state of charge and profile it already has, the trip included in the state of
     * charge, and the floor and ceiling of the design.
     */
    private static J_VirtualBattery createElectricVehicle(double[] stateOfCharge_kWh, double[] profile_kW) {
        J_VirtualBattery electricVehicle = new J_VirtualBattery(
                maxPower_kW,
                maxPower_kW / 20,
                storageCapacity_kWh,
                stateOfCharge_kWh[0] / storageCapacity_kWh,
                1.0,
                1.0,
                timeStep_h,
                allowedOperatingTimes.length * timeStep_h,
                allowedOperatingTimes.clone()
        );
        electricVehicle.SOC_kWh = stateOfCharge_kWh.clone();
        electricVehicle.profile_kW = profile_kW.clone();
        electricVehicle.setStateOfChargeBounds(floor_kWh.clone(), ceiling_kWh.clone());
        return electricVehicle;
    }

    // Lossless, so every kWh the scheduler added or took shows up one for one in the state of charge from then on.
    private static void assertStateOfChargeFollowsProfile(J_VirtualBattery electricVehicle) {
        double addedEnergy_kWh = 0;
        for (int i = 0; i < electricVehicle.length; i++) {
            addedEnergy_kWh += (electricVehicle.profile_kW[i] - profileAfterV1G_kW[i]) * timeStep_h;
            assertEquals(
                    stateOfChargeAfterV1G_kWh[i] + addedEnergy_kWh,
                    electricVehicle.SOC_kWh[i],
                    tolerance_kWh,
                    "state of charge does not follow the profile at " + i
            );
        }
    }
}
