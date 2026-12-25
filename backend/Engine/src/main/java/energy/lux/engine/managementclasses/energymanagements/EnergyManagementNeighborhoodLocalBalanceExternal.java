package energy.lux.engine.managementclasses.energymanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.EAFlex;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.I_AssetManagement;
import energy.lux.engine.managementclasses.assetmanagements.backupgeneratormanagements.I_BackupGeneratorManagement;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.I_BatteryManagement;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.BatteryManagementSelfConsumption;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.I_ChargingManagement;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.ChargingManagementLocalBalancing;
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.I_CurtailManagement;
import energy.lux.engine.managementclasses.assetmanagements.flexprofilemanagements.I_FlexProfileManagement;
import energy.lux.engine.managementclasses.assetmanagements.flexprofilemanagements.FlexProfileManagementHeatprofileNeighborhood;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.I_HeatingManagement;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.HeatingManagementNeighborhood;
import energy.lux.engine.optionlists.*;

import java.util.*;

public class EnergyManagementNeighborhoodLocalBalanceExternal implements I_EnergyManagement {
    private GridConnection GC;
    private TimeParameters timeParameters;
    List<Class<? extends I_AssetManagement>> internalAssetManagements = new ArrayList<>();
    List<Class<? extends I_AssetManagement>> supportedExternalAssetManagements = new ArrayList<>(Arrays.asList(
            HeatingManagementNeighborhood.class,
            ChargingManagementLocalBalancing.class,
            BatteryManagementSelfConsumption.class,
            I_BackupGeneratorManagement.class,
            I_CurtailManagement.class,
            FlexProfileManagementHeatprofileNeighborhood.class
    ));
    Map<Class<? extends I_AssetManagement>, I_AssetManagement> activeExternalAssetManagements = new HashMap();
    boolean isChecked = false;

    public EnergyManagementNeighborhoodLocalBalanceExternal() {
    }

    public EnergyManagementNeighborhoodLocalBalanceExternal(GridConnection GC, TimeParameters timeParameters) {
        this.GC = GC;
        this.timeParameters = timeParameters;
    }

    public void manageFlexAssets(TimeVariables timeVariables) {
        if (!isChecked) {
            this.checkConfiguration(GC.c_flexAssets);
        }

        if (this.getExternalAssetManagement(I_FlexProfileManagement.class) != null) {
            this.getExternalAssetManagement(I_FlexProfileManagement.class).manageFlexProfiles(timeVariables);
        }

        if (this.getExternalAssetManagement(I_HeatingManagement.class) != null) {
            this.getExternalAssetManagement(I_HeatingManagement.class).manageHeating(timeVariables);
        }

        if (this.getExternalAssetManagement(I_ChargingManagement.class) != null) {
            this.getExternalAssetManagement(I_ChargingManagement.class)
                    .manageCharging(GC.getChargePoint(), timeVariables);
        }

        if (this.getExternalAssetManagement(I_BatteryManagement.class) != null) {
            this.getExternalAssetManagement(I_BatteryManagement.class).manageBattery(timeVariables);
        }

        if (this.getExternalAssetManagement(I_BackupGeneratorManagement.class) != null) {
            this.getExternalAssetManagement(I_BackupGeneratorManagement.class).manageBackupGenerator(timeVariables);
        }

        if (this.getExternalAssetManagement(I_CurtailManagement.class) != null) {
            this.getExternalAssetManagement(I_CurtailManagement.class).manageCurtailment(timeVariables);
        }
    }

    public void setV2GActive(boolean enableV2G) {
        if (this.getExternalAssetManagement(I_ChargingManagement.class) != null) {
            this.getExternalAssetManagement(I_ChargingManagement.class).setV2GActive(enableV2G);
        }
    }

    public boolean getV2GActive() {
        if (this.getExternalAssetManagement(I_ChargingManagement.class) != null) {
            return this.getExternalAssetManagement(I_ChargingManagement.class).getV2GActive();
        } else {
            return false;
        }
    }

    public OL_GridConnectionHeatingType getCurrentHeatingType() {
        if (this.getExternalAssetManagement(I_HeatingManagement.class) != null) {
            return this.getExternalAssetManagement(I_HeatingManagement.class).getCurrentHeatingType();
        } else {
            return OL_GridConnectionHeatingType.NONE;
        }
    }

    public OL_ChargingAttitude getCurrentChargingType() {
        if (this.getExternalAssetManagement(I_ChargingManagement.class) != null) {
            return this.getExternalAssetManagement(I_ChargingManagement.class).getCurrentChargingType();
        } else {
            return OL_ChargingAttitude.NONE;
        }
    }

    public List<Class<? extends I_AssetManagement>> getInternalAssetManagements() {
        return this.internalAssetManagements;
    }

    public List<Class<? extends I_AssetManagement>> getSupportedExternalAssetManagements() {
        return this.supportedExternalAssetManagements;
    }

    public Map<Class<? extends I_AssetManagement>, I_AssetManagement> getActiveExternalAssetManagements() {
        return this.activeExternalAssetManagements;
    }

    public void checkConfigurationEnergyManagementSpecific(List<EAFlex> flexAssetsGCList) {
    }

    public void setChecked(boolean isChecked) {
        this.isChecked = isChecked;
    }

    public void storeStatesAndReset() {
        activeExternalAssetManagements.values().forEach(subManagement -> subManagement.storeStatesAndReset());
    }

    public void restoreStates() {
        activeExternalAssetManagements.values().forEach(subManagement -> subManagement.restoreStates());
    }

    @Override
    public String toString() {
        String outputString = "EnergyManagementNeighborhoodLocalBalanceExternal: \n" + "Active internal managements: \n";
        for (Class<? extends I_AssetManagement> internalAssetManagement : this.internalAssetManagements) {
            outputString += "-" + internalAssetManagement + "\n";
        }
        outputString += "\n" + "Active external managements: \n";
        for (I_AssetManagement activeExternalAssetManagement : this.activeExternalAssetManagements.values()) {
            outputString += "-" + activeExternalAssetManagement.toString() + "\n";
        }
        return outputString;
    }
}
