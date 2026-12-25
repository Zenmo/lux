package energy.lux.engine.managementclasses.assetmanagements.heatingmanagements;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.optionlists.*;
import java.util.*;

/**
 * HeatingManagementHeatpumpOffPeak
 */
public class HeatingManagementHeatpumpOffPeak implements I_HeatingManagement {
    private boolean isInitialized = false;
    private GridConnection gc;
    private TimeParameters timeParameters;
    private List<OL_GridConnectionHeatingType> validHeatingTypes =
            Arrays.asList(OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP);
    private OL_GridConnectionHeatingType currentHeatingType;
    private EABuilding building;
    private EAConversion heatingAsset;
    private EAConversionAirConditioner airConditioner;
    private HeatingPreferences heatingPreferences;
    private EAStorageHeat hotWaterBuffer;
    private List<EAProduction> ptAssets;
    private boolean hasPT = false;
    private boolean hasHotWaterBuffer = false;
    // PI control gains
    private double proportionalGain_kWpDegC = 1 * 1;
    private double integralGain_kWphDegC = 0.1 * 2;
    private double integralState_hDegC = 0;
    private double integralStateAirConditioner_hDegC = 0;
    private boolean airConditionerActive = false;
    // Temperature setpoint low pass filter
    private double filteredCurrentSetpoint_degC;
    private double setpointFilterTimeScale_h = 2.0;
    // Smooth in X hours
    // Off peak management
    private double preHeatDuration_hr = 2;
    // Amount of hours that the heatpump has to reach the
    // requiredTemperatureAtStartOfReducedHeatingInterval_degC
    private double requiredTemperatureAtStartOfReducedHeatingInterval_degC = 20;
    // Temperature setpoint in degrees Celsius that the heatpump will have in the
    // preheatduration time
    private double startTimeOfReducedHeatingInterval_hr = 16;
    // Hour of the day
    private double endTimeOfReducedHeatingInterval_hr = 21;
    // Hour of the day -> CAN NOT BE THE SAME AS THE START TIME
    private double reducedHeatingIntervalLength_hr =
            (endTimeOfReducedHeatingInterval_hr - startTimeOfReducedHeatingInterval_hr + 24) % 24;
    private double averageTemperature24h_degC = 10;
    // 10 degrees is a 'safe' starting point, will not trigger no-heating-day.
    // Stored
    private double storedIntegralState_hDegC;
    private double storedIntegralStateAirConditioner_hDegC;
    private double storedFilteredCurrentSetpoint_degC;
    private double storedRequiredTemperatureAtStartOfReducedHeatingInterval_degC;
    private boolean airConditionerActiveStored = false;

    /**
     * Default constructor
     */
    public HeatingManagementHeatpumpOffPeak() {
    }

    public HeatingManagementHeatpumpOffPeak(
            GridConnection gc,
            TimeParameters timeParameters,
            OL_GridConnectionHeatingType heatingType
    ) {
        this.gc = gc;
        this.timeParameters = timeParameters;
        this.currentHeatingType = heatingType;
    }

