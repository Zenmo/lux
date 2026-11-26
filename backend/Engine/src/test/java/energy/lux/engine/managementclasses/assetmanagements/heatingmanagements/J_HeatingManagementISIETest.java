package energy.lux.engine.managementclasses.assetmanagements.heatingmanagements;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import energy.lux.engine.I_AssetOwner;
import energy.lux.engine.J_ProfilePointer;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.holonalgorithms.J_HeatPumpScheduler;
import energy.lux.engine.holonalgorithms.J_VirtualHeatChain;
import energy.lux.engine.holonalgorithms.J_VirtualHeatPump;
import energy.lux.engine.holonalgorithms.J_VirtualMarket;
import energy.lux.engine.optionlists.*;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * A house stepped through quarter hours as GridConnection does it: the draws first, then the heating management. The
 * assets belong to a bare owner, so only the flows reach the grid connection, whose heat must balance every timestep.
 * <p>
 * The heat pump takes 3 kW and makes space heating at a COP of 3, hot water at the lower COP of the 65 °C top of the
 * hot water buffer. The hot water buffer holds 9 kWh, the space heating buffer 4 kWh, and the RC heat battery 10 kWh
 * per kelvin, 40 kWh up to the top of its 19 to 23 °C band, leaking with τ = 20 h.
 */
public class J_HeatingManagementISIETest {
    private static final double timeStep_h = 0.25;
    private static final double tolerance = 1e-9;
    private static final double setpoint_degC = 19.0;

    private final J_TimeParameters timeParameters = new J_TimeParameters(timeStep_h, 2023, 0, 8760, 26, 2);
    private final J_TimeVariables timeVariables = new J_TimeVariables();
    private final I_AssetOwner owner = new I_AssetOwner() {
        public void f_connectToJ_EA(J_EA energyAsset, J_TimeParameters timeParameters) {}

        public void f_removeTheJ_EA(J_EA energyAsset) {}

        public boolean f_isActive() {
            return true;
        }
    };
    private final GCHouse house = new GCHouse();

    @Test
    void withoutSetpointsTheBuffersRunDownBeforeTheHeatPumpStarts() {
        J_HeatingManagementISIE management = this.createHeatPumpHouse(2, 4);
        J_EAConversionHeatPump heatPump = management.getHeatPump();

        this.runTimeStep(management, 0);
        assertEquals(0, heatPump.getLastFlows().get(OL_EnergyCarriers.ELECTRICITY), tolerance);

        // The space heating buffer of 4 kWh is empty after four timesteps of 4 kW.
        for (int step = 1; step < 8; step++) {
            this.runTimeStep(management, step);
        }
        assertEquals(0, management.getSpaceHeatingBufferContent_kWh(), 1e-6);
        assertEquals(4.0 / 3, heatPump.getLastFlows().get(OL_EnergyCarriers.ELECTRICITY), 1e-6);
        assertEquals(0, management.getSetpointsRaised(), "a house without a plan has nothing to count");
    }

    @Test
    void aSetpointThatKeepsTheChainsInBoundsIsFollowed() {
        J_HeatingManagementISIE management = this.createHeatPumpHouse(2, 4);
        management.getHotWaterBuffer().f_updateAllFlows(-1, this.timeVariables);

        management.setHeatSetpoints_kW(2, 4);
        this.runTimeStep(management, 0);

        assertEquals(6, -management.getHeatPump().getLastFlows().get(OL_EnergyCarriers.HEAT), 1e-6);
        assertEquals(0, management.getSetpointsChangedInLastTimeStep());
        assertTrue(management.isLastTimeStepPlanned());
    }

    @Test
    void hotWaterAndSpaceHeatingTakeElectricityAtTheirOwnCOP() {
        J_HeatingManagementISIE management = this.createHeatPumpHouse(2, 4);
        management.getHotWaterBuffer().f_updateAllFlows(-1, this.timeVariables);

        management.setHeatSetpoints_kW(2, 4);
        this.runTimeStep(management, 0);

        J_EAConversionHeatPump heatPump = management.getHeatPump();
        assertEquals(6, -heatPump.getLastFlows().get(OL_EnergyCarriers.HEAT), 1e-6);
        assertEquals(2 / hotWaterCOP_r(management) + 4.0 / 3, heatPump.getLastFlows().get(OL_EnergyCarriers.ELECTRICITY), 1e-6);
        assertEquals(3.0, heatPump.getCOP(), tolerance, "the heat pump has its own COP back");
    }

