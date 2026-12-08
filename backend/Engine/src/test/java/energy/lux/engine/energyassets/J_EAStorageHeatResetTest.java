package energy.lux.engine.energyassets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import energy.lux.engine.I_AssetOwner;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.optionlists.OL_AmbientTempType;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import org.junit.jupiter.api.Test;

/**
 * Verifies {@link J_EAStorageHeat} keeps {@code stateOfCharge_fr} synchronized with
 * {@code temperature_degC} across {@link J_EAStorageHeat#storeStatesAndReset()} and
 * {@link J_EAStorageHeat#restoreStates()} when initialized at the 50% midpoint.
 */
public class J_EAStorageHeatResetTest {

    private static final double TOL = 1e-6;

    @Test
    void storeStatesAndResetSyncsStateOfChargeToMidpoint() {
        J_TimeParameters timeParameters = new J_TimeParameters(0.25, 2025, 0.0, 8760.0, 18, 49);
        J_TimeVariables timeVariables = new J_TimeVariables(0, timeParameters);
        double minTemp_degC = 40.0;
        double maxTemp_degC = 80.0;
        double initialTemp_degC = 0.5 * (minTemp_degC + maxTemp_degC);
        double capacity_kWh = 1000.0;
        double power_kW = 400.0;
        double heatCapacity_JpK = capacity_kWh * 3.6e6 / (maxTemp_degC - minTemp_degC);

        J_EAStorageHeat storage = new J_EAStorageHeat(
                new StubOwner(),
                OL_EnergyAssetType.STORAGE_HEAT,
                power_kW,
                0.0,
                timeParameters,
                initialTemp_degC,
                minTemp_degC,
                maxTemp_degC,
                minTemp_degC,
                heatCapacity_JpK,
                OL_AmbientTempType.FIXED
        );

        assertEquals(500.0, storage.getStartingHeatStorageHeat_kWh(), TOL);
        assertEquals(500.0, storage.getRemainingHeatStorageHeat_kWh(), TOL);

        // Charge to full capacity (5 steps * 400 kW * 0.25 h = +500 kWh -> 1000 kWh, SoC = 1.0).
        for (int i = 0; i < 5; i++) {
            storage.operate(1.0, timeVariables);
        }
        assertEquals(1000.0, storage.getRemainingHeatStorageHeat_kWh(), TOL);

        // Reset to 50% midpoint; charging another step must add +100 kWh rather than clamping at SoC = 1.0.
        storage.storeStatesAndReset();
        assertEquals(initialTemp_degC, storage.getCurrentTemperature(), TOL);
        assertEquals(500.0, storage.getRemainingHeatStorageHeat_kWh(), TOL);

        storage.operate(1.0, timeVariables);
        assertEquals(600.0, storage.getRemainingHeatStorageHeat_kWh(), TOL);

        // Restoring the saved full state must also restore SoC = 1.0 and allow discharging.
        storage.restoreStates();
        assertEquals(maxTemp_degC, storage.getCurrentTemperature(), TOL);
        assertEquals(1000.0, storage.getRemainingHeatStorageHeat_kWh(), TOL);

        storage.operate(-1.0, timeVariables);
        assertEquals(900.0, storage.getRemainingHeatStorageHeat_kWh(), TOL);
    }

    @Test
    void theStorageGettersReadTheHeatStoragesOwnState() {
        // getCurrentStateOfCharge_kWh/_fr and getStorageCapacity_kWh are J_EAStorage's. They used to read copies
        // of the fields that J_EAStorageHeat hid with its own, and reported every heat storage as empty.
        J_TimeParameters timeParameters = new J_TimeParameters(0.25, 2025, 0.0, 8760.0, 18, 49);
        J_TimeVariables timeVariables = new J_TimeVariables(0, timeParameters);
        double minTemp_degC = 40.0;
        double maxTemp_degC = 80.0;
        double capacity_kWh = 1000.0;
        J_EAStorageHeat storage = new J_EAStorageHeat(
                new StubOwner(),
                OL_EnergyAssetType.STORAGE_HEAT,
                400.0,
                0.0,
                timeParameters,
                70.0,
                minTemp_degC,
                maxTemp_degC,
                minTemp_degC,
                capacity_kWh * 3.6e6 / (maxTemp_degC - minTemp_degC),
                OL_AmbientTempType.FIXED
        );

        assertEquals(capacity_kWh, storage.getStorageCapacity_kWh(), TOL);
        assertStateIs(750.0, storage);

        // Discharge 100 kWh (400 kW for a quarter of an hour).
        storage.operate(-1.0, timeVariables);
        assertStateIs(650.0, storage);

        storage.storeStatesAndReset();
        assertStateIs(750.0, storage);

        storage.restoreStates();
        assertStateIs(650.0, storage);
    }

    private static void assertStateIs(double expected_kWh, J_EAStorageHeat storage) {
        assertEquals(expected_kWh, storage.getRemainingHeatStorageHeat_kWh(), TOL);
        assertEquals(expected_kWh, storage.getCurrentStateOfCharge_kWh(), TOL);
        assertEquals(expected_kWh / storage.getStorageCapacity_kWh(), storage.getCurrentStateOfCharge_fr(), TOL);
    }

    @Test
    void constructorRejectsInvalidTemperatureRange() {
        J_TimeParameters timeParameters = new J_TimeParameters(0.25, 2025, 0.0, 8760.0, 18, 49);
        for (double maxTemp_degC : new double[]{40.0, 35.0}) {
            assertThrows(IllegalArgumentException.class, () -> new J_EAStorageHeat(
                    new StubOwner(),
                    OL_EnergyAssetType.STORAGE_HEAT,
                    400.0,
                    0.0,
                    timeParameters,
                    40.0,
                    40.0,
                    maxTemp_degC,
                    40.0,
                    3.6e6,
                    OL_AmbientTempType.FIXED
            ));
        }
    }

    private static final class StubOwner implements I_AssetOwner {
        @Override
        public void f_connectToJ_EA(J_EA ea, J_TimeParameters timeParameters) {}

        @Override
        public void f_removeTheJ_EA(J_EA ea) {}

        @Override
        public boolean f_isActive() {
            return true;
        }
    }
}