    public void manageHeating(TimeVariables timeVariables) {
        if (!isInitialized) {
            this.initializeAssets();
            calculatePreHeatParameters(timeVariables);
        }
        double time_h = timeVariables.getTime_h();
        double timeOfDay_h = timeVariables.getTimeOfDay_h();
        // Calculate preheat paramters for the next reduced heating interval
        if (timeOfDay_h == endTimeOfReducedHeatingInterval_hr) {
            calculatePreHeatParameters(timeVariables);
        }

        double hotWaterDemand_kW = gc.domesticHotWaterAsset != null ? gc.domesticHotWaterAsset.getLastFlows().get(OL_EnergyCarriers.HEAT) : 0;
        double ptAssetPower_kW =
                ptAssets != null ? sum(ptAssets, pt -> pt.getLastFlows().get(OL_EnergyCarriers.HEAT)) : 0;
        double additionalHeatDemand_kW =
                (gc.currentBalanceFlowsMap_kW.get(OL_EnergyCarriers.HEAT) - hotWaterDemand_kW + (-ptAssetPower_kW));

        double currentHeatDemand_kW = additionalHeatDemand_kW;
        double availableAssetPowerForHotWater_kWth = heatingAsset.getOutputCapacity_kW() - additionalHeatDemand_kW;
        // Manage hot water if additional systems are present
        if (this.hasPT) {
            // Adjust the hot water and overall heat demand with the buffer and pt
            double remainingHotWaterDemand_kW = HeatingFunctionLibrary.managePTAndHotWaterHeatBuffer(
                    hotWaterBuffer,
                    ptAssets,
                    hotWaterDemand_kW,
                    timeVariables,
                    // This function updates the buffer and curtails PT if needed -> current
                    gc
            );
            // balanceflow is updated accordingly.
            currentHeatDemand_kW += remainingHotWaterDemand_kW;
        } else if (this.hasHotWaterBuffer) {
            double heatDemandFromHeatingAssetForHotWater_kW = HeatingFunctionLibrary.manageHotWaterHeatBuffer(
                    this.hotWaterBuffer,
                    hotWaterDemand_kW,
                    availableAssetPowerForHotWater_kWth,
                    timeParameters.getTimeStep_h(),
                    timeVariables,
                    gc
            );
            currentHeatDemand_kW += heatDemandFromHeatingAssetForHotWater_kW;
        } else {
            currentHeatDemand_kW += hotWaterDemand_kW;
        }

        HeatingFunctionLibrary.setWindowVentilation_fr(this.building, heatingPreferences.getWindowOpenSetpoint_degc());
        // Stookdagen approximation > boven 18 graden is niet verwarmen
        if (timeVariables.getTimeOfDay_h() == 0.0) {
            this.averageTemperature24h_degC = gc.energyModel.ambientTemperatureProfileForecaster_degC.getForecast();
        }
        double currentSetpoint_degC;
        if (this.averageTemperature24h_degC > HeatingFunctionLibrary.heatingDaysAverageTemperatureThreshold_degC) {
            // If avg temperature is high enough, keep setpoint
            // at nighttime setpoint.
            currentSetpoint_degC = heatingPreferences.getNightTimeSetPoint_degC();
            double buildingTemperature_degC = building.getCurrentTemperature();
            if (this.airConditioner != null
                    && buildingTemperature_degC > heatingPreferences.getMaximumComfortTemperature_degC()
                    && !airConditionerActive) {
                airConditionerActive = true;
            }
        } else {
            // Determine if time is in reduced Heating interval
            boolean timeIsInReducedHeatingInterval =
                    ((timeOfDay_h - startTimeOfReducedHeatingInterval_hr + 24) % 24) < reducedHeatingIntervalLength_hr;
            boolean timeIsInPreheatInterval =
                    ((timeOfDay_h - (startTimeOfReducedHeatingInterval_hr - preHeatDuration_hr) + 24) % 24) < preHeatDuration_hr;

            double startTimePreheatTime_hr = startTimeOfReducedHeatingInterval_hr - preHeatDuration_hr;
            // Get the current temperature setpoint dependend on day/night time and noheat/preheat
            // interval settings
            currentSetpoint_degC = heatingPreferences.getDayTimeSetPoint_degC();
            if (timeIsInPreheatInterval) {
                // During preheat interval, raise the setpoint temperature step
                // by step, to prevent overreaction by the controller
                currentSetpoint_degC = this.requiredTemperatureAtStartOfReducedHeatingInterval_degC;
            } else if (timeIsInReducedHeatingInterval) {
                currentSetpoint_degC = heatingPreferences
                    // -> prevents fast response during interval if
                    .getMinimumComfortTemperature_degC();
                // min comfort is breached
                if (startTimeOfReducedHeatingInterval_hr == timeOfDay_h) {
                    // Reset I state at the start of no heating interval to reset the controller, so no
                    integralState_hDegC = 0;
                    // heating power at all.
                    this.filteredCurrentSetpoint_degC = heatingPreferences.getMinimumComfortTemperature_degC();
                }
            } else if (timeOfDay_h < heatingPreferences.getStartOfDayTime_h()
                    || timeOfDay_h >= heatingPreferences.getStartOfNightTime_h()) {
                currentSetpoint_degC = heatingPreferences.getNightTimeSetPoint_degC();
            }
            if (airConditionerActive) {
                airConditionerActive = false;
                integralStateAirConditioner_hDegC = 0;
            }
        }
        // Smooth the setpoint signal
        this.filteredCurrentSetpoint_degC += 1 / (this.setpointFilterTimeScale_h / timeParameters.getTimeStep_h()) * (currentSetpoint_degC - this.filteredCurrentSetpoint_degC);
        // Calculate the temperature difference
        double temperatureDifference_degC = this.filteredCurrentSetpoint_degC - building
            // Positive temperature difference when heating is needed
            .getCurrentTemperature();
        // PI control
        integralState_hDegC = max(0, integralState_hDegC + temperatureDifference_degC * timeParameters
            // max(0,...) to prevent buildup of negative integrator
            .getTimeStep_h());
        // during warm periods.
        double buildingHeatingDemand_kW = max(0, temperatureDifference_degC * proportionalGain_kWpDegC + integralState_hDegC * integralGain_kWphDegC);
        // Set asset power
        double heatingAssetPower_kW = min(
                heatingAsset.getOutputCapacity_kW(),
                buildingHeatingDemand_kW
                + currentHeatDemand_kW // minimum not strictly needed as asset will limit power by

        );
        // itself. Could be used later if we notice demand is
        // higher than capacity of heating asset.
        gc.updateFlexAssetFlows(
                heatingAsset,
                heatingAssetPower_kW / heatingAsset.getOutputCapacity_kW(),
                timeVariables
        );

        double coolingPower_kW = 0;
        if (airConditionerActive) {
            double temperatureDifferenceCooling_degC =
                    (building.getCurrentTemperature() - heatingPreferences.getMaximumComfortTemperature_degC());
            if (temperatureDifferenceCooling_degC < -1) {
                this.airConditionerActive = false;
                // traceln("Building temp more than 1 degree below maxcomfort, turning off AC!");
            } else {
                integralStateAirConditioner_hDegC = max(0, integralStateAirConditioner_hDegC + temperatureDifferenceCooling_degC * timeParameters
                    // max(0,...) to prevent buildup of negative
                    .getTimeStep_h());
                // integrator during warm periods.
                coolingPower_kW = min(
                        airConditioner.getOutputCapacity_kW(),
                        max(0, (temperatureDifferenceCooling_degC * proportionalGain_kWpDegC * 2
                        // max(0,...), so only cooling allowed, no
                        + integralStateAirConditioner_hDegC * integralGain_kWphDegC))
                );
                // heating.
                /*if (coolingPower_kW > 0) {
        	traceln("Airconditioner active! Cooling power: %s kW", coolingPower_kW);
        	traceln("Current building temperature: %s deg C", building.getCurrentTemperature());
        	//traceln("MaximumComfortTemperature: %s", heatingPreferences.getMaximumComfortTemperature_degC());
        }*/
            }
            gc.updateFlexAssetFlows(airConditioner, coolingPower_kW / airConditioner.getOutputCapacity_kW(), timeVariables);
        }
        // Set building power (other heat demand gets bias if asset does not have enough capacity)
        double heatIntoBuilding_kW = max(0, heatingAssetPower_kW - currentHeatDemand_kW);
        gc.updateFlexAssetFlows(building, heatIntoBuilding_kW / building.getCapacityHeat_kW(), timeVariables);
    }

