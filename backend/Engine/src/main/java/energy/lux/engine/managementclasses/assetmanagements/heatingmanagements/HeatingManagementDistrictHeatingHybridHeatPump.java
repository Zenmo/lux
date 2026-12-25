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
public class HeatingManagementDistrictHeatingHybridHeatPump implements I_HeatingManagement {
    private boolean isInitialized = false;
    private GCDistrictHeating gc;
    private TimeParameters timeParameters;
    private final List<OL_GridConnectionHeatingType> validHeatingTypes =
            Arrays.asList(OL_GridConnectionHeatingType.HYBRID_HEATPUMP);
    private OL_GridConnectionHeatingType currentHeatingType;
    private EAConversionHeatPump heatPumpAsset;
    private EAConversionGasBurner gasBurnerAsset;
    private HeatingPreferences heatingPreferences;

    /**
     * Default constructor for serialization.
     */
    public HeatingManagementDistrictHeatingHybridHeatPump() {
    }

    public HeatingManagementDistrictHeatingHybridHeatPump(
            GridConnection gc,
            TimeParameters timeParameters,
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
    public void manageHeating(TimeVariables timeVariables) {
        if (!isInitialized) {
            this.initializeAssets();
        }

        double currentHeatRequest_kW = max(0.0, HeatingFunctionLibrary.calculateCurrentHeatBalanceOnHeatGrid_kW(gc));
        double heatPumpCapacity_kW = heatPumpAsset.getOutputCapacity_kW();
        double gasBurnerCapacity_kW = gasBurnerAsset.getOutputCapacity_kW();
        if (currentHeatRequest_kW > heatPumpCapacity_kW + gasBurnerCapacity_kW) {
            throw new RuntimeException("Heating assets in " + this.getClass() + " do not have sufficient capacity.");
        }

        double heatPumpDemand_kW;
        double gasBurnerDemand_kW;
        // Prefer the heat pump while its coefficient of performance stays above the economic threshold.
        if (heatPumpAsset.getCoefficientOfPerformance() > 3.0) {
            heatPumpDemand_kW = min(currentHeatRequest_kW, heatPumpCapacity_kW);
            gasBurnerDemand_kW = max(0.0, currentHeatRequest_kW - heatPumpDemand_kW);
        } else {
            gasBurnerDemand_kW = min(currentHeatRequest_kW, gasBurnerCapacity_kW);
            heatPumpDemand_kW = max(0.0, currentHeatRequest_kW - gasBurnerDemand_kW);
        }

        gc.updateFlexAssetFlows(
                heatPumpAsset,
                heatPumpCapacity_kW > 0 ? heatPumpDemand_kW / heatPumpCapacity_kW : 0.0,
                timeVariables
        );
        gc.updateFlexAssetFlows(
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
        if (gc.heatingAssets.size() != 2) {
            throw new RuntimeException(this.getClass() + " requires a heat pump and a gas burner.");
        }
        this.heatPumpAsset = null;
        this.gasBurnerAsset = null;
        for (EAConversion asset : gc.heatingAssets) {
            if (asset instanceof EAConversionHeatPump heatpump) {
                this.heatPumpAsset = heatpump;
            } else if (asset instanceof EAConversionGasBurner gasBurner) {
                this.gasBurnerAsset = gasBurner;
            }
        }
        if (this.heatPumpAsset == null || this.gasBurnerAsset == null) {
            throw new RuntimeException(this.getClass() + " requires both EAConversionHeatPump and EAConversionGasBurner.");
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
    public void setHeatingPreferences(HeatingPreferences heatingPreferences) {
        this.heatingPreferences = heatingPreferences;
    }

    @Override
    public HeatingPreferences getHeatingPreferences() {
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
