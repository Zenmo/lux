package energy.lux.engine.managementclasses.assetmanagements.heatingmanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.*;
import java.util.*;

/**
 * HeatingManagementCHP
 */
public class HeatingManagementCHP implements I_HeatingManagement {
    private boolean isInitialized = false;
    private GridConnection gc;
    private TimeParameters timeParameters;
    private OL_GridConnectionHeatingType validHeatingType = OL_GridConnectionHeatingType.GAS_CHP;
    private OL_GridConnectionHeatingType currentHeatingType;
    private EAConversion heatingAsset;
    private HeatingPreferences heatingPreferences;

    /**
     * Default constructor
     */
    public HeatingManagementCHP() {
    }

    public HeatingManagementCHP(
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

        double heatDemand_kW = gc.fm_currentBalanceFlows_kW.get(OL_EnergyCarriers.HEAT);

        double heatingAssetPower_kW = heatDemand_kW;

        double CHPPowerRatioSetPoint =
                heatingAssetPower_kW / ((EAConversionGasCHP) heatingAsset).getOutputHeatCapacity_kW();
        gc.f_updateFlexAssetFlows(heatingAsset, CHPPowerRatioSetPoint, timeVariables);
    }

    public void initializeAssets() {
        if (validHeatingType != this.currentHeatingType) {
            throw new RuntimeException(this.getClass() + " does not support heating type: " + this.currentHeatingType);
        }
        List<EAProduction> ptAssets =
                findAll(gc.c_productionAssets, ea -> ea.getEAType() == OL_EnergyAssetType.PHOTOTHERMAL);
        if (ptAssets.size() > 0) {
            throw new RuntimeException(this.getClass()
                    + " does not make sense to use this heating management with PT.");
        }
        if (gc.p_heatBuffer != null) {
            throw new RuntimeException(
                    this.getClass() + " does not make sense to use this heating management with heatbuffer."
            );
        }
        if (gc.p_BuildingThermalAsset != null) {
            throw new RuntimeException(
                    this.getClass() + " does not make sense to use this heating management with heatbuffer."
            );
        }
        I_ProfileAsset heatProfile = findFirst(gc.getAllProfileAssets(), x -> x.getEnergyCarrier() == OL_EnergyCarriers.HEAT
                && x.getEAType() != OL_EnergyAssetType.HOT_WATER_CONSUMPTION);
        if (heatProfile == null) {
            throw new RuntimeException(this.getClass() + " requires a heat demand profile/consumption asset.");
        }
        if (gc.c_heatingAssets.size() != 1) {
            throw new RuntimeException(this.getClass() + " requires exactly one heating asset.");
        }
        this.heatingAsset = gc.c_heatingAssets.get(0);
        if (heatingAsset instanceof EAConversionGasCHP) {
            this.currentHeatingType = OL_GridConnectionHeatingType.GAS_CHP;
        } else {
            throw new RuntimeException(this.getClass() + " Unsupported heating asset!");
        }

        this.isInitialized = true;
    }

    public void notInitialized() {
        this.isInitialized = false;
    }

    public List<OL_GridConnectionHeatingType> getValidHeatingTypes() {
        List<OL_GridConnectionHeatingType> validHeatingTypes = new ArrayList<>();
        validHeatingTypes.add(this.validHeatingType);
        return validHeatingTypes;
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
        // Nothing to store/reset
    }

    public void restoreStates() {
        // Nothing to store/reset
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