    public void setStartTimeOfReducedHeatingInterval_hr(double startTimeOfReducedHeatingInterval_hr) {
        if (startTimeOfReducedHeatingInterval_hr == this.endTimeOfReducedHeatingInterval_hr) {
            traceln(
                    "Start time of reduced heating interval can not be the same as the end time. Reduced "
                    + "heating interval starttime adjustment has been skipped."
            );
        } else {
            this.startTimeOfReducedHeatingInterval_hr = startTimeOfReducedHeatingInterval_hr;
            this.reducedHeatingIntervalLength_hr = (this.endTimeOfReducedHeatingInterval_hr - this.startTimeOfReducedHeatingInterval_hr
                    + 24) % 24;
        }
    }

    public void setEndTimeOfReducedHeatingInterval_hr(double endTimeOfReducedHeatingInterval_hr) {
        if (endTimeOfReducedHeatingInterval_hr == this.startTimeOfReducedHeatingInterval_hr) {
            traceln(
                    "End time of reduced heating interval can not be the same as the start time. Reduced "
                    + "heating interval endtime adjustment has been skipped."
            );
        } else {
            this.endTimeOfReducedHeatingInterval_hr = endTimeOfReducedHeatingInterval_hr;
            this.reducedHeatingIntervalLength_hr = (this.endTimeOfReducedHeatingInterval_hr - this.startTimeOfReducedHeatingInterval_hr
                    + 24) % 24;
        }
    }

    public double getStartTimeOfReducedHeatingInterval_hr() {
        return this.startTimeOfReducedHeatingInterval_hr;
    }

    public double getEndTimeOfReducedHeatingInterval_hr() {
        return this.endTimeOfReducedHeatingInterval_hr;
    }