    /**
     * Hot water goes first and leaves the space heating what is left of the 3 kW the compressor takes.
     */
    @Test
    void hotWaterAndSpaceHeatingShareTheCompressor() {
        J_HeatingManagementISIE management = this.createHeatPumpHouse(0, 20);
        management.getHotWaterBuffer().f_updateAllFlows(-1, this.timeVariables);

        management.setHeatSetpoints_kW(4, 20);
        this.runTimeStep(management, 0);

        J_EAConversionHeatPump heatPump = management.getHeatPump();
        double spaceHeatingHeat_kW = (3 - 4 / hotWaterCOP_r(management)) * 3;
        assertEquals(3, heatPump.getLastFlows().get(OL_EnergyCarriers.ELECTRICITY), 1e-6);
        assertEquals(4 + spaceHeatingHeat_kW, -heatPump.getLastFlows().get(OL_EnergyCarriers.HEAT), 1e-6);
    }

    @Test
    void aSetpointThatWouldOverflowIsLoweredAndCounted() {
        J_HeatingManagementISIE management = this.createHeatPumpHouse(2, 0);

        // The hot water buffer is full: only the draw fits.
        management.setHeatSetpoints_kW(6, 0);
        this.runTimeStep(management, 0);

        assertEquals(2, -management.getHeatPump().getLastFlows().get(OL_EnergyCarriers.HEAT), 1e-6);
        assertEquals(1, management.getSetpointsLowered());
        assertEquals(1, management.getSetpointsChangedInLastTimeStep());
    }

    /**
     * With the space heating buffer full, heat above the draw goes into the RC heat battery, which then leaks.
     */
    @Test
    void heatAboveAFullBufferGoesIntoTheHeatBattery() {
        J_HeatingManagementISIE management = this.createHeatPumpHouse(0, 4);

        management.setHeatSetpoints_kW(0, 8);
        this.runTimeStep(management, 0);

        assertEquals(4, management.getSpaceHeatingBufferContent_kWh(), 1e-6);
        assertEquals(1, management.getHeatBatteryContent_kWh(), 1e-6);
        assertEquals(1.0 / 20, getLoss_kW(management.getHeatBattery()), 1e-6);
    }

    /**
     * 20 kW of space heating against 9 kW of heat pump: the buffer empties, then the house cools below its setpoint.
     * The colder it gets, the less it loses, and every timestep below the setpoint adds to the comfort deficit.
     */
    @Test
    void aHouseTheHeatPumpCannotKeepWarmCoolsAndCountsItsDeficit() {
        J_HeatingManagementISIE management = this.createHeatPumpHouse(0, 20);

        for (int step = 0; step < 4; step++) {
            this.runTimeStep(management, step);
        }

        assertEquals(0, management.getSpaceHeatingBufferContent_kWh(), 1e-6);
        assertTrue(management.getHeatBatteryContent_kWh() < 0);
        assertTrue(management.getComfortDeficit_Kh() > 0);
        assertTrue(getLoss_kW(management.getHeatBattery()) < 0);
    }

    /**
     * The space heating buffer holds 1.25e-10 kWh less than one timestep of draw, so 5e-10 kW is short: a power
     * fraction of the 9 kW heat pump that J_EAConversion counts as zero. The house covers it instead of the heat pump
     * being asked for heat it does not make.
     */
    @Test
    void heatTooSmallForTheHeatPumpComesFromTheHouse() {
        J_HeatingManagementISIE management = this.createHeatPumpHouse(0, 4);
        double bufferLeft_kWh = 1 - 1.25e-10;
        J_EAStorageHeat buffer = management.getSpaceHeatingBuffer();
        buffer.f_updateAllFlows(-(4 - bufferLeft_kWh) / timeStep_h / buffer.getCapacityHeat_kW(), this.timeVariables);

        this.runTimeStep(management, 0);

        assertEquals(0, management.getHeatPump().getLastFlows().get(OL_EnergyCarriers.HEAT), 1e-12);
        assertEquals(0, this.house.fm_currentBalanceFlows_kW.get(OL_EnergyCarriers.HEAT), 1e-12);
        assertTrue(management.getHeatBatteryContent_kWh() < 0);
    }

    @Test
    void aHybridHeatsHotWaterAndSpaceHeatingBelowTheSwitchWithItsGasBurner() {
        J_HeatingManagementISIE management = this.createHybridHouse(2, 4);
        management.setHybridCOPSwitch_r(3.5);
        management.getSpaceHeatingBuffer().f_updateAllFlows(-1, this.timeVariables);

        management.setHeatSetpoints_kW(0, 4);
        this.runTimeStep(management, 0);

        assertEquals(0, management.getHeatPump().getLastFlows().get(OL_EnergyCarriers.ELECTRICITY), tolerance);
        assertEquals(6, -management.getGasBurner().getLastFlows().get(OL_EnergyCarriers.HEAT), 1e-6);
    }

