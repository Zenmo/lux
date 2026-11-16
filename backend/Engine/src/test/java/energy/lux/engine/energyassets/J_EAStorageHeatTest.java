package energy.lux.engine.energyassets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.I_AssetOwner;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.optionlists.OL_AmbientTempType;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import org.junit.jupiter.api.Test;

/**
 * A 200 litre hot water buffer between 15 and 55 °C, as in the ISIE houses, that loses 1.5 W/K to a room of 20 °C.
 */
public class J_EAStorageHeatTest {
    private static final double timeStep_h = 0.25;
    private static final double minTemperature_degC = 15;
    private static final double maxTemperature_degC = 55;
    private static final double capacityHeat_kW = 46.8832;

    private final J_TimeParameters timeParameters = new J_TimeParameters(timeStep_h, 2023, 0, 8760, 26, 2);
    private final J_TimeVariables timeVariables = new J_TimeVariables();
    private final I_AssetOwner owner = new I_AssetOwner() {
        public void f_connectToJ_EA(J_EA energyAsset, J_TimeParameters timeParameters) {}

        public void f_removeTheJ_EA(J_EA energyAsset) {}

        public boolean f_isActive() {
            return true;
        }
    };

    /**
     * The safety rule of J_HeatingManagementISIE asks a buffer for all it holds above empty. Through the conversions
     * between temperature and kWh, many contents ended a rounding error below the minimum temperature, which warned.
     */
    @Test
    void aStoreThatGivesAllItHoldsDoesNotEndBelowItsMinimumTemperature() {
        for (int i = 1; i <= 1000; i++) {
            J_EAStorageHeat buffer = this.createBuffer(minTemperature_degC + (maxTemperature_degC - minTemperature_degC) * i / 1000);

            buffer.f_updateAllFlows(this.powerFractionToEmpty_fr(buffer), this.timeVariables);

            assertTrue(buffer.getCurrentTemperature() >= minTemperature_degC, "starting at step " + i);
            assertEquals(minTemperature_degC, buffer.getCurrentTemperature(), 1e-12, "starting at step " + i);
        }
    }

    @Test
    void aStoreThatTakesAllItHasRoomForDoesNotEndAboveItsMaximumTemperature() {
        for (int i = 0; i < 1000; i++) {
            J_EAStorageHeat buffer = this.createBuffer(minTemperature_degC + (maxTemperature_degC - minTemperature_degC) * i / 1000);

            buffer.f_updateAllFlows(this.powerFractionToFill_fr(buffer), this.timeVariables);

            assertTrue(buffer.getCurrentTemperature() <= maxTemperature_degC, "starting at step " + i);
            assertEquals(maxTemperature_degC, buffer.getCurrentTemperature(), 1e-12, "starting at step " + i);
        }
    }

    // As J_HeatingManagementISIE works it out: the loss of this timestep plus all the content.
    private double powerFractionToEmpty_fr(J_EAStorageHeat buffer) {
        return (getLoss_kW(buffer) - buffer.getRemainingHeatStorageHeat_kWh() / timeStep_h) / capacityHeat_kW;
    }

    private double powerFractionToFill_fr(J_EAStorageHeat buffer) {
        double room_kWh = buffer.getStorageCapacity_kWh() - buffer.getRemainingHeatStorageHeat_kWh();
        return (getLoss_kW(buffer) + room_kWh / timeStep_h) / capacityHeat_kW;
    }

    private J_EAStorageHeat createBuffer(double temperature_degC) {
        J_EAStorageHeat buffer = new J_EAStorageHeat(
                this.owner,
                OL_EnergyAssetType.STORAGE_HEAT,
                capacityHeat_kW,
                1.5,
                this.timeParameters,
                temperature_degC,
                minTemperature_degC,
                maxTemperature_degC,
                maxTemperature_degC,
                0.2 * 4.186e6,
                OL_AmbientTempType.FIXED
        );
        buffer.updateAmbientTemperature(20);
        return buffer;
    }

    private static double getLoss_kW(J_EAStorageHeat storage) {
        return storage.getLossFactor_WpK() * (storage.getCurrentTemperature() - storage.getAmbientTemperature_degC()) / 1000;
    }
}