    public void initializeAssets() {
        if (!validHeatingTypes.contains(this.currentHeatingType)) {
            throw new RuntimeException(this.getClass() + " does not support heating type: " + this.currentHeatingType);
        }
        List<EAProduction> ptAssets =
                findAll(gc.productionAssets, ea -> ea.getEAType() == OL_EnergyAssetType.PHOTOTHERMAL);
        if (ptAssets.size() > 0) {
            if (gc.domesticHotWaterAsset == null) {
                throw new RuntimeException(
                        this.getClass() + " requires a hot water demand to make sense to use this heating management with PT."
                );
            }
            this.ptAssets = ptAssets;
            this.hasPT = true;
        }
        if (gc.heatBuffer != null) {
            if (gc.domesticHotWaterAsset == null) {
                throw new RuntimeException(
                        this.getClass() + " requires a hot water demand to make sense to use this heating management with a heatbuffer."
                );
            }
            this.hotWaterBuffer = gc.heatBuffer;
            this.hasHotWaterBuffer = true;
        }
        if (gc.buildingThermalAsset != null) {
            this.building = gc.buildingThermalAsset;
        } else {
            throw new RuntimeException(
                    this.getClass() + " can only be used for temperature control of a building thermal asset."
            );
        }
        if (gc.heatingAssets.size() == 0) {
            throw new RuntimeException(this.getClass() + " requires at least one heating asset.");
        }
        if (gc.heatingAssets.size() > 1) {
            throw new RuntimeException(this.getClass() + " does not support more than one heating asset.");
        }
        this.heatingAsset = gc.heatingAssets.get(0);
        if (heatingAsset instanceof EAConversionHeatPump) {
            this.currentHeatingType = OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP;
        } else {
            throw new RuntimeException(this.getClass() + " Unsupported heating asset!");
        }
        if (gc instanceof GCHouse house) {
            if (house.airConditioner != null) {
                this.airConditioner = house.airConditioner;
            } else {
                this.airConditioner = null;
                this.airConditionerActive = false;
                this.integralStateAirConditioner_hDegC = 0;
            }
        }

        if (this.heatingPreferences == null) {
            heatingPreferences = new HeatingPreferences();
        }
        this.filteredCurrentSetpoint_degC = heatingPreferences.getMinimumComfortTemperature_degC();
        this.isInitialized = true;
    }

    public void notInitialized() {
        this.isInitialized = false;
    }

    public List<OL_GridConnectionHeatingType> getValidHeatingTypes() {
        return this.validHeatingTypes;
    }

    public OL_GridConnectionHeatingType getCurrentHeatingType() {
        return this.currentHeatingType;
    }

    public void setHeatingPreferences(HeatingPreferences heatingPreferences) {
        this.heatingPreferences = heatingPreferences;
    }

    public HeatingPreferences getHeatingPreferences() {
        return this.heatingPreferences;
    }

    public void restoreStates() {
        this.integralState_hDegC = this.storedIntegralState_hDegC;
        this.integralStateAirConditioner_hDegC = this.storedIntegralStateAirConditioner_hDegC;
        this.airConditionerActive = this.airConditionerActiveStored;
        this.filteredCurrentSetpoint_degC = this.storedFilteredCurrentSetpoint_degC;
        this.requiredTemperatureAtStartOfReducedHeatingInterval_degC = storedRequiredTemperatureAtStartOfReducedHeatingInterval_degC;
        this.isInitialized = true;
    }

    @Override
    public String toString() {
        return super.toString();
    }

    // Get parentagent
    public Agent getParentAgent() {
        return this.gc;
    }

    // Store and reset states
    public void storeStatesAndReset() {
        this.storedIntegralState_hDegC = this.integralState_hDegC;
        this.storedIntegralStateAirConditioner_hDegC = this.integralStateAirConditioner_hDegC;
        this.integralState_hDegC = 0;
        this.integralStateAirConditioner_hDegC = 0;
        this.airConditionerActiveStored = this.airConditionerActive;
        this.storedFilteredCurrentSetpoint_degC = this.filteredCurrentSetpoint_degC;
        this.storedRequiredTemperatureAtStartOfReducedHeatingInterval_degC = this.requiredTemperatureAtStartOfReducedHeatingInterval_degC;
        this.filteredCurrentSetpoint_degC = heatingPreferences.getMinimumComfortTemperature_degC();
        this.requiredTemperatureAtStartOfReducedHeatingInterval_degC = 20;
        this.isInitialized = false;
    }