    @Test
    void aHybridAboveTheSwitchHeatsSpaceWithItsHeatPump() {
        J_HeatingManagementISIE management = this.createHybridHouse(2, 4);
        management.getSpaceHeatingBuffer().f_updateAllFlows(-1, this.timeVariables);

        management.setHeatSetpoints_kW(0, 4);
        this.runTimeStep(management, 0);

        assertEquals(4, -management.getHeatPump().getLastFlows().get(OL_EnergyCarriers.HEAT), 1e-6);
        assertEquals(2, -management.getGasBurner().getLastFlows().get(OL_EnergyCarriers.HEAT), 1e-6);
    }

    /**
     * 48 kW of hot water leaves 2 kW of the 50 kW gas burner for space heating. The heat pump makes the 9 kW it can,
     * below the switch too, and the house cools for the last 1 kW.
     */
    @Test
    void aHybridWhoseGasBurnerIsFullOfHotWaterHeatsSpaceWithItsHeatPump() {
        J_HeatingManagementISIE management = this.createHybridHouse(48, 12);
        management.setHybridCOPSwitch_r(3.5);
        management.getSpaceHeatingBuffer().f_updateAllFlows(-1, this.timeVariables);

        management.setHeatSetpoints_kW(0, 12);
        this.runTimeStep(management, 0);

        assertEquals(9, -management.getHeatPump().getLastFlows().get(OL_EnergyCarriers.HEAT), 1e-6);
        assertEquals(50, -management.getGasBurner().getLastFlows().get(OL_EnergyCarriers.HEAT), 1e-6);
        assertEquals(1, management.getSetpointsLowered());
    }

    /**
     * 45 kW of hot water in one timestep: the full 9 kWh buffer gives its 30 kW and the heat pump what its 3 kW make
     * at the COP of hot water, so the rest waits for the next timestep, where the 1.5 kWh left in the buffer gives
     * 6 kW and the heat pump makes the remainder.
     */
    @Test
    void hotWaterTheBufferAndHeatPumpCannotMakeIsDrawnInTheNextTimestep() {
        J_HeatingManagementISIE management = this.createHeatPumpHouse(drawOnlyInTheFirstTimestep(45), 0);
        J_EAProfile hotWaterDemand = management.getHotWaterDemand();
        double heatPumpHotWater_kW = 3 * hotWaterCOP_r(management);
        double deferred_kW = 45 - 30 - heatPumpHotWater_kW;

        this.runTimeStep(management, 0);
        assertEquals(heatPumpHotWater_kW, -management.getHeatPump().getLastFlows().get(OL_EnergyCarriers.HEAT), 1e-6);
        assertEquals(deferred_kW * timeStep_h, hotWaterDemand.getDeferredConsumption_kWh(), 1e-9);

        this.runTimeStep(management, 1);
        assertEquals(deferred_kW, hotWaterDemand.getLastFlows().get(OL_EnergyCarriers.HEAT), 1e-9);
        assertEquals(deferred_kW - 6, -management.getHeatPump().getLastFlows().get(OL_EnergyCarriers.HEAT), 1e-6);
        assertEquals(0, hotWaterDemand.getDeferredConsumption_kWh());
        assertEquals(45 * timeStep_h, hotWaterDemand.getEnergyUsed_kWh(), 1e-9);
    }

    @Test
    void hotWaterAboveTheGasBurnerOfAHybridIsDrawnInTheNextTimestep() {
        J_HeatingManagementISIE management = this.createHybridHouse(drawOnlyInTheFirstTimestep(60), 0);

        this.runTimeStep(management, 0);
        assertEquals(50, -management.getGasBurner().getLastFlows().get(OL_EnergyCarriers.HEAT), 1e-6);

        this.runTimeStep(management, 1);
        assertEquals(10, -management.getGasBurner().getLastFlows().get(OL_EnergyCarriers.HEAT), 1e-6);
        assertEquals(60 * timeStep_h, management.getHotWaterDemand().getEnergyUsed_kWh(), 1e-9);
    }

    @Test
    void aRapidRunStartsWithoutTheDeferredHotWaterOfTheSimulation() {
        J_HeatingManagementISIE management = this.createHeatPumpHouse(drawOnlyInTheFirstTimestep(50), 0);
        J_EAProfile hotWaterDemand = management.getHotWaterDemand();
        this.runTimeStep(management, 0);
        double deferred_kWh = hotWaterDemand.getDeferredConsumption_kWh();

        hotWaterDemand.storeStatesAndReset();
        assertEquals(0, hotWaterDemand.getDeferredConsumption_kWh());
        hotWaterDemand.restoreStates();
        assertTrue(deferred_kWh > 0);
        assertEquals(deferred_kWh, hotWaterDemand.getDeferredConsumption_kWh(), 1e-9);
    }

