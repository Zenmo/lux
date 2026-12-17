package energy.lux.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.energyassets.J_EAStorageHeat;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.J_HeatingFunctionLibrary;
import energy.lux.engine.optionlists.OL_AmbientTempType;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import org.junit.jupiter.api.Test;

/**
 * J_HeatingFunctionLibrary.manageHotWaterHeatBuffer: the buffer covers what the heating asset cannot, and
 * the heating asset refills only the room the buffer has. Both read how full the buffer is; that read used to
 * return 0 for every heat buffer, so a full buffer was taken for an empty one.
 */
public class HotWaterHeatBufferTest {
    private static final J_TimeParameters TIME_PARAMS = new J_TimeParameters(0.25, 2023, 0.0, 24.0, 26, 2);
    private static final double TOL = 1e-6;
    private static final double CAPACITY_kWh = 1000.0;
    private static final double MIN_TEMP_degC = 40.0;
    private static final double MAX_TEMP_degC = 80.0;

    @Test
    void aFullBufferCoversAPeakAboveTheHeatingPower() {
        GCHouse house = house();
        J_EAStorageHeat buffer = buffer(house, 1.0);

        // 50 kW of hot water, 10 kW of heating power: the buffer gives the other 40 kW.
        double fromHeatingAsset_kW = J_HeatingFunctionLibrary.manageHotWaterHeatBuffer(
                buffer, 50.0, 10.0, TIME_PARAMS.getTimeStep_h(), house.energyModel.p_timeVariables, house);

        assertEquals(10.0, fromHeatingAsset_kW, TOL);
        assertEquals(-40.0, buffer.getLastFlows().get(OL_EnergyCarriers.HEAT), TOL);
        assertEquals(CAPACITY_kWh - 40.0 * 0.25, buffer.getRemainingHeatStorageHeat_kWh(), TOL);
    }

    @Test
    void aFullBufferIsNotRefilled() {
        GCHouse house = house();
        J_EAStorageHeat buffer = buffer(house, 1.0);

        double fromHeatingAsset_kW = J_HeatingFunctionLibrary.manageHotWaterHeatBuffer(
                buffer, 5.0, 10.0, TIME_PARAMS.getTimeStep_h(), house.energyModel.p_timeVariables, house);

        // The heating asset makes only the hot water; the buffer has no room for more.
        assertEquals(5.0, fromHeatingAsset_kW, TOL);
        assertEquals(0.0, buffer.getLastFlows().get(OL_EnergyCarriers.HEAT), TOL);
        assertEquals(CAPACITY_kWh, buffer.getRemainingHeatStorageHeat_kWh(), TOL);
    }

    @Test
    void aHalfFullBufferIsRefilledWithTheSparePower() {
        GCHouse house = house();
        J_EAStorageHeat buffer = buffer(house, 0.5);

        double fromHeatingAsset_kW = J_HeatingFunctionLibrary.manageHotWaterHeatBuffer(
                buffer, 5.0, 10.0, TIME_PARAMS.getTimeStep_h(), house.energyModel.p_timeVariables, house);

        assertEquals(10.0, fromHeatingAsset_kW, TOL);
        assertEquals(5.0, buffer.getLastFlows().get(OL_EnergyCarriers.HEAT), TOL);
        assertEquals(0.5 * CAPACITY_kWh + 5.0 * 0.25, buffer.getRemainingHeatStorageHeat_kWh(), TOL);
    }

    @Test
    void aPeakAboveHeatingPowerAndBufferStopsTheRun() {
        GCHouse house = house();
        J_EAStorageHeat buffer = buffer(house, 1.0);

        // 10 kW of heating plus 1000 kWh in a quarter of an hour (4000 kW) is less than 5000 kW.
        assertThrows(RuntimeException.class, () -> J_HeatingFunctionLibrary.manageHotWaterHeatBuffer(
                buffer, 5000.0, 10.0, TIME_PARAMS.getTimeStep_h(), house.energyModel.p_timeVariables, house));
    }

    private static J_EAStorageHeat buffer(GCHouse house, double stateOfCharge_fr) {
        return new J_EAStorageHeat(
                house,
                OL_EnergyAssetType.STORAGE_HEAT,
                400.0,
                0.0,
                TIME_PARAMS,
                MIN_TEMP_degC + stateOfCharge_fr * (MAX_TEMP_degC - MIN_TEMP_degC),
                MIN_TEMP_degC,
                MAX_TEMP_degC,
                MIN_TEMP_degC,
                CAPACITY_kWh * 3.6e6 / (MAX_TEMP_degC - MIN_TEMP_degC),
                OL_AmbientTempType.FIXED
        );
    }

    private static GCHouse house() {
        EnergyModel em = new EnergyModel();
        em.p_timeParameters = TIME_PARAMS;
        em.p_timeVariables = new J_TimeVariables(0, TIME_PARAMS);
        em.b_isInitialized = true;
        GCHouse house = em.add_Houses();
        house.energyModel = em;
        house.onCreate();
        house.p_gridConnectionID = "HOUSE";
        house.v_isActive = true;
        return house;
    }
}