    private void calculatePreHeatParameters(TimeVariables timeVariables) {
        double energyModelTime_h = timeVariables.getTime_h();
        double timestep_h = timeParameters.getTimeStep_h();
        ProfilePointer ambientTemperatureProfilePointer = gc.energyModel.ambientTemperatureProfilePointer_degC;

        int intervalLength_timeSteps = roundToInt(this.reducedHeatingIntervalLength_hr / timestep_h)
                + 1 // + 1 to account for time step delay in losses
        ;

        double[] ambientTemperatureDuringInterval_degC = new double[intervalLength_timeSteps];

        double nextIntervalStartTime_h =
                energyModelTime_h - ((energyModelTime_h - startTimeOfReducedHeatingInterval_hr + 24) % 24);
        if (nextIntervalStartTime_h < energyModelTime_h) {
            // move to next day if already passed
            nextIntervalStartTime_h += 24.0;
        }
        // Get the ambient temperature profile for the interval
        for (int i = 0; i < intervalLength_timeSteps; i++) {
            double time = nextIntervalStartTime_h + i * timestep_h;
            ambientTemperatureDuringInterval_degC[i] = ambientTemperatureProfilePointer.getValue(time);
        }
        // Get the building thermal properties and convert into the same units
        double lossFactorPerTimeStep_kWhpK = this.building.getLossFactor_WpK() / 1000.0 * timestep_h;
        double buildingHeatCapacity_kWhpK = this.building.getHeatCapacity_JpK() / (3.6e6);
        // Start calculation from the known comfort temperature that the building should minimally be at
        // the end of the reduced heating interval
        // -> what if ends in nighttime, should this be influenced? Complexer to make, as during the
        // time the interval is within daytime it should also not breach the min comfort.
        // -> For now, just taken the min comfort temperature.
        double indoorTemperature_degC = this.heatingPreferences.getMinimumComfortTemperature_degC();
        // Loop over temperature in reverse order and find the required building temperature at start of
        // each timestep, so at the end of interval the minimumComfortTemperature is reached
        for (int i = intervalLength_timeSteps - 1; i >= 0; i--) {
            // Calculate how much the temperature will drop in this timestep (What about sun? -> neglect
            // for now)
            double temperatureDifference_degC = (indoorTemperature_degC - ambientTemperatureDuringInterval_degC[i]) * lossFactorPerTimeStep_kWhpK / buildingHeatCapacity_kWhpK;
            // Note: Loop is in reverse direction, so we add the temperature difference instead of subtract, as we want to
            // find the required indoor temperature at start of interval
            indoorTemperature_degC += temperatureDifference_degC;
        }
        // The found indoor temperature is now equal to the required indoor temperature at the start of
        // the no/reduced heating interval.
        if (indoorTemperature_degC > this.heatingPreferences.getMaximumComfortTemperature_degC()) {
            // Check if max comfort temperature is not breached
            // if so, limit temperature to the max comfort
            // temperature
            traceln(
                    "Warning, the building is not isolated properly for the heatpump off peak heat strategy to "
                    + "comply to the comfort settings without turning on the heating asset at all"
            );
            this.requiredTemperatureAtStartOfReducedHeatingInterval_degC = this.heatingPreferences.getMaximumComfortTemperature_degC();
        } else {
            this.requiredTemperatureAtStartOfReducedHeatingInterval_degC = indoorTemperature_degC;
        }
        // Calculate needed preheat duration ??
        // Get temperature setpoint during interval start
        double temperatureSetPointDuringIntervalStart = heatingPreferences.getDayTimeSetPoint_degC();
        if (startTimeOfReducedHeatingInterval_hr < heatingPreferences.getStartOfDayTime_h()
                || startTimeOfReducedHeatingInterval_hr >= heatingPreferences.getStartOfNightTime_h()) {
            temperatureSetPointDuringIntervalStart = heatingPreferences.getNightTimeSetPoint_degC();
        }

        double setpointAndPreHeatTemperatureDifference_degC =
                this.requiredTemperatureAtStartOfReducedHeatingInterval_degC - temperatureSetPointDuringIntervalStart;
        if (setpointAndPreHeatTemperatureDifference_degC <= 0) {
            this.preHeatDuration_hr = 0;
        } else {
            double totalAdditionalEnergyNeededToReachPreheatTemperature_kWh =
                    setpointAndPreHeatTemperatureDifference_degC * buildingHeatCapacity_kWhpK;
            // Optional, can approximate this if needed, but then also have to account of
            this.preHeatDuration_hr = 2;
            // fluctuations due to hot water demand, we can add a tolerance of 0.5 hr or something.
            // For now, preheat duration of 2 hours is assumed.
        }
    }
}