    /**
     * J_HeatPumpScheduler plans with the same model the house runs, so a plan that preheats the RC heat battery in the
     * cheap first hour is followed without a single change.
     */
    @Test
    void theHouseFollowsAPlanOfTheScheduler() {
        J_HeatingManagementISIE management = this.createHeatPumpHouse(2, 6);
        int timeSteps = 8;
        J_VirtualHeatChain hotWater = new J_VirtualHeatChain(9, 9, Double.POSITIVE_INFINITY, 9, filled(timeSteps, 2));
        hotWater.setCOP_r(filled(timeSteps, hotWaterCOP_r(management)));
        J_VirtualHeatChain spaceHeating = new J_VirtualHeatChain(44, 4, 20, 4, filled(timeSteps, 6));
        J_VirtualHeatPump heatPump = new J_VirtualHeatPump(
                filled(timeSteps, 9),
                filled(timeSteps, 3),
                3.0 / 20,
                List.of(hotWater, spaceHeating)
        );
        double[] priceCurve_eurpMWh = {10, 10, 10, 10, 90, 90, 90, 90};
        J_HeatPumpScheduler.scheduleWrapper(
                new double[timeSteps],
                heatPump,
                new J_VirtualMarket(priceCurve_eurpMWh, 0.0, Double.MAX_VALUE, 0.0),
                timeStep_h
        );

        for (int step = 0; step < timeSteps; step++) {
            management.setHeatSetpoints_kW(
                    heatPump.getPlannedHeat_kW(hotWater)[step],
                    heatPump.getPlannedHeat_kW(spaceHeating)[step]
            );
            this.runTimeStep(management, step);
            assertEquals(0, management.getSetpointsChangedInLastTimeStep(), "changed in timestep " + step);
        }
        assertTrue(management.getHeatBatteryContent_kWh() >= -1e-6);
    }

    @Test
    void aRapidRunKeepsItsOwnCounters() {
        J_HeatingManagementISIE management = this.createHeatPumpHouse(2, 0);
        management.setHeatSetpoints_kW(6, 0);
        this.runTimeStep(management, 0);

        management.storeStatesAndReset();
        assertEquals(0, management.getSetpointsLowered());
        management.setHeatSetpoints_kW(6, 0);
        this.runTimeStep(management, 0);
        management.setHeatSetpoints_kW(6, 0);
        this.runTimeStep(management, 1);
        management.restoreStates();

        assertEquals(1, management.getSetpointsLowered());
        assertEquals(2, management.getLastRapidRunSetpointsLowered());
    }

