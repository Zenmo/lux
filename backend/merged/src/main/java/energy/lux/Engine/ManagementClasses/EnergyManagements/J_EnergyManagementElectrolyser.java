package energy.lux.Engine.ManagementClasses.EnergyManagements;

import energy.lux.Engine.GridConnection;
import energy.lux.Engine.DataClasses.J_TimeParameters;
import energy.lux.Engine.DataClasses.J_TimeVariables;
import energy.lux.Engine.ManagementClasses.ChargingManagements.I_ChargingManagement;
import energy.lux.Engine.ManagementClasses.CurtailManagements.I_CurtailManagement;
import energy.lux.Engine.ManagementClasses.ElectrolyserManagements.I_ElectrolyserManagement;
import energy.lux.Engine.ManagementClasses.HeatingManagements.I_HeatingManagement;
import energy.lux.Engine.ManagementClasses.I_AssetManagement;

import energy.lux.Engine.EnergyAssets.J_EAFlex;
import energy.lux.Engine.OptionLists.OL_ChargingAttitude;
import energy.lux.Engine.OptionLists.OL_GridConnectionHeatingType;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import java.util.*;

/**
 * J_EnergyManagementElectrolyser
 */
public class J_EnergyManagementElectrolyser implements I_EnergyManagement {
    private GridConnection GC;
    private J_TimeParameters timeParameters;
    List<Class<? extends I_AssetManagement>> internalAssetManagements = new ArrayList<>();
    // Inherent asset management that the EMS handles itself
    List<Class<? extends I_AssetManagement>> supportedExternalAssetManagements =
            new ArrayList<>(Arrays.asList(I_ElectrolyserManagement.class, I_CurtailManagement.class));
    Map<Class<? extends I_AssetManagement>, I_AssetManagement> activeExternalAssetManagements = new HashMap();
    boolean isChecked = false;

    /**
     * Empty constructor for serialization
     */
    public J_EnergyManagementElectrolyser() {
    }

    /**
     * Default constructor
     */
    public J_EnergyManagementElectrolyser(GridConnection GC, J_TimeParameters timeParameters) {
        this.GC = GC;
        this.timeParameters = timeParameters;
    }

    public void manageFlexAssets(J_TimeVariables timeVariables) {
        if (!isChecked) {
            this.checkConfiguration(GC.c_flexAssets);
        }
        // 1. Call Electrolyser management
        if (this.getExternalAssetManagement(I_ElectrolyserManagement.class) != null) {
            this.getExternalAssetManagement(I_ElectrolyserManagement.class).manageElectrolyser(timeVariables);
        }
        // 2. Call curtailment management
        if (this.getExternalAssetManagement(I_CurtailManagement.class) != null) {
            this.getExternalAssetManagement(I_CurtailManagement.class).manageCurtailment(timeVariables);
        }
    }

    public boolean getV2GActive() {
        if (this.getExternalAssetManagement(I_ChargingManagement.class) != null) {
            return this.getExternalAssetManagement(I_ChargingManagement.class).getV2GActive();
        } else {
            return false;
        }
    }

    public OL_ChargingAttitude getCurrentChargingType() {
        if (this.getExternalAssetManagement(I_ChargingManagement.class) != null) {
            return this.getExternalAssetManagement(I_ChargingManagement.class).getCurrentChargingType();
        } else {
            return OL_ChargingAttitude.NONE;
        }
    }

    public List<Class<? extends I_AssetManagement>> getSupportedExternalAssetManagements() {
        return this.supportedExternalAssetManagements;
    }

    public Map<Class<? extends I_AssetManagement>, I_AssetManagement> getActiveExternalAssetManagements() {
        return this.activeExternalAssetManagements;
    }

    public void setChecked(boolean isChecked) {
        this.isChecked = isChecked;
    }

    public void restoreStates() {
        activeExternalAssetManagements
            .values()
            .forEach(subManagement -> subManagement.restoreStates());
    }

    @Override
    public String toString() {
        String outputString = "J_EnergyManagementDefault: \n" + "Active internal managements: \n";
        for (Class<? extends I_AssetManagement> internalAssetManagement : this.internalAssetManagements) {
            outputString += "-" + internalAssetManagement + "\n";
        }
        outputString += "\n" + "Active external managements: \n";
        for (I_AssetManagement activeExternalAssetManagement : this.activeExternalAssetManagements.values()) {
            outputString += "-" + activeExternalAssetManagement.toString() + "\n";
        }
        return outputString;
    }

    // Specific child management activation
    public void setV2GActive(boolean enableV2G) {
        if (this.getExternalAssetManagement(I_ChargingManagement.class) != null) {
            this.getExternalAssetManagement(I_ChargingManagement.class).setV2GActive(enableV2G);
        }
    }

    // Get child management types
    public OL_GridConnectionHeatingType getCurrentHeatingType() {
        if (this.getExternalAssetManagement(I_HeatingManagement.class) != null) {
            return this.getExternalAssetManagement(I_HeatingManagement.class).getCurrentHeatingType();
        } else {
            return OL_GridConnectionHeatingType.NONE;
        }
    }

    // Get inherent, supported and active Asset management classes
    public List<Class<? extends I_AssetManagement>> getInternalAssetManagements() {
        return this.internalAssetManagements;
    }

    //// Checks
    public void checkConfigurationEMSSpecific(List<J_EAFlex> flexAssetsGCList) {}

    //// Store and reset states
    public void storeStatesAndReset() {
        activeExternalAssetManagements
            .values()
            .forEach(subManagement -> subManagement.storeStatesAndReset());
    }
}
