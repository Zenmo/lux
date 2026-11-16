package energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;

public class J_ISIE_Aggregator_EMSTest {
    private static final double timeStep_h = 0.25;
    private static final double storageCapacity_kWh = 60.0;
    private static final double tolerance_kWh = 1e-9;
    private static final double lossless_r = 1.0;

    @Test
    void chargingAddsUpOverTheTimeSteps() {
        double[] stateOfCharge_kWh = {30, 30, 30, 20};
        double[] chargingProfile_kW = {4, 0, 8, 0};

        assertArrayEquals(
                new double[] {31, 31, 33, 23},
                J_ISIE_Aggregator_EMS.addCharging(
                        stateOfCharge_kWh,
                        chargingProfile_kW,
                        storageCapacity_kWh,
                        timeStep_h,
                        lossless_r
                ),
                tolerance_kWh
        );
    }

    // The profile is grid side: 4 kW for a quarter hour takes 1 kWh from the grid and puts 0.95 kWh in the battery.
    @Test
    void chargingAddsWhatIsLeftAfterTheLosses() {
        double[] stateOfCharge_kWh = {30, 30, 30, 20};
        double[] chargingProfile_kW = {4, 0, 8, 0};

        assertArrayEquals(
                new double[] {30.95, 30.95, 32.85, 22.85},
                J_ISIE_Aggregator_EMS.addCharging(
                        stateOfCharge_kWh,
                        chargingProfile_kW,
                        storageCapacity_kWh,
                        timeStep_h,
                        0.95
                ),
                tolerance_kWh
        );
    }

    /**
     * 1.4 kW for a timestep is 0.35 kWh, of which only 0.1 kWh fits. The energy after the trip shows that the rest was
     * not counted, and that later charging starts from what really is in the battery.
     */
    @Test
    void whatDoesNotFitInTheBatteryIsNotCharged() {
        double[] stateOfCharge_kWh = {59.9, 59.9, 59.9, 40, 40};
        double[] chargingProfile_kW = {0, 1.4, 0, 0, 4};

        assertArrayEquals(
                new double[] {59.9, 60, 60, 40.1, 41.1},
                J_ISIE_Aggregator_EMS.addCharging(
                        stateOfCharge_kWh,
                        chargingProfile_kW,
                        storageCapacity_kWh,
                        timeStep_h,
                        lossless_r
                ),
                tolerance_kWh
        );
    }

    @Test
    void negativeMinimumPowersAreRefused() {
        J_ISIE_Aggregator_EMS aggregator = new J_ISIE_Aggregator_EMS();

        assertThrows(IllegalArgumentException.class, () -> aggregator.setEVMinimumPowers(-1.4, 4.1));
        assertThrows(IllegalArgumentException.class, () -> aggregator.setEVMinimumPowers(1.4, -4.1));
    }

    @Test
    void theHybridCOPSwitchIsThreeUntilSetAndMustBePositive() {
        J_ISIE_Aggregator_EMS aggregator = new J_ISIE_Aggregator_EMS();

        assertEquals(3.0, aggregator.getHybridHeatPumpCOPSwitch_r());
        aggregator.setHybridHeatPumpCOPSwitch(2.5);
        assertEquals(2.5, aggregator.getHybridHeatPumpCOPSwitch_r());
        assertThrows(IllegalArgumentException.class, () -> aggregator.setHybridHeatPumpCOPSwitch(0));
    }

    @Test
    void aRapidRunKeepsItsOwnHeatingCounters() {
        J_ISIE_Aggregator_EMS aggregator = new J_ISIE_Aggregator_EMS();

        aggregator.storeStatesAndReset();
        aggregator.restoreStates();

        assertEquals(0, aggregator.getLastRapidRunPlannedUnmetHeat_kWh());
        assertEquals(0, aggregator.getLastRapidRunHeatingTimeStepsChecked());
        assertEquals(0, aggregator.getLastRapidRunHeatingTimeStepsWithChangedSetpoints());
    }
}