    @Test
    void negativeSetpointsAreRefused() {
        J_HeatingManagementISIE management = this.createHeatPumpHouse(0, 0);

        assertThrows(IllegalArgumentException.class, () -> management.setHeatSetpoints_kW(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> management.setHybridCOPSwitch_r(0));
    }

    @Test
    void aHeatBatteryWithItsAmbientAwayFromTheSetpointIsRefused() {
        J_HeatingManagementISIE management = this.createHeatPumpHouse(0, 0);
        management.getHeatBattery().updateAmbientTemperature(0);

        assertThrows(RuntimeException.class, management::initializeAssets);
    }

    private J_HeatingManagementISIE createHeatPumpHouse(double hotWaterDraw_kW, double spaceHeatingDraw_kW) {
        return this.createHeatPumpHouse(filled(timeStepsInYear(), hotWaterDraw_kW), spaceHeatingDraw_kW);
    }

    private J_HeatingManagementISIE createHeatPumpHouse(double[] hotWaterDraws_kW, double spaceHeatingDraw_kW) {
        return new J_HeatingManagementISIE(
                this.house,
                this.timeParameters,
                OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP,
                this.createHeatPump(),
                null,
                this.createWaterBuffer(9),
                this.createWaterBuffer(4),
                this.createHeatBattery(),
                this.createDemand(hotWaterDraws_kW, OL_AssetFlowCategories.hotWaterConsumption_kW),
                this.createDemand(spaceHeatingDraw_kW, OL_AssetFlowCategories.spaceHeating_kW)
        );
    }

    private J_HeatingManagementISIE createHybridHouse(double hotWaterDraw_kW, double spaceHeatingDraw_kW) {
        return this.createHybridHouse(filled(timeStepsInYear(), hotWaterDraw_kW), spaceHeatingDraw_kW);
    }

    private J_HeatingManagementISIE createHybridHouse(double[] hotWaterDraws_kW, double spaceHeatingDraw_kW) {
        return new J_HeatingManagementISIE(
                this.house,
                this.timeParameters,
                OL_GridConnectionHeatingType.HYBRID_HEATPUMP,
                this.createHeatPump(),
                new J_EAConversionGasBurner(this.owner, 50, 1.0, this.timeParameters, 60),
                null,
                this.createWaterBuffer(4),
                this.createHeatBattery(),
                this.createDemand(hotWaterDraws_kW, OL_AssetFlowCategories.hotWaterConsumption_kW),
                this.createDemand(spaceHeatingDraw_kW, OL_AssetFlowCategories.spaceHeating_kW)
        );
    }

    private J_EAConversionHeatPump createHeatPump() {
        J_EAConversionHeatPump heatPump = new J_EAConversionHeatPump(
                this.owner,
                3.0,
                0.5,
                this.timeParameters,
                50,
                10,
                0,
                1,
                OL_AmbientTempType.FIXED
        );
        heatPump.setCOP(3.0);
        return heatPump;
    }

    // Full, between 25 and 65 °C.
    private J_EAStorageHeat createWaterBuffer(double storageCapacity_kWh) {
        return new J_EAStorageHeat(
                this.owner,
                OL_EnergyAssetType.STORAGE_HEAT,
                30,
                0,
                this.timeParameters,
                65,
                25,
                65,
                65,
                storageCapacity_kWh * 3.6e6 / 40,
                OL_AmbientTempType.FIXED
        );
    }

    // Empty: at the setpoint, with 5 K of room below it.
    private J_EAStorageHeat createHeatBattery() {
        J_EAStorageHeat heatBattery = new J_EAStorageHeat(
                this.owner,
                OL_EnergyAssetType.STORAGE_HEAT,
                30,
                500,
                this.timeParameters,
                setpoint_degC,
                setpoint_degC - 5,
                setpoint_degC + 4,
                setpoint_degC,
                36e6,
                OL_AmbientTempType.FIXED
        );
        heatBattery.updateAmbientTemperature(setpoint_degC);
        return heatBattery;
    }

    private J_EAProfile createDemand(double draw_kW, OL_AssetFlowCategories assetFlowCategory) {
        return this.createDemand(filled(timeStepsInYear(), draw_kW), assetFlowCategory);
    }

    private J_EAProfile createDemand(double[] values, OL_AssetFlowCategories assetFlowCategory) {
        J_ProfilePointer profile = new J_ProfilePointer("draw", values, timeStep_h, 0, OL_ProfileUnits.KW);
        return new J_EAProfile(this.owner, OL_EnergyCarriers.HEAT, profile, assetFlowCategory, this.timeParameters);
    }

    /**
     * The draws first, as fixed assets, then the heating management; the heat of the grid connection must balance.
     */
    private void runTimeStep(J_HeatingManagementISIE management, int step) {
        this.timeVariables.updateTimeVariables(step, this.timeParameters);
        this.house.fm_currentBalanceFlows_kW.clear();
        for (J_EAProfile demand : Arrays.asList(management.getHotWaterDemand(), management.getSpaceHeatingDemand())) {
            demand.getProfilePointer().updateValue(step * timeStep_h);
            this.house.f_addFlows(demand.f_updateAllFlows(this.timeVariables), demand);
        }
        management.manageHeating(this.timeVariables);
        assertEquals(0, this.house.fm_currentBalanceFlows_kW.get(OL_EnergyCarriers.HEAT), 1e-6, "heat unbalance");
    }

    private static double hotWaterCOP_r(J_HeatingManagementISIE management) {
        J_EAConversionHeatPump heatPump = management.getHeatPump();
        return heatPump.calculateCOP(management.getHotWaterOutputTemperature_degC(), heatPump.getBaseTemperature_degC());
    }

    private static int timeStepsInYear() {
        return (int) (8760 / timeStep_h);
    }

    private static double[] drawOnlyInTheFirstTimestep(double draw_kW) {
        double[] draws_kW = new double[timeStepsInYear()];
        draws_kW[0] = draw_kW;
        return draws_kW;
    }

    private static double[] filled(int length, double value) {
        double[] values = new double[length];
        Arrays.fill(values, value);
        return values;
    }

    private static double getLoss_kW(J_EAStorageHeat storage) {
        return storage.getLossFactor_WpK() * (storage.getCurrentTemperature() - storage.getAmbientTemperature_degC()) / 1000;
    }
}
