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
 * HeatingManagementSimple
 */
public class HeatingManagementSimple implements I_HeatingManagement {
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
    // PI control gains for AC
    private double proportionalGain_kWpDegC = 1 * 1;
    private double integralGain_kWphDegC = 0.1 * 2;
    // private double integralState_hDegC = 0;
    private double integralStateAirConditioner_hDegC = 0;
    private boolean airConditionerActive = false;
    // Stored parameters
    private double storedIntegralStateAirConditioner_hDegC;
    private boolean airConditionerActiveStored = false;

    /**
     * Default constructor
     */
    public HeatingManagementSimple() {
    }

    public HeatingManagementSimple(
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
        if (hasPT) {
            // Adjust the hot water and overall heat demand with the buffer and pt
            double remainingHotWaterDemand_kW = HeatingFunctionLibrary.managePTAndHotWaterHeatBuffer(
                    hotWaterBuffer,
                    ptAssets,
                    hotWaterDemand_kW,
                    timeVariables,
                    // also updates currentBalanceFlowsMap_kW(heat)!
                    gc
            );
        }

        double heatDemand_kW = gc.currentBalanceFlowsMap_kW.get(OL_EnergyCarriers.HEAT);

        double heatingAssetPower_kW = 0;

        if (this.building != null) {
            double buildingHeatingDemand_kW = 0;
            double buildingTemperature_degC = building.getCurrentTemperature();
            double timeOfDay_h = timeVariables.getTimeOfDay_h();
            HeatingFunctionLibrary.setWindowVentilation_fr(
                    this.building,
                    heatingPreferences.getWindowOpenSetpoint_degc()
            );
            // Stookdagen approximation > boven 18 graden is niet verwarmen
            double averageTemperature24h_degC = gc.energyModel.ambientTemperatureProfileForecaster_degC.getForecast();
            if (averageTemperature24h_degC > HeatingFunctionLibrary.heatingDaysAverageTemperatureThreshold_degC) {
                buildingHeatingDemand_kW = max(0, heatingPreferences.getNightTimeSetPoint_degC() - buildingTemperature_degC) * this.building.getHeatCapacity_JpK() / 3.6e6 / timeParameters.getTimeStep_h();
                if (this.airConditioner != null
                        && !airConditionerActive
                        && buildingTemperature_degC > heatingPreferences.getMaximumComfortTemperature_degC()) {
                    // traceln("Enabling airconditioner!");
                    airConditionerActive = true;
                }
            } else /// On heating days
            {
                if (timeOfDay_h < heatingPreferences.getStartOfDayTime_h()
                        || timeOfDay_h >= heatingPreferences.getStartOfNightTime_h()) {
                    if (buildingTemperature_degC < heatingPreferences.getNightTimeSetPoint_degC()) {
                        // Nighttime and building temperature too low
                        buildingHeatingDemand_kW = (heatingPreferences.getNightTimeSetPoint_degC() - buildingTemperature_degC) * this.building.getHeatCapacity_JpK() / 3.6e6 / timeParameters.getTimeStep_h();
                    } else {
                        // Nighttime and building temperature acceptable
                    }
                } else {
                    if (buildingTemperature_degC < heatingPreferences.getDayTimeSetPoint_degC()) {
                        // Daytime and building temperature too low
                        buildingHeatingDemand_kW = (heatingPreferences.getDayTimeSetPoint_degC() - buildingTemperature_degC) * this.building.getHeatCapacity_JpK() / 3.6e6 / timeParameters.getTimeStep_h();
                    } else {
                        // Daytime and building temperature acceptable
                    }
                }
                if (airConditionerActive) {
                    // traceln("Disabling airconditioner!");
                    airConditionerActive = false;
                    integralStateAirConditioner_hDegC = 0;
                }
            }
            heatingAssetPower_kW = min(
                    heatingAsset.getOutputCapacity_kW(),
                    buildingHeatingDemand_kW
                    + heatDemand_kW // minimum not strictly needed as asset will limit power by

            );
            // itself. Could be used later if we notice demand is higher
            // than capacity of heating asset.
            double heatIntoBuilding_kW =
                    max(
                            // Will lead to energy(heat) imbalance when heatDemand_kW is
                            0,
                            heatingAssetPower_kW - heatDemand_kW
            );
            // larger than heating asset capacity.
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
                    if (coolingPower_kW > 0) {
                        // traceln("Airconditioner active! Cooling power: %s kW, building temp: %s,
                        // maximumComfortTemperature: %s", coolingPower_kW, buildingTemperature_degC,
                        // heatingPreferences.getMaximumComfortTemperature_degC());
                        // traceln("Current building temperature: %s deg C", buildingTemperature_degC);
                        // traceln("MaximumComfortTemperature: %s", heatingPreferences.getMaximumComfortTemperature_degC());
                    }
                }
                gc.updateFlexAssetFlows(airConditioner, coolingPower_kW / airConditioner.getOutputCapacity_kW(), timeVariables);
            }
            // gc.updateFlexAssetFlows(building, heatIntoBuilding_kW / building.getCapacityHeat_kW(),
            // timeVariables);
            gc.updateFlexAssetFlows(
                    building,
                    (heatIntoBuilding_kW - coolingPower_kW) / building.getCapacityHeat_kW(),
                    timeVariables
            );
        } else {
            // Will lead to energy(heat) imbalance when heatDemand_kW is larger than
            heatingAssetPower_kW = heatDemand_kW;
            // heating asset capacity.
        }
        gc.updateFlexAssetFlows(
                heatingAsset,
                heatingAssetPower_kW / heatingAsset.getOutputCapacity_kW(),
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
            if (gc.domesticHotWaterAsset == null || ptAssets.size() == 0) {
                throw new RuntimeException(
                        this.getClass() + " requires a hot water demand and PT to make sense to use this heating management with heatbuffer."
                );
            }
            this.hotWaterBuffer = gc.heatBuffer;
        }
        if (gc.buildingThermalAsset != null) {
            this.building = gc.buildingThermalAsset;
            if (this.heatingPreferences == null) {
                heatingPreferences = new HeatingPreferences();
            }
        }
        EAProfile heatProfile = findFirst(gc.profileAssets, x -> x.getEnergyCarrier() == OL_EnergyCarriers.HEAT);
        EAFlexProfile heatFlexProfile =
                findFirst(gc.flexProfileAssets, x -> x.getEnergyCarrier() == OL_EnergyCarriers.HEAT);
        if (heatProfile == null && heatFlexProfile == null && this.building == null) {
            throw new RuntimeException(this.getClass() + " requires a heat demand asset.");
        }
        if (gc.heatingAssets.size() == 0) {
            throw new RuntimeException(this.getClass() + " requires at least one heating asset.");
        }
        if (gc.heatingAssets.size() > 1) {
            throw new RuntimeException(this.getClass() + " does not support more than one heating asset.");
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
                if (this.building == null) {
                    throw new RuntimeException(
                            "AirConditioner can only be used in combination with EABuilding thermal model, but no "
                            + "EABuilding present on gridconnection!"
                    );
                }
                this.airConditioner = house.airConditioner;
            } else {
                this.airConditioner = null;
                this.airConditionerActive = false;
                this.integralStateAirConditioner_hDegC = 0;
            }
        }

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

    public void storeStatesAndReset() {
        this.storedIntegralStateAirConditioner_hDegC = this.integralStateAirConditioner_hDegC;
        this.integralStateAirConditioner_hDegC = 0;
        this.airConditionerActiveStored = this.airConditionerActive;
    }

    public void restoreStates() {
        this.integralStateAirConditioner_hDegC = this.storedIntegralStateAirConditioner_hDegC;
        this.airConditionerActive = this.airConditionerActiveStored;
    }

    @Override
    public String toString() {
        return "HeatingManagement Simple with heating type: " + getCurrentHeatingType().toString();
    }

    // Get parentagent
    public Agent getParentAgent() {
        return this.gc;
    }
}
