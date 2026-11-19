package energy.lux.engine.managementclasses.assetmanagements.heatingmanagements;

import static com.anylogic.engine.Utilities.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.optionlists.*;
import java.util.*;

/**
 * Heating management for district heating stations combining a heat pump and a peaking gas burner.
 */
public class J_HeatingManagementDistrictHeatingHybridHeatPump implements I_HeatingManagement {
    private boolean isInitialized = false;
    private GCDistrictHeating gc;
    private J_TimeParameters timeParameters;
    private final List<OL_GridConnectionHeatingType> validHeatingTypes =
            Arrays.asList(OL_GridConnectionHeatingType.HYBRID_HEATPUMP);
    private OL_GridConnectionHeatingType currentHeatingType;
    private J_EAConversionHeatPump heatPumpAsset;
    private J_EAConversionGasBurner gasBurnerAsset;
    private J_HeatingPreferences heatingPreferences;

    /**
     * Default constructor for serialization.
     */
    public J_HeatingManagementDistrictHeatingHybridHeatPump() {
    }

    public J_HeatingManagementDistrictHeatingHybridHeatPump(
            GridConnection gc,
            J_TimeParameters timeParameters,
            OL_GridConnectionHeatingType heatingType
    ) {
        if (!(gc instanceof GCDistrictHeating)) {
            throw new RuntimeException(this.getClass() + " can only be used on GCDistrictHeating connections.");
        }
        if (!validHeatingTypes.contains(heatingType)) {
            throw new RuntimeException(heatingType + " is not a valid heating type for " + this.getClass());
        }
        this.gc = (GCDistrictHeating) gc;
        this.timeParameters = timeParameters;
        this.currentHeatingType = heatingType;
    }

    @Override
    public void manageHeating(J_TimeVariables timeVariables) {
        if (!isInitialized) {
            this.initializeAssets();
        }

        double currentHeatRequest_kW = max(0.0, J_HeatingFunctionLibrary.calculateCurrentHeatBalanceOnHeatGrid_kW(gc));
        double heatPumpCapacity_kW = heatPumpAsset.getOutputCapacity_kW();
        double gasBurnerCapacity_kW = gasBurnerAsset.getOutputCapacity_kW();
        if (currentHeatRequest_kW > heatPumpCapacity_kW + gasBurnerCapacity_kW) {
            throw new RuntimeException("Heating assets in " + this.getClass() + " do not have sufficient capacity.");
        }

        double heatPumpDemand_kW;
        double gasBurnerDemand_kW;
        // Prefer the heat pump while its coefficient of performance stays above the economic threshold.
        if (heatPumpAsset.getCOP() > 3.0) {
            heatPumpDemand_kW = min(currentHeatRequest_kW, heatPumpCapacity_kW);
            gasBurnerDemand_kW = max(0.0, currentHeatRequest_kW - heatPumpDemand_kW);
        } else {
            gasBurnerDemand_kW = min(currentHeatRequest_kW, gasBurnerCapacity_kW);
            heatPumpDemand_kW = max(0.0, currentHeatRequest_kW - gasBurnerDemand_kW);
        }

        gc.f_updateFlexAssetFlows(
                heatPumpAsset,
                heatPumpCapacity_kW > 0 ? heatPumpDemand_kW / heatPumpCapacity_kW : 0.0,
                timeVariables
        );
        gc.f_updateFlexAssetFlows(
                gasBurnerAsset,
                gasBurnerCapacity_kW > 0 ? gasBurnerDemand_kW / gasBurnerCapacity_kW : 0.0,
                timeVariables
        );
    }

    @Override
    public void initializeAssets() {
        if (!(gc instanceof GCDistrictHeating)) {
            throw new RuntimeException(this.getClass() + " can only be used on GCDistrictHeating connections.");
        }
        if (gc.c_heatingAssets.size() != 2) {
            throw new RuntimeException(this.getClass() + " requires a heat pump and a gas burner.");
        }
        this.heatPumpAsset = null;
        this.gasBurnerAsset = null;
        for (J_EAConversion asset : gc.c_heatingAssets) {
            if (asset instanceof J_EAConversionHeatPump hp) {
                this.heatPumpAsset = hp;
            } else if (asset instanceof J_EAConversionGasBurner gb) {
                this.gasBurnerAsset = gb;
            }
        }
        if (this.heatPumpAsset == null || this.gasBurnerAsset == null) {
            throw new RuntimeException(this.getClass() + " requires both J_EAConversionHeatPump and J_EAConversionGasBurner.");
        }
        this.isInitialized = true;
    }

    @Override
    public List<OL_GridConnectionHeatingType> getValidHeatingTypes() {
        return this.validHeatingTypes;
    }

    @Override
    public OL_GridConnectionHeatingType getCurrentHeatingType() {
        return this.currentHeatingType;
    }

    @Override
    public void setHeatingPreferences(J_HeatingPreferences heatingPreferences) {
        this.heatingPreferences = heatingPreferences;
    }

    @Override
    public J_HeatingPreferences getHeatingPreferences() {
        return this.heatingPreferences;
    }

    @Override
    public void storeStatesAndReset() {
        // Stateless management
    }

    @Override
    public void restoreStates() {
        // Stateless management
    }

    public Agent getParentAgent() {
        return this.gc;
    }
}
