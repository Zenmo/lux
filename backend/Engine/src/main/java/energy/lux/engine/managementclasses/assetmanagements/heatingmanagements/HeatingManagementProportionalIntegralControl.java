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
 * HeatingManagementProportionalIntegralControl
 */
public class HeatingManagementProportionalIntegralControl implements I_HeatingManagement {
    private boolean isInitialized = false;
    private GridConnection gc;
    private TimeParameters timeParameters;
    private List<OL_GridConnectionHeatingType> validHeatingTypes = Arrays.asList(
            OL_GridConnectionHeatingType.GAS_BURNER,
            OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP,
            OL_GridConnectionHeatingType.HYDROGENBURNER,
            OL_GridConnectionHeatingType.DISTRICTHEAT,
            OL_GridConnectionHeatingType.LT_DISTRICTHEAT,
            OL_GridConnectionHeatingType.IRON_POWDER_BURNER
    );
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
    // Stored parameters
    private double storedIntegralState_hDegC;
    private double storedIntegralStateAirConditioner_hDegC;
    private double storedFilteredCurrentSetpoint_degC;
    private boolean airConditionerActiveStored = false;

    /**
     * Default constructor
     */
    public HeatingManagementProportionalIntegralControl() {
    }

    public HeatingManagementProportionalIntegralControl(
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

        double buildingTemperature_degC = building.getCurrentTemperature();
        double timeOfDay_h = timeVariables.getTimeOfDay_h();
        double buildingHeatingDemand_kW = 0;

        HeatingFunctionLibrary.setWindowVentilation_fr(this.building, heatingPreferences.getWindowOpenSetpoint_degc());

        double averageTemperature24h_degC = gc.energyModel.ambientTemperatureProfileForecaster_degC.getForecast();
        double currentSetpoint_degC = heatingPreferences.getDayTimeSetPoint_degC();
        if (averageTemperature24h_degC > HeatingFunctionLibrary.heatingDaysAverageTemperatureThreshold_degC) {
            currentSetpoint_degC = heatingPreferences.getNightTimeSetPoint_degC();
            if (this.airConditioner != null
                    && buildingTemperature_degC > heatingPreferences.getMaximumComfortTemperature_degC()
                    && !airConditionerActive) {
                airConditionerActive = true;
            }
        } else {
            if (timeOfDay_h < heatingPreferences.getStartOfDayTime_h()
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

        double temperatureDifference_degC = this.filteredCurrentSetpoint_degC - building
            // Positive temperature difference when heating is needed
            .getCurrentTemperature();

        integralState_hDegC = max(0, integralState_hDegC + temperatureDifference_degC * timeParameters
            // max(0,...) to prevent buildup of negative integrator
            .getTimeStep_h());
        // during warm periods.
        buildingHeatingDemand_kW = max(0, temperatureDifference_degC * proportionalGain_kWpDegC + integralState_hDegC * integralGain_kWphDegC);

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
        	traceln("Current building temperature: %s deg C", buildingTemperature_degC);
        	traceln("MaximumComfortTemperature: %s", heatingPreferences.getMaximumComfortTemperature_degC());
        }*/
            }
            gc.updateFlexAssetFlows(airConditioner, coolingPower_kW / airConditioner.getOutputCapacity_kW(), timeVariables);
        }

        double heatIntoBuilding_kW = max(0, heatingAssetPower_kW - currentHeatDemand_kW);

        gc.updateFlexAssetFlows(
                building,
                (heatIntoBuilding_kW - coolingPower_kW) / building.getCapacityHeat_kW(),
                timeVariables
        );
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
                        this.getClass() + " requires a hot water demand to make sense to use this heating management with heatbuffer."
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
            throw new RuntimeException(
                    this.getClass() + " does not support more than one heating asset in GC: " + gc.gridConnectionID
            );
        }
        this.heatingAsset = gc.heatingAssets.get(0);
        if (heatingAsset instanceof EAConversionGasBurner) {
            this.currentHeatingType = OL_GridConnectionHeatingType.GAS_BURNER;
        } else if (heatingAsset instanceof EAConversionHeatPump) {
            if (gc.parentNodeHeatID != null) {
                this.currentHeatingType = OL_GridConnectionHeatingType.LT_DISTRICTHEAT;
            } else {
                this.currentHeatingType = OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP;
            }
        } else if (heatingAsset instanceof EAConversionHeatDeliverySet) {
            this.currentHeatingType = OL_GridConnectionHeatingType.DISTRICTHEAT;
        } else if (heatingAsset instanceof EAConversionHydrogenBurner) {
            this.currentHeatingType = OL_GridConnectionHeatingType.HYDROGENBURNER;
        } else if (heatingAsset instanceof EAConversionIronPowderBurner) {
            this.currentHeatingType = OL_GridConnectionHeatingType.IRON_POWDER_BURNER;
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

    public double getFilteredCurrentSetpoint_degC() {
        return this.filteredCurrentSetpoint_degC;
    }

    public double getIntegralState_hDegC() {
        return this.integralState_hDegC;
    }

    public double getProportionalGain_kWpDegC() {
        return this.proportionalGain_kWpDegC;
    }

    public double getIntegralGain_kWphDegC() {
        return this.integralGain_kWphDegC;
    }

    public double getSetpointFilterTimeScale_h() {
        return this.setpointFilterTimeScale_h;
    }

    public void restoreStates() {
        this.integralState_hDegC = this.storedIntegralState_hDegC;
        this.integralStateAirConditioner_hDegC = this.storedIntegralStateAirConditioner_hDegC;
        this.airConditionerActive = this.airConditionerActiveStored;
        this.filteredCurrentSetpoint_degC = this.storedFilteredCurrentSetpoint_degC;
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
        this.filteredCurrentSetpoint_degC = 0;
    }
}
