package energy.lux.engine.energyassets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import energy.lux.engine.I_AssetOwner;
import energy.lux.engine.dataclasses.TimeParameters;
import energy.lux.engine.dataclasses.TimeVariables;
import energy.lux.engine.optionlists.OL_AmbientTempType;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import org.junit.jupiter.api.Test;

/**
 * Verifies {@link EAStorageHeat} keeps {@code stateOfCharge_fr} synchronized with
 * {@code temperature_degC} across {@link EAStorageHeat#storeStatesAndReset()} and
 * {@link EAStorageHeat#restoreStates()} when initialized at the 50% midpoint.
 */
public class EAStorageHeatResetTest {

    private static final double TOLERANCE = 1e-6;

    @Test
    void storeStatesAndResetSyncsStateOfChargeToMidpoint() {
        TimeParameters timeParameters = new TimeParameters(0.25, 2025, 0.0, 8760.0, 18, 49);
        TimeVariables timeVariables = new TimeVariables(0, timeParameters);
        double minimumTemperature_degC = 40.0;
        double maximumTemperature_degC = 80.0;
        double initialTemperature_degC = 0.5 * (minimumTemperature_degC + maximumTemperature_degC);
        double capacity_kWh = 1000.0;
        double power_kW = 400.0;
        double heatCapacity_JpK = capacity_kWh * 3.6e6 / (maximumTemperature_degC - minimumTemperature_degC);

        EAStorageHeat storage = new EAStorageHeat(
                new StubOwner(),
                OL_EnergyAssetType.STORAGE_HEAT,
                power_kW,
                0.0,
                timeParameters,
                initialTemperature_degC,
                minimumTemperature_degC,
                maximumTemperature_degC,
                minimumTemperature_degC,
                heatCapacity_JpK,
                OL_AmbientTempType.FIXED
        );

        assertEquals(500.0, storage.getStartingHeatStorageHeat_kWh(), TOLERANCE);
        assertEquals(500.0, storage.getRemainingHeatStorageHeat_kWh(), TOLERANCE);

        // Charge to full capacity (5 steps * 400 kW * 0.25 h = +500 kWh -> 1000 kWh, SoC = 1.0).
        for (int i = 0; i < 5; i++) {
            storage.operate(1.0, timeVariables);
        }
        assertEquals(1000.0, storage.getRemainingHeatStorageHeat_kWh(), TOLERANCE);

        // Reset to 50% midpoint; charging another step must add +100 kWh rather than clamping at SoC = 1.0.
        storage.storeStatesAndReset();
        assertEquals(initialTemperature_degC, storage.getCurrentTemperature(), TOLERANCE);
        assertEquals(500.0, storage.getRemainingHeatStorageHeat_kWh(), TOLERANCE);

        storage.operate(1.0, timeVariables);
        assertEquals(600.0, storage.getRemainingHeatStorageHeat_kWh(), TOLERANCE);

        // Restoring the saved full state must also restore SoC = 1.0 and allow discharging.
        storage.restoreStates();
        assertEquals(maximumTemperature_degC, storage.getCurrentTemperature(), TOLERANCE);
        assertEquals(1000.0, storage.getRemainingHeatStorageHeat_kWh(), TOLERANCE);

        storage.operate(-1.0, timeVariables);
        assertEquals(900.0, storage.getRemainingHeatStorageHeat_kWh(), TOLERANCE);
    }

    @Test
    void theStorageGettersReadTheHeatStoragesOwnState() {
        // getCurrentStateOfCharge_kWh/_fr and getStorageCapacity_kWh are EAStorage's. They used to read copies
        // of the fields that EAStorageHeat hid with its own, and reported every heat storage as empty.
        TimeParameters timeParameters = new TimeParameters(0.25, 2025, 0.0, 8760.0, 18, 49);
        TimeVariables timeVariables = new TimeVariables(0, timeParameters);
        double minimumTemperature_degC = 40.0;
        double maximumTemperature_degC = 80.0;
        double capacity_kWh = 1000.0;
        EAStorageHeat storage = new EAStorageHeat(
                new StubOwner(),
                OL_EnergyAssetType.STORAGE_HEAT,
                400.0,
                0.0,
                timeParameters,
                70.0,
                minimumTemperature_degC,
                maximumTemperature_degC,
                minimumTemperature_degC,
                capacity_kWh * 3.6e6 / (maximumTemperature_degC - minimumTemperature_degC),
                OL_AmbientTempType.FIXED
        );

        assertEquals(capacity_kWh, storage.getStorageCapacity_kWh(), TOLERANCE);
        assertStateIs(750.0, storage);

        // Discharge 100 kWh (400 kW for a quarter of an hour).
        storage.operate(-1.0, timeVariables);
        assertStateIs(650.0, storage);

        storage.storeStatesAndReset();
        assertStateIs(750.0, storage);

        storage.restoreStates();
        assertStateIs(650.0, storage);
    }

    private static void assertStateIs(double expected_kWh, EAStorageHeat storage) {
        assertEquals(expected_kWh, storage.getRemainingHeatStorageHeat_kWh(), TOLERANCE);
        assertEquals(expected_kWh, storage.getCurrentStateOfCharge_kWh(), TOLERANCE);
        assertEquals(expected_kWh / storage.getStorageCapacity_kWh(), storage.getCurrentStateOfCharge_fr(), TOLERANCE);
    }

    @Test
    void constructorRejectsInvalidTemperatureRange() {
        TimeParameters timeParameters = new TimeParameters(0.25, 2025, 0.0, 8760.0, 18, 49);
        for (double maximumTemperature_degC : new double[]{40.0, 35.0}) {
            assertThrows(IllegalArgumentException.class, () -> new EAStorageHeat(
                    new StubOwner(),
                    OL_EnergyAssetType.STORAGE_HEAT,
                    400.0,
                    0.0,
                    timeParameters,
                    40.0,
                    40.0,
                    maximumTemperature_degC,
                    40.0,
                    3.6e6,
                    OL_AmbientTempType.FIXED
            ));
        }
    }

    private static final class StubOwner implements I_AssetOwner {
        @Override
        public void connectToEA(EA ea, TimeParameters timeParameters) {}

        @Override
        public void removeTheEA(EA ea) {}

        @Override
        public boolean isActive() {
            return true;
        }
    }
}
