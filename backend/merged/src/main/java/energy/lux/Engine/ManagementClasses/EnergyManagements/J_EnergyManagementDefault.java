package energy.lux.Engine.ManagementClasses.EnergyManagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import energy.lux.Engine.DataClasses.*;
import energy.lux.Engine.EnergyAssets.J_EAFlex;
import energy.lux.Engine.GridConnections.GridConnection;
import energy.lux.Engine.ManagementClasses.AssetManagements.BackupGeneratorManagements.I_BackupGeneratorManagement;
import energy.lux.Engine.ManagementClasses.AssetManagements.BatteryManagements.I_BatteryManagement;
import energy.lux.Engine.ManagementClasses.AssetManagements.ChargingManagements.I_ChargingManagement;
import energy.lux.Engine.ManagementClasses.AssetManagements.CurtailManagements.I_CurtailManagement;
import energy.lux.Engine.ManagementClasses.AssetManagements.FlexProfileManagements.*;
import energy.lux.Engine.ManagementClasses.AssetManagements.HeatingManagements.*;
import energy.lux.Engine.ManagementClasses.AssetManagements.I_AssetManagement;
import energy.lux.Engine.OptionLists.*;
import java.util.*;

/**
 * J_EnergyManagementDefault
 */
@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE, setterVisibility = Visibility.NONE, creatorVisibility = Visibility.NONE)
public class J_EnergyManagementDefault implements I_EnergyManagement {
    private GridConnection GC;
    private J_TimeParameters timeParameters;
    List<Class<? extends I_AssetManagement>> internalAssetManagements = new ArrayList<>();
    // Inherent asset management that the EMS handles itself
    List<Class<? extends I_AssetManagement>> supportedExternalAssetManagements = new ArrayList<>(Arrays.asList(
            // J_HeatingManagementSimple.class,
            I_HeatingManagement.class,
            I_ChargingManagement.class,
            I_BatteryManagement.class,
            I_BackupGeneratorManagement.class,
            I_CurtailManagement.class,
            J_FlexProfileManagementDefault.class
    ));
    Map<Class<? extends I_AssetManagement>, I_AssetManagement> activeExternalAssetManagements = new HashMap();
    boolean isChecked = false;

    /**
     * Empty constructor for serialization
     */
    public J_EnergyManagementDefault() {
    }

    /**
     * Default constructor
     */
    public J_EnergyManagementDefault(GridConnection GC, J_TimeParameters timeParameters) {
        this.GC = GC;
        this.timeParameters = timeParameters;
    }

    public void manageFlexAssets(J_TimeVariables timeVariables) {
        if (!isChecked) {
            this.checkConfiguration(GC.c_flexAssets);
        }
        // 1. Flex profile management (only default)
        if (this.getExternalAssetManagement(I_FlexProfileManagement.class) != null) {
            this.getExternalAssetManagement(I_FlexProfileManagement.class).manageFlexProfiles(timeVariables);
        }
        // 2. Call Heating management
        if (this.getExternalAssetManagement(I_HeatingManagement.class) != null) {
            this.getExternalAssetManagement(I_HeatingManagement.class).manageHeating(timeVariables);
        }
        // 3. Call Charging management
        if (this.getExternalAssetManagement(I_ChargingManagement.class) != null) {
            this.getExternalAssetManagement(I_ChargingManagement.class).manageCharging(
                    GC.f_getChargePoint(),
                    timeVariables
            );
        }
        // 4. Call Battery management
        if (this.getExternalAssetManagement(I_BatteryManagement.class) != null) {
            this.getExternalAssetManagement(I_BatteryManagement.class).manageBattery(timeVariables);
        }
        // 5. Call BackupGenerator management
        if (this.getExternalAssetManagement(I_BackupGeneratorManagement.class) != null) {
            this.getExternalAssetManagement(I_BackupGeneratorManagement.class).manageBackupGenerator(timeVariables);
        }
        // 6. Call curtailment management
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
