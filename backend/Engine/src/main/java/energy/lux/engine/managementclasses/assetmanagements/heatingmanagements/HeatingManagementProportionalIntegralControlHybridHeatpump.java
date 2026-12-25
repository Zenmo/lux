package energy.lux.engine.managementclasses.assetmanagements.heatingmanagements;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.*;
import energy.lux.engine.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.optionlists.*;
import java.util.*;

/**
 * HeatingManagementProportionalIntegralControlHybridHeatpump
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public class HeatingManagementProportionalIntegralControlHybridHeatpump implements I_HeatingManagement {
    private boolean isInitialized = false;
    private GridConnection gc;
    private TimeParameters timeParameters;
    private List<OL_GridConnectionHeatingType> validHeatingTypes =
            Arrays.asList(OL_GridConnectionHeatingType.HYBRID_HEATPUMP);
    private OL_GridConnectionHeatingType currentHeatingType;
    private EABuilding building;
    private EAConversionHeatPump heatPumpAsset;
    private EAConversionGasBurner gasBurnerAsset;
    private EAConversionAirConditioner AC;
    private HeatingPreferences heatingPreferences;
    private EAStorageHeat hotWaterBuffer;
    private List<EAProduction> ptAssets;
    private boolean hasPT = false;
    // PI control gains
    private double P_gain_kWpDegC = 1 * 1;
    private double I_gain_kWphDegC = 0.1 * 2;
    private double I_state_hDegC = 0;
    private double I_state_AC_hDegC = 0;
    private boolean AC_active = false;
    // Temperature setpoint low pass filter
    private double filteredCurrentSetpoint_degC;
    private double setpointFilterTimeScale_h = 2.0;
    // Smooth in X hours
    // Stored parameters
    private double storedI_state_hDegC;
    private double storedI_state_AC_hDegC;
    private double storedFilteredCurrentSetpoint_degC;
    private boolean AC_active_stored = false;

    /**
     * Default constructor
     */
    public HeatingManagementProportionalIntegralControlHybridHeatpump() {
    }

    public HeatingManagementProportionalIntegralControlHybridHeatpump(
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

        double hotWaterDemand_kW = gc.p_DHWAsset != null ? gc.p_DHWAsset.getLastFlows().get(OL_EnergyCarriers.HEAT) : 0;

        if (hasPT) {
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
        }

        double otherHeatDemand_kW = gc.fm_currentBalanceFlows_kW.get(OL_EnergyCarriers.HEAT);

        double buildingTemp_degC = building.getCurrentTemperature();
        double timeOfDay_h = timeVariables.getTimeOfDay_h();
        double buildingHeatingDemand_kW = 0;

        HeatingFunctionLibrary.setWindowVentilation_fr(this.building, heatingPreferences.getWindowOpenSetpoint_degc());

        double avgTemp24h_degC = gc.energyModel.pf_ambientTemperature_degC.getForecast();
        double currentSetpoint_degC = heatingPreferences.getDayTimeSetPoint_degC();
        if (avgTemp24h_degC > HeatingFunctionLibrary.heatingDaysAvgTempTreshold_degC) {
            currentSetpoint_degC = heatingPreferences.getNightTimeSetPoint_degC();
            if (this.AC != null
                    && buildingTemp_degC > heatingPreferences.getMaximumComfortTemperature_degC()
                    && !AC_active) {
                AC_active = true;
            }
        } else if (timeOfDay_h < heatingPreferences.getStartOfDayTime_h()
                || timeOfDay_h >= heatingPreferences.getStartOfNightTime_h()) {
            currentSetpoint_degC = heatingPreferences.getNightTimeSetPoint_degC();
            if (AC_active) {
                AC_active = false;
                I_state_AC_hDegC = 0;
            }
        }
        // Smooth the setpoint signal
        this.filteredCurrentSetpoint_degC += 1 / (this.setpointFilterTimeScale_h / timeParameters.getTimeStep_h()) * (currentSetpoint_degC - this.filteredCurrentSetpoint_degC);
        // Determine the building heat demand using the found temp setpoint and PI controller
        double deltaT_degC = this.filteredCurrentSetpoint_degC - building
            // Positive deltaT when heating is needed
            .getCurrentTemperature();

        I_state_hDegC = max(0, I_state_hDegC + deltaT_degC * timeParameters
            // max(0,...) to prevent buildup of negative integrator
            .getTimeStep_h());
        // during warm periods.
        buildingHeatingDemand_kW = max(0, deltaT_degC * P_gain_kWpDegC + I_state_hDegC * I_gain_kWphDegC);
        // Set asset power based on the COP (All demand profiles (hot water, etc.) always go to the
        // gasburner!)
        double heatpumpAssetPower_kW = 0;
        double gasBurnerAssetPower_kW = 0;
        double heatIntoBuilding_kW = 0;

        if (heatPumpAsset.getCoefficientOfPerformance() > 3.0) {
            heatpumpAssetPower_kW = min(heatPumpAsset.getOutputCapacity_kW(), buildingHeatingDemand_kW);
            gasBurnerAssetPower_kW = min(
                    gasBurnerAsset.getOutputCapacity_kW(),
                    otherHeatDemand_kW + max(0, buildingHeatingDemand_kW - heatpumpAssetPower_kW)
            );
            heatIntoBuilding_kW = heatpumpAssetPower_kW + max(0, gasBurnerAssetPower_kW - otherHeatDemand_kW);
        } else {
            heatpumpAssetPower_kW = 0.0;
            gasBurnerAssetPower_kW = min(
                    gasBurnerAsset.getOutputCapacity_kW(),
                    buildingHeatingDemand_kW + otherHeatDemand_kW
            );
            heatIntoBuilding_kW = max(0, gasBurnerAssetPower_kW - otherHeatDemand_kW);
        }

        double coolingPower_kW = 0;

        if (AC_active) {
            double deltaT_cooling_degC =
                    (building.getCurrentTemperature() - heatingPreferences.getMaximumComfortTemperature_degC());
            if (deltaT_cooling_degC < -1) {
                this.AC_active = false;
                // traceln("Building temp more than 1 degree below maxcomfort, turning off AC!");
            } else {
                I_state_AC_hDegC = max(0, I_state_AC_hDegC + deltaT_cooling_degC * timeParameters
                    // max(0,...) to prevent buildup of negative
                    .getTimeStep_h());
                // integrator during warm periods.
                coolingPower_kW = min(
                        AC.getOutputCapacity_kW(),
                        max(0, (deltaT_cooling_degC * P_gain_kWpDegC * 2
                        // max(0,...), so only cooling allowed, no
                        + I_state_AC_hDegC * I_gain_kWphDegC))
                );
                // heating.
                /*if (coolingPower_kW > 0) {
        	traceln("Airconditioner active! Cooling power: %s kW", coolingPower_kW);
        	traceln("Current building temperature: %s deg C", buildingTemp_degC);
        	traceln("MaxComfortTemp: %s", heatingPreferences.getMaximumComfortTemperature_degC());
        }*/
            }
            gc.updateFlexAssetFlows(AC, coolingPower_kW / AC.getOutputCapacity_kW(), timeVariables);
        }
        // Updat flows with found asset powers
        gc.updateFlexAssetFlows(
                heatPumpAsset,
                heatpumpAssetPower_kW / heatPumpAsset.getOutputCapacity_kW(),
                timeVariables
        );
        gc.updateFlexAssetFlows(
                gasBurnerAsset,
                gasBurnerAssetPower_kW / gasBurnerAsset.getOutputCapacity_kW(),
                timeVariables
        );
        // gc.updateFlexAssetFlows(building, heatIntoBuilding_kW / building.getCapacityHeat_kW(),
        // timeVariables);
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
                findAll(gc.c_productionAssets, ea -> ea.getEAType() == OL_EnergyAssetType.PHOTOTHERMAL);
        if (ptAssets.size() > 0) {
            if (gc.p_DHWAsset == null) {
                throw new RuntimeException(
                        this.getClass() + " requires a hot water demand to make sense to use this heating management with PT."
                );
            }
            this.hasPT = true;
            this.ptAssets = ptAssets;
        }
        if (gc.p_heatBuffer != null) {
            if (gc.p_DHWAsset == null || ptAssets.size() == 0) {
                throw new RuntimeException(
                        this.getClass() + " requires a hot water demand and pt to make sense to use this heating management."
                );
            }
            this.hotWaterBuffer = gc.p_heatBuffer;
        }
        if (gc.p_BuildingThermalAsset != null) {
            this.building = gc.p_BuildingThermalAsset;
        } else {
            throw new RuntimeException(
                    this.getClass() + " can only be used for temperature control of a building thermal asset."
            );
        }
        if (gc.c_heatingAssets.size() != 2) {
            throw new RuntimeException(this.getClass() + " requires exactly two heating assets.");
        }
        if (gc.c_heatingAssets.get(0) instanceof EAConversionGasBurner) {
            this.gasBurnerAsset = (EAConversionGasBurner) gc.c_heatingAssets.get(0);
        } else if (gc.c_heatingAssets.get(1) instanceof EAConversionGasBurner) {
            this.gasBurnerAsset = (EAConversionGasBurner) gc.c_heatingAssets.get(1);
        } else {
            throw new RuntimeException(this.getClass() + " requires a Gas Burner");
        }
        if (gc.c_heatingAssets.get(0) instanceof EAConversionHeatPump) {
            this.heatPumpAsset = (EAConversionHeatPump) gc.c_heatingAssets.get(0);
        } else if (gc.c_heatingAssets.get(1) instanceof EAConversionHeatPump) {
            this.heatPumpAsset = (EAConversionHeatPump) gc.c_heatingAssets.get(1);
        } else {
            throw new RuntimeException(this.getClass() + " requires a Heat Pump");
        }
        if (this.heatingPreferences == null) {
            heatingPreferences = new HeatingPreferences();
        }
        if (gc instanceof GCHouse house) {
            if (house.p_airco != null) {
                this.AC = house.p_airco;
            } else {
                this.AC = null;
                this.AC_active = false;
                this.I_state_AC_hDegC = 0;
            }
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

    // The aggregator EMS reads the PI state to forecast heat demand. This class is a sibling of
    // HeatingManagementProportionalIntegralControl, not a subclass, so both carry these getters.
    public double getFilteredCurrentSetpoint_degC() {
        return this.filteredCurrentSetpoint_degC;
    }

    public double getIntegralState_hDegC() {
        return this.I_state_hDegC;
    }

    public double getProportionalGain_kWpDegC() {
        return this.P_gain_kWpDegC;
    }

    public double getIntegralGain_kWphDegC() {
        return this.I_gain_kWphDegC;
    }

    public double getSetpointFilterTimeScale_h() {
        return this.setpointFilterTimeScale_h;
    }

    public void restoreStates() {
        this.I_state_hDegC = this.storedI_state_hDegC;
        this.I_state_AC_hDegC = this.storedI_state_AC_hDegC;
        this.AC_active = this.AC_active_stored;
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
        this.storedI_state_hDegC = this.I_state_hDegC;
        this.storedI_state_AC_hDegC = this.I_state_AC_hDegC;
        this.I_state_hDegC = 0;
        this.I_state_AC_hDegC = 0;
        this.AC_active_stored = this.AC_active;
        this.storedFilteredCurrentSetpoint_degC = this.filteredCurrentSetpoint_degC;
        this.filteredCurrentSetpoint_degC = 0;
    }
}
