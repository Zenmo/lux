package energy.lux.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import energy.lux.engine.dataclasses.TimeParameters;
import energy.lux.engine.dataclasses.TimeVariables;
import energy.lux.engine.energyassets.EAStorageHeat;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.HeatingFunctionLibrary;
import energy.lux.engine.optionlists.OL_AmbientTempType;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import org.junit.jupiter.api.Test;

/**
 * HeatingFunctionLibrary.manageHotWaterHeatBuffer: the buffer covers what the heating asset cannot, and
 * the heating asset refills only the room the buffer has. Both read how full the buffer is; that read used to
 * return 0 for every heat buffer, so a full buffer was taken for an empty one.
 */
public class HotWaterHeatBufferTest {
    private static final TimeParameters TIME_PARAMETERS = new TimeParameters(0.25, 2023, 0.0, 24.0, 26, 2);
    private static final double TOLERANCE = 1e-6;
    private static final double CAPACITY_kWh = 1000.0;
    private static final double MINIMUM_TEMPERATURE_degC = 40.0;
    private static final double MAXIMUM_TEMPERATURE_degC = 80.0;

    @Test
    void aFullBufferCoversAPeakAboveTheHeatingPower() {
        GCHouse house = house();
        EAStorageHeat buffer = buffer(house, 1.0);

        // 50 kW of hot water, 10 kW of heating power: the buffer gives the other 40 kW.
        double fromHeatingAsset_kW = HeatingFunctionLibrary.manageHotWaterHeatBuffer(
                buffer, 50.0, 10.0, TIME_PARAMETERS.getTimeStep_h(), house.energyModel.timeVariables, house);

        assertEquals(10.0, fromHeatingAsset_kW, TOLERANCE);
        assertEquals(-40.0, buffer.getLastFlows().get(OL_EnergyCarriers.HEAT), TOLERANCE);
        assertEquals(CAPACITY_kWh - 40.0 * 0.25, buffer.getRemainingHeatStorageHeat_kWh(), TOLERANCE);
    }

    @Test
    void aFullBufferIsNotRefilled() {
        GCHouse house = house();
        EAStorageHeat buffer = buffer(house, 1.0);

        double fromHeatingAsset_kW = HeatingFunctionLibrary.manageHotWaterHeatBuffer(
                buffer, 5.0, 10.0, TIME_PARAMETERS.getTimeStep_h(), house.energyModel.timeVariables, house);

        // The heating asset makes only the hot water; the buffer has no room for more.
        assertEquals(5.0, fromHeatingAsset_kW, TOLERANCE);
        assertEquals(0.0, buffer.getLastFlows().get(OL_EnergyCarriers.HEAT), TOLERANCE);
        assertEquals(CAPACITY_kWh, buffer.getRemainingHeatStorageHeat_kWh(), TOLERANCE);
    }

    @Test
    void aHalfFullBufferIsRefilledWithTheSparePower() {
        GCHouse house = house();
        EAStorageHeat buffer = buffer(house, 0.5);

        double fromHeatingAsset_kW = HeatingFunctionLibrary.manageHotWaterHeatBuffer(
                buffer, 5.0, 10.0, TIME_PARAMETERS.getTimeStep_h(), house.energyModel.timeVariables, house);

        assertEquals(10.0, fromHeatingAsset_kW, TOLERANCE);
        assertEquals(5.0, buffer.getLastFlows().get(OL_EnergyCarriers.HEAT), TOLERANCE);
        assertEquals(0.5 * CAPACITY_kWh + 5.0 * 0.25, buffer.getRemainingHeatStorageHeat_kWh(), TOLERANCE);
    }

    @Test
    void aPeakAboveHeatingPowerAndBufferStopsTheRun() {
        GCHouse house = house();
        EAStorageHeat buffer = buffer(house, 1.0);

        // 10 kW of heating plus 1000 kWh in a quarter of an hour (4000 kW) is less than 5000 kW.
        assertThrows(RuntimeException.class, () -> HeatingFunctionLibrary.manageHotWaterHeatBuffer(
                buffer, 5000.0, 10.0, TIME_PARAMETERS.getTimeStep_h(), house.energyModel.timeVariables, house));
    }

    private static EAStorageHeat buffer(GCHouse house, double stateOfCharge_fr) {
        return new EAStorageHeat(
                house,
                OL_EnergyAssetType.STORAGE_HEAT,
                400.0,
                0.0,
                TIME_PARAMETERS,
                MINIMUM_TEMPERATURE_degC + stateOfCharge_fr * (MAXIMUM_TEMPERATURE_degC - MINIMUM_TEMPERATURE_degC),
                MINIMUM_TEMPERATURE_degC,
                MAXIMUM_TEMPERATURE_degC,
                MINIMUM_TEMPERATURE_degC,
                CAPACITY_kWh * 3.6e6 / (MAXIMUM_TEMPERATURE_degC - MINIMUM_TEMPERATURE_degC),
                OL_AmbientTempType.FIXED
        );
    }

    private static GCHouse house() {
        EnergyModel energyModel = new EnergyModel();
        energyModel.timeParameters = TIME_PARAMETERS;
        energyModel.timeVariables = new TimeVariables(0, TIME_PARAMETERS);
        energyModel.isInitialized = true;
        GCHouse house = energyModel.addHouse();
        house.energyModel = energyModel;
        house.onCreate();
        house.gridConnectionID = "HOUSE";
        house.isActive = true;
        return house;
    }
}
