package energy.lux.engine.managementclasses.assetmanagements.heatingmanagements;

import static com.anylogic.engine.Utilities.traceln;

import com.fasterxml.jackson.annotation.*;
import energy.lux.engine.dataclasses.J_FlowPacket;
import energy.lux.engine.dataclasses.J_HeatingPreferences;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_AmbientTempType;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.utils.DoubleCompare;
import java.util.Arrays;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/**
 * Heating of an ISIE house: one heat pump (or hybrid heat pump) that fills two chains of heat stores. The hot water
 * chain is the hot water buffer, which the hot water profile draws from. The space heating chain is the space heating
 * buffer followed by the RC heat battery, a J_EAStorageHeat that holds the heat of the house above its setpoint and
 * which the space heating profile draws from. A hybrid has no hot water buffer: its gas burner heats the hot water in
 * the timestep it is drawn.
 * <p>
 * The ISIE aggregator sets the heat into each chain per timestep. Each timestep, after the profiles have run, a safety
 * rule moves a setpoint that would leave a chain below empty or overflow it, and counts that as a change. Heat that is
 * left over in the space heating chain fills the buffer before the RC heat battery, and the draw empties the RC heat
 * battery first, so the RC heat battery only holds heat when the buffer is full, and only runs below its setpoint once
 * the buffer is empty. J_HeatPumpScheduler plans with that same order.
 * <p>
 * Hot water that the hot water buffer and the heat pump, or the gas burner of a hybrid, cannot make in its timestep is
 * drawn in the next one.
 * <p>
 * Content is counted from empty: a water buffer from its minimum temperature, the RC heat battery from its setpoint.
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public class J_HeatingManagementISIE implements I_HeatingManagement {
    // A setpoint counts as changed when the house moves it by more than this much heat over a timestep, so rounding
    // between the plan and the stores does not count.
    private static final double setpointChangeTolerance_kWh = 0.001;
    // Hot water deferred by less than this is rounding between the stores and the heat pump, not worth a warning.
    private static final double hotWaterShortTolerance_kW = 1e-6;

    private boolean isInitialized = false;
    private GridConnection gridConnection;
    private J_TimeParameters timeParameters;
    private List<OL_GridConnectionHeatingType> validHeatingTypes = Arrays.asList(
            OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP,
            OL_GridConnectionHeatingType.HYBRID_HEATPUMP
    );
    private OL_GridConnectionHeatingType currentHeatingType;
    private J_HeatingPreferences heatingPreferences;

    @Getter
    private J_EAConversionHeatPump heatPump;
    @Getter
    private J_EAConversionGasBurner gasBurner;
    @Getter
    private J_EAStorageHeat hotWaterBuffer;
    @Getter
    private J_EAStorageHeat spaceHeatingBuffer;
    @Getter
    private J_EAStorageHeat heatBattery;
    @Getter
    private J_EAProfile hotWaterDemand;
    @Getter
    private J_EAProfile spaceHeatingDemand;

    // False for a house without a dynamic contract: the aggregator does not plan it, and the safety rule alone then
    // heats just in time.
    @Getter
    @Setter
    private boolean plannedByAggregator = true;
    // Below this COP a hybrid heats with its gas burner. The aggregator sets its own value here.
    @Getter
    private double hybridCOPSwitch_r = 3.0;

    private double hotWaterSetpoint_kW = 0;
    private double spaceHeatingSetpoint_kW = 0;
    private boolean setpointsReceived = false;
    @Getter
    private boolean lastTimeStepPlanned = false;
    @Getter
    private int setpointsChangedInLastTimeStep = 0;
    private boolean hotWaterDeferralWarnedAbout = false;

    // Since the start of the simulation, or of the rapid run while one runs.
    @Getter
    private int setpointsRaised = 0;
    @Getter
    private int setpointsLowered = 0;
    @Getter
    private double comfortDeficit_Kh = 0;
    @Getter
    private int lastRapidRunSetpointsRaised = 0;
    @Getter
    private int lastRapidRunSetpointsLowered = 0;
    @Getter
    private double lastRapidRunComfortDeficit_Kh = 0;

    // Stored states
    private double hotWaterSetpointStored_kW;
    private double spaceHeatingSetpointStored_kW;
    private boolean setpointsReceivedStored;
    private int setpointsRaisedStored;
    private int setpointsLoweredStored;
    private double comfortDeficitStored_Kh;

    private record SpaceHeatingFlows(double buffer_kW, double heatBattery_kW) {}

    /**
     * Empty constructor for serialization
     */
    public J_HeatingManagementISIE() {
    }

    /**
     * The assets by role, as the loader knows them; the grid connection holds three heat stores but has room for one.
     *
     * @param gasBurner      null for a house with a full heat pump
     * @param hotWaterBuffer null for a hybrid
     * @param hotWaterDemand null for a house without hot water use
     */
    public J_HeatingManagementISIE(
            GridConnection gridConnection,
            J_TimeParameters timeParameters,
            OL_GridConnectionHeatingType heatingType,
            J_EAConversionHeatPump heatPump,
            J_EAConversionGasBurner gasBurner,
            J_EAStorageHeat hotWaterBuffer,
            J_EAStorageHeat spaceHeatingBuffer,
            J_EAStorageHeat heatBattery,
            J_EAProfile hotWaterDemand,
            J_EAProfile spaceHeatingDemand
    ) {
        this.gridConnection = gridConnection;
        this.timeParameters = timeParameters;
        this.currentHeatingType = heatingType;
        this.heatPump = heatPump;
        this.gasBurner = gasBurner;
        this.hotWaterBuffer = hotWaterBuffer;
        this.spaceHeatingBuffer = spaceHeatingBuffer;
        this.heatBattery = heatBattery;
        this.hotWaterDemand = hotWaterDemand;
        this.spaceHeatingDemand = spaceHeatingDemand;
    }

    /**
     * The heat into each chain in the next timestep. Without a call the house heats just in time.
     */
    public void setHeatSetpoints_kW(double hotWaterSetpoint_kW, double spaceHeatingSetpoint_kW) {
        if (hotWaterSetpoint_kW < 0 || spaceHeatingSetpoint_kW < 0) {
            throw new IllegalArgumentException(String.format(
                    "A heat pump cannot take heat out of a chain, got %s kW hot water and %s kW space heating",
                    hotWaterSetpoint_kW,
                    spaceHeatingSetpoint_kW
            ));
        }
        this.hotWaterSetpoint_kW = hotWaterSetpoint_kW;
        this.spaceHeatingSetpoint_kW = spaceHeatingSetpoint_kW;
        this.setpointsReceived = true;
    }

    public void setHybridCOPSwitch_r(double hybridCOPSwitch_r) {
        if (!(hybridCOPSwitch_r > 0)) {
            throw new IllegalArgumentException("The COP switch of a hybrid must be above 0, got " + hybridCOPSwitch_r);
        }
        this.hybridCOPSwitch_r = hybridCOPSwitch_r;
    }

    public void manageHeating(J_TimeVariables timeVariables) {
        if (!this.isInitialized) {
            this.initializeAssets();
        }
        double timeStep_h = this.timeParameters.getTimeStep_h();
        double hotWaterDraw_kW = getDraw_kW(this.hotWaterDemand);
        double spaceHeatingDraw_kW = getDraw_kW(this.spaceHeatingDemand);
        this.lastTimeStepPlanned = this.setpointsReceived;
        this.setpointsChangedInLastTimeStep = 0;

        double spaceHeatingHeat_kW = this.followSpaceHeatingSetpoint_kW(spaceHeatingDraw_kW, timeStep_h);
        if (this.isHybrid()) {
            spaceHeatingHeat_kW = this.heatHybrid(spaceHeatingHeat_kW, hotWaterDraw_kW, timeVariables);
        } else {
            double hotWaterHeat_kW = this.followHotWaterSetpoint_kW(hotWaterDraw_kW, timeStep_h);
            spaceHeatingHeat_kW = this.heatWithHeatPump(hotWaterHeat_kW, spaceHeatingHeat_kW, hotWaterDraw_kW, timeVariables);
        }
        this.operateSpaceHeatingChain(spaceHeatingHeat_kW, spaceHeatingDraw_kW, timeVariables);
        this.countSetpointChange(this.spaceHeatingSetpoint_kW, spaceHeatingHeat_kW, timeStep_h);
        this.addComfortDeficit(timeStep_h);
        this.clearSetpoints();
    }

    public boolean isHybrid() {
        return this.currentHeatingType == OL_GridConnectionHeatingType.HYBRID_HEATPUMP;
    }

    public double getHotWaterContent_kWh() {
        return this.hotWaterBuffer == null ? 0 : this.hotWaterBuffer.getRemainingHeatStorageHeat_kWh();
    }

    public double getSpaceHeatingBufferContent_kWh() {
        return this.spaceHeatingBuffer.getRemainingHeatStorageHeat_kWh();
    }

    // Negative while the house is below its setpoint.
    public double getHeatBatteryContent_kWh() {
        return (this.heatBattery.getCurrentTemperature() - this.heatBattery.getSetTemperature_degC())
                * this.heatBattery.getHeatCapacity_JpK() / 3.6e6;
    }

    public double getHeatBatteryCapacity_kWh() {
        return (this.heatBattery.getMaxTemperature_degC() - this.heatBattery.getSetTemperature_degC())
                * this.heatBattery.getHeatCapacity_JpK() / 3.6e6;
    }

    // With the ambient at the setpoint, loss / content = lossFactor * 3600 / heatCapacity.
    public double getHeatBatteryTimeConstant_h() {
        if (this.heatBattery.getLossFactor_WpK() == 0) {
            return Double.POSITIVE_INFINITY;
        }
        return this.heatBattery.getHeatCapacity_JpK() / (3600 * this.heatBattery.getLossFactor_WpK());
    }

    /**
     * The heat pump heats the hot water buffer up to its maximum temperature, which is hotter than it heats the space
     * heating, so hot water has a COP of its own. Space heating takes the output temperature of the heat pump itself.
     */
    public double getHotWaterOutputTemperature_degC() {
        return this.hotWaterBuffer.getMaxTemperature_degC();
    }

    private double getHotWaterCOP_r() {
        return this.heatPump.calculateCOP(this.getHotWaterOutputTemperature_degC(), this.heatPump.getBaseTemperature_degC());
    }

    /**
     * Below the COP switch the heat pump of a hybrid does not run; a full heat pump always may.
     */
    public boolean heatPumpMayRun(double COP_r) {
        return !this.isHybrid() || COP_r >= this.hybridCOPSwitch_r;
    }

    private double followHotWaterSetpoint_kW(double hotWaterDraw_kW, double timeStep_h) {
        double heat_kW = this.followSetpoint_kW(
                this.hotWaterSetpoint_kW,
                hotWaterDraw_kW,
                this.getHotWaterContent_kWh(),
                this.hotWaterBuffer.getStorageCapacity_kWh(),
                getLoss_kW(this.hotWaterBuffer),
                timeStep_h
        );
        return Math.min(heat_kW, hotWaterDraw_kW + this.hotWaterBuffer.getCapacityHeat_kW());
    }

    private double followSpaceHeatingSetpoint_kW(double spaceHeatingDraw_kW, double timeStep_h) {
        double heat_kW = this.followSetpoint_kW(
                this.spaceHeatingSetpoint_kW,
                spaceHeatingDraw_kW,
                this.getSpaceHeatingBufferContent_kWh() + this.getHeatBatteryContent_kWh(),
                this.spaceHeatingBuffer.getStorageCapacity_kWh() + this.getHeatBatteryCapacity_kWh(),
                getLoss_kW(this.spaceHeatingBuffer) + getLoss_kW(this.heatBattery),
                timeStep_h
        );
        return this.limitToSpaceHeatingStoragePower_kW(heat_kW, spaceHeatingDraw_kW, timeStep_h);
    }

    /**
     * The safety rule: raise the heat when the chain would end the timestep below empty, lower it when the chain
     * would overflow.
     */
    private double followSetpoint_kW(
            double setpoint_kW,
            double draw_kW,
            double content_kWh,
            double capacity_kWh,
            double loss_kW,
            double timeStep_h
    ) {
        double leastHeat_kW = draw_kW + loss_kW - content_kWh / timeStep_h;
        double mostHeat_kW = draw_kW + loss_kW + (capacity_kWh - content_kWh) / timeStep_h;
        return Math.max(0, Math.min(Math.max(setpoint_kW, leastHeat_kW), mostHeat_kW));
    }

    /**
     * A store whose capacityHeat_kW is exceeded would take less than asked and break the heat balance. The heat pump
     * can make more than its rated heat at a high COP, so that limit can be reached when it charges the chain.
     */
    private double limitToSpaceHeatingStoragePower_kW(double heat_kW, double draw_kW, double timeStep_h) {
        for (int attempt = 0; attempt < 3; attempt++) {
            SpaceHeatingFlows flows = this.splitSpaceHeating(heat_kW, draw_kW, timeStep_h);
            double excess_kW = Math.max(
                    flows.buffer_kW() - this.spaceHeatingBuffer.getCapacityHeat_kW(),
                    flows.heatBattery_kW() - this.heatBattery.getCapacityHeat_kW()
            );
            if (excess_kW <= 0) {
                return heat_kW;
            }
            heat_kW = Math.max(0, heat_kW - excess_kW);
        }
        return heat_kW;
    }

    /**
     * The hot water of a hybrid comes from the gas burner, as does space heating when the COP is below the switch or
     * the heat pump is at its capacity. When hot water takes so much of the gas burner that it cannot make the rest,
     * the heat pump makes what it can of that rest, also below the COP switch, and the house cools for what is left.
     *
     * @return the heat into the space heating chain
     */
    private double heatHybrid(double spaceHeatingHeat_kW, double hotWaterDraw_kW, J_TimeVariables timeVariables) {
        hotWaterDraw_kW -= this.deferHotWater_kW(hotWaterDraw_kW - this.gasBurner.getOutputCapacity_kW());
        double heatPumpCapacity_kW = this.heatPump.getOutputCapacity_kW();
        double heatPumpHeat_kW = this.heatPumpMayRun(this.heatPump.getCOP())
                ? Math.min(spaceHeatingHeat_kW, heatPumpCapacity_kW)
                : 0;
        double gasBurnerRoom_kW = this.getGasBurnerRoomForSpaceHeating_kW(hotWaterDraw_kW);
        double gasBurnerSpaceHeating_kW = Math.min(spaceHeatingHeat_kW - heatPumpHeat_kW, gasBurnerRoom_kW);
        double rest_kW = spaceHeatingHeat_kW - heatPumpHeat_kW - gasBurnerSpaceHeating_kW;
        heatPumpHeat_kW += Math.min(rest_kW, heatPumpCapacity_kW - heatPumpHeat_kW);
        heatPumpHeat_kW = heatConverterMakes_kW(this.heatPump, heatPumpHeat_kW);
        double gasBurnerHeat_kW = heatConverterMakes_kW(
                this.gasBurner,
                Math.min(hotWaterDraw_kW + gasBurnerSpaceHeating_kW, this.gasBurner.getOutputCapacity_kW())
        );
        if (gasBurnerHeat_kW == 0) {
            gasBurnerSpaceHeating_kW = 0;
        }
        this.operateHeatPump(heatPumpHeat_kW, timeVariables);
        this.gridConnection.f_updateFlexAssetFlows(
                this.gasBurner,
                gasBurnerHeat_kW / this.gasBurner.getOutputCapacity_kW(),
                timeVariables
        );
        return heatPumpHeat_kW + gasBurnerSpaceHeating_kW;
    }

    private double getGasBurnerRoomForSpaceHeating_kW(double hotWaterDraw_kW) {
        return Math.max(0, this.gasBurner.getOutputCapacity_kW() - hotWaterDraw_kW);
    }

    /**
     * When the heat pump cannot make both, hot water goes first: the hot water buffer cannot run below empty, while the
     * house can cool below its setpoint. Both share the electricity the compressor can take, each at its own COP.
     *
     * @return the heat that is left for the space heating chain
     */
    private double heatWithHeatPump(
            double hotWaterHeat_kW,
            double spaceHeatingHeat_kW,
            double hotWaterDraw_kW,
            J_TimeVariables timeVariables
    ) {
        double timeStep_h = this.timeParameters.getTimeStep_h();
        double hotWaterCOP_r = this.getHotWaterCOP_r();
        double maxElectricity_kW = this.heatPump.getInputCapacity_kW();
        hotWaterHeat_kW = Math.min(hotWaterHeat_kW, maxElectricity_kW * hotWaterCOP_r);
        double spaceHeatingRoom_kW = (maxElectricity_kW - hotWaterHeat_kW / hotWaterCOP_r) * this.heatPump.getCOP();
        spaceHeatingHeat_kW = Math.max(0, Math.min(spaceHeatingHeat_kW, spaceHeatingRoom_kW));
        if (heatConverterMakes_kW(this.heatPump, hotWaterHeat_kW + spaceHeatingHeat_kW) == 0) {
            hotWaterHeat_kW = 0;
            spaceHeatingHeat_kW = 0;
        }
        hotWaterDraw_kW -= this.deferHotWater_kW(this.getHotWaterTheBufferCannotGive_kW(hotWaterHeat_kW, hotWaterDraw_kW, timeStep_h));
        this.operateHeatPump(hotWaterHeat_kW, hotWaterCOP_r, spaceHeatingHeat_kW, timeVariables);
        this.gridConnection.f_updateFlexAssetFlows(
                this.hotWaterBuffer,
                (hotWaterHeat_kW - hotWaterDraw_kW) / this.hotWaterBuffer.getCapacityHeat_kW(),
                timeVariables
        );
        this.countSetpointChange(this.hotWaterSetpoint_kW, hotWaterHeat_kW, timeStep_h);
        return spaceHeatingHeat_kW;
    }

    /**
     * On top of the heat, the buffer can give what it holds above empty, at most its capacityHeat_kW. J_EAStorageHeat
     * and J_EAFlex would clamp a larger draw, which would leave the heat of the grid connection unbalanced.
     */
    private double getHotWaterTheBufferCannotGive_kW(double hotWaterHeat_kW, double hotWaterDraw_kW, double timeStep_h) {
        double bufferCanGive_kW = Math.min(
                this.getHotWaterContent_kWh() / timeStep_h - getLoss_kW(this.hotWaterBuffer),
                this.hotWaterBuffer.getCapacityHeat_kW()
        );
        return Math.max(0, hotWaterDraw_kW - hotWaterHeat_kW - bufferCanGive_kW);
    }

    /**
     * Hot water that cannot be made now is drawn in the next timestep instead, as a bath fills more slowly. A buffer
     * cannot run below empty to make it, because a tank that runs out delivers lukewarm water and refills with cold
     * water: nothing would ever pay the heat back. A few hot water profiles draw more in one timestep than a full buffer
     * and the heat pump together can make.
     *
     * @return the draw taken out of this timestep
     */
    private double deferHotWater_kW(double undelivered_kW) {
        if (undelivered_kW <= 0) {
            return 0;
        }
        this.warnOnceAboutDeferredHotWater(undelivered_kW);
        J_FlowPacket deferred = this.hotWaterDemand.deferConsumption(undelivered_kW);
        this.gridConnection.f_removeFlows(deferred, this.hotWaterDemand);
        return deferred.energyUse_kW;
    }

    private void warnOnceAboutDeferredHotWater(double undelivered_kW) {
        if (!this.hotWaterDeferralWarnedAbout && undelivered_kW > hotWaterShortTolerance_kW) {
            this.hotWaterDeferralWarnedAbout = true;
            traceln(
                    "Warning! The heating of grid connection %s cannot make %s kW of the hot water in time, so it is drawn in the next timestep",
                    this.gridConnection.p_gridConnectionID,
                    undelivered_kW
            );
        }
    }

    /**
     * J_EAConversion makes nothing at a power fraction that DoubleCompare counts as zero, while GridConnection checks
     * the heat balance in kW. Heat asked below that fraction, a few nW when a store is almost exactly empty, would go
     * missing from the balance. It is not asked at all: the space heating chain covers it, as the RC heat battery may
     * run below its setpoint.
     */
    private static double heatConverterMakes_kW(J_EAConversion converter, double heat_kW) {
        return DoubleCompare.equalsZero(heat_kW / converter.getOutputCapacity_kW()) ? 0 : heat_kW;
    }

    /**
     * J_EAConversionHeatPump makes all its heat at one COP. So for this timestep it gets the COP at which the heat of
     * both chains takes the electricity they need together, and its own COP back once it has run.
     */
    private void operateHeatPump(
            double hotWaterHeat_kW,
            double hotWaterCOP_r,
            double spaceHeatingHeat_kW,
            J_TimeVariables timeVariables
    ) {
        double heat_kW = hotWaterHeat_kW + spaceHeatingHeat_kW;
        if (hotWaterHeat_kW <= 0) {
            this.operateHeatPump(heat_kW, timeVariables);
            return;
        }
        double spaceHeatingCOP_r = this.heatPump.getCOP();
        double electricity_kW = hotWaterHeat_kW / hotWaterCOP_r + spaceHeatingHeat_kW / spaceHeatingCOP_r;
        this.heatPump.setCOP(heat_kW / electricity_kW);
        this.operateHeatPump(heat_kW, timeVariables);
        this.heatPump.setCOP(spaceHeatingCOP_r);
    }

    private void operateHeatPump(double heat_kW, J_TimeVariables timeVariables) {
        double powerFraction_fr = heat_kW > 0 ? heat_kW / this.heatPump.getOutputCapacity_kW() : 0;
        this.gridConnection.f_updateFlexAssetFlows(this.heatPump, powerFraction_fr, timeVariables);
    }

    private void operateSpaceHeatingChain(double heat_kW, double draw_kW, J_TimeVariables timeVariables) {
        SpaceHeatingFlows flows = this.splitSpaceHeating(heat_kW, draw_kW, this.timeParameters.getTimeStep_h());
        this.gridConnection.f_updateFlexAssetFlows(
                this.spaceHeatingBuffer,
                flows.buffer_kW() / this.spaceHeatingBuffer.getCapacityHeat_kW(),
                timeVariables
        );
        this.gridConnection.f_updateFlexAssetFlows(
                this.heatBattery,
                flows.heatBattery_kW() / this.heatBattery.getCapacityHeat_kW(),
                timeVariables
        );
    }

    /**
     * The content of the chain at the end of the timestep, put back in the order the chain fills: the buffer up to its
     * capacity, the rest in the RC heat battery, or all of it in the RC heat battery when it is below empty. A store's
     * flow is its change in content plus its own loss, which J_EAStorageHeat subtracts again.
     */
    private SpaceHeatingFlows splitSpaceHeating(double heat_kW, double draw_kW, double timeStep_h) {
        double bufferContent_kWh = this.getSpaceHeatingBufferContent_kWh();
        double heatBatteryContent_kWh = this.getHeatBatteryContent_kWh();
        double bufferLoss_kW = getLoss_kW(this.spaceHeatingBuffer);
        double heatBatteryLoss_kW = getLoss_kW(this.heatBattery);
        double content_kWh = bufferContent_kWh
                + heatBatteryContent_kWh
                + (heat_kW - draw_kW - bufferLoss_kW - heatBatteryLoss_kW) * timeStep_h;
        double newBufferContent_kWh = Math.max(0, Math.min(content_kWh, this.spaceHeatingBuffer.getStorageCapacity_kWh()));
        double newHeatBatteryContent_kWh = content_kWh - newBufferContent_kWh;
        return new SpaceHeatingFlows(
                (newBufferContent_kWh - bufferContent_kWh) / timeStep_h + bufferLoss_kW,
                (newHeatBatteryContent_kWh - heatBatteryContent_kWh) / timeStep_h + heatBatteryLoss_kW
        );
    }

    // As J_EAStorageHeat works it out at the start of its operate.
    private static double getLoss_kW(J_EAStorageHeat storage) {
        return storage.getLossFactor_WpK() * (storage.getCurrentTemperature() - storage.getAmbientTemperature_degC()) / 1000;
    }

    private static double getDraw_kW(J_EAProfile demand) {
        return demand == null ? 0 : demand.getLastFlows().get(OL_EnergyCarriers.HEAT);
    }

    // Only a house that follows a plan can drift from it.
    private void countSetpointChange(double setpoint_kW, double heat_kW, double timeStep_h) {
        if (!this.setpointsReceived || Math.abs(heat_kW - setpoint_kW) * timeStep_h <= setpointChangeTolerance_kWh) {
            return;
        }
        this.setpointsChangedInLastTimeStep++;
        if (heat_kW > setpoint_kW) {
            this.setpointsRaised++;
        } else {
            this.setpointsLowered++;
        }
    }

    private void addComfortDeficit(double timeStep_h) {
        double belowSetpoint_K = this.heatBattery.getSetTemperature_degC() - this.heatBattery.getCurrentTemperature();
        if (belowSetpoint_K > 0) {
            this.comfortDeficit_Kh += belowSetpoint_K * timeStep_h;
        }
    }

    private void clearSetpoints() {
        this.hotWaterSetpoint_kW = 0;
        this.spaceHeatingSetpoint_kW = 0;
        this.setpointsReceived = false;
    }

    public void initializeAssets() {
        if (!this.validHeatingTypes.contains(this.currentHeatingType)) {
            throw new RuntimeException(this.getClass() + " does not support heating type: " + this.currentHeatingType);
        }
        if (this.heatPump == null || this.spaceHeatingBuffer == null || this.heatBattery == null) {
            throw new RuntimeException(
                    this.getClass() + " requires a heat pump, a space heating buffer and an RC heat battery"
            );
        }
        if (this.isHybrid()) {
            this.assertHybridAssets();
        } else {
            this.assertHeatPumpAssets();
        }
        this.assertHeatBattery();
        this.warnAboutLossyWaterBuffers();
        if (this.heatingPreferences == null) {
            this.heatingPreferences = new J_HeatingPreferences();
        }
        this.isInitialized = true;
    }

    private void assertHybridAssets() {
        if (this.gasBurner == null) {
            throw new RuntimeException(this.getClass() + " requires a gas burner for a hybrid heat pump");
        }
        if (this.hotWaterBuffer != null) {
            throw new RuntimeException(
                    this.getClass() + " does not implement a hot water buffer for a hybrid: its gas burner heats the hot water"
            );
        }
    }

    private void assertHeatPumpAssets() {
        if (this.hotWaterBuffer == null) {
            throw new RuntimeException(this.getClass() + " requires a hot water buffer for a full heat pump");
        }
        if (this.gasBurner != null) {
            throw new RuntimeException(this.getClass() + " does not implement a gas burner next to a full heat pump");
        }
    }

    /**
     * The losses of the RC heat battery stand for the heat the house loses above its setpoint, so they must be
     * measured from the setpoint. GridConnection treats a BUILDINGTHERMALS store as its RC model.
     */
    private void assertHeatBattery() {
        if (this.heatBattery.getEAType() == OL_EnergyAssetType.BUILDINGTHERMALS) {
            throw new RuntimeException(this.getClass() + " requires an RC heat battery that is not BUILDINGTHERMALS");
        }
        if (this.heatBattery.getAmbientTempType() != OL_AmbientTempType.FIXED
                || this.heatBattery.getAmbientTemperature_degC() != this.heatBattery.getSetTemperature_degC()) {
            throw new RuntimeException(String.format(
                    "%s requires the RC heat battery of grid connection %s to have a FIXED ambient temperature at its setpoint of %s °C, got %s at %s °C",
                    this.getClass(),
                    this.gridConnection.p_gridConnectionID,
                    this.heatBattery.getSetTemperature_degC(),
                    this.heatBattery.getAmbientTempType(),
                    this.heatBattery.getAmbientTemperature_degC()
            ));
        }
    }

    // The house follows the losses of its buffers, but J_HeatPumpScheduler plans water buffers as lossless.
    private void warnAboutLossyWaterBuffers() {
        for (J_EAStorageHeat buffer : Arrays.asList(this.hotWaterBuffer, this.spaceHeatingBuffer)) {
            if (buffer != null && buffer.getLossFactor_WpK() > 0) {
                traceln(
                        "Warning! A water buffer of grid connection %s loses heat, which the ISIE aggregator does not plan for",
                        this.gridConnection.p_gridConnectionID
                );
            }
        }
    }

    public List<OL_GridConnectionHeatingType> getValidHeatingTypes() {
        return this.validHeatingTypes;
    }

    public OL_GridConnectionHeatingType getCurrentHeatingType() {
        return this.currentHeatingType;
    }

    public void setHeatingPreferences(J_HeatingPreferences heatingPreferences) {
        this.heatingPreferences = heatingPreferences;
    }

    public J_HeatingPreferences getHeatingPreferences() {
        return this.heatingPreferences;
    }

    // Store and reset states
    public void storeStatesAndReset() {
        this.hotWaterSetpointStored_kW = this.hotWaterSetpoint_kW;
        this.spaceHeatingSetpointStored_kW = this.spaceHeatingSetpoint_kW;
        this.setpointsReceivedStored = this.setpointsReceived;
        this.setpointsRaisedStored = this.setpointsRaised;
        this.setpointsLoweredStored = this.setpointsLowered;
        this.comfortDeficitStored_Kh = this.comfortDeficit_Kh;
        this.clearSetpoints();
        this.setpointsRaised = 0;
        this.setpointsLowered = 0;
        this.comfortDeficit_Kh = 0;
    }

    public void restoreStates() {
        this.hotWaterSetpoint_kW = this.hotWaterSetpointStored_kW;
        this.spaceHeatingSetpoint_kW = this.spaceHeatingSetpointStored_kW;
        this.setpointsReceived = this.setpointsReceivedStored;
        this.lastRapidRunSetpointsRaised = this.setpointsRaised;
        this.lastRapidRunSetpointsLowered = this.setpointsLowered;
        this.lastRapidRunComfortDeficit_Kh = this.comfortDeficit_Kh;
        this.setpointsRaised = this.setpointsRaisedStored;
        this.setpointsLowered = this.setpointsLoweredStored;
        this.comfortDeficit_Kh = this.comfortDeficitStored_Kh;
    }

    @Override
    public String toString() {
        return super.toString();
    }
}
