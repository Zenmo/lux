package energy.lux.engine.managementclasses.assetmanagements.batterymanagements;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_ProfileUnits;

/**
 * BatteryManagementProfile
 */
public class BatteryManagementProfile implements I_BatteryManagement {
    private GridConnection gc;
    private TimeParameters timeParameters;
    private ProfilePointer batteryProfilePointer_kW;

    /**
     * Empty constructor for serialization purposes
     */
    public BatteryManagementProfile() {
    }

    /**
     * Default constructor
     */
    public BatteryManagementProfile(GridConnection gc, TimeParameters timeParameters) {
        this.gc = gc;
        this.timeParameters = timeParameters;
    }

    /**
     * Default constructor Setting profile pointer aswell
     */
    public BatteryManagementProfile(
            GridConnection gc,
            TimeParameters timeParameters,
            ProfilePointer batteryProfilePointer_kW
    ) {
        this.gc = gc;
        this.timeParameters = timeParameters;
        setProfilePointer(batteryProfilePointer_kW);
    }

    public void setProfilePointer(ProfilePointer batteryProfilePointer_kW) {
        if (batteryProfilePointer_kW.getProfileUnits() == OL_ProfileUnits.KW) {
            this.batteryProfilePointer_kW = batteryProfilePointer_kW;
        } else {
            throw new RuntimeException(
                    "Trying to set a profile for BatteryManagementProfile with the wrong unit type! ( "
                    + batteryProfilePointer_kW.getProfileUnits()
                    + " ), this is not allowed. The unit type KW is mandatory."
            );
        }
    }

    public void restoreStates() {
        // Nothing to restore
    }

    @Override
    public String toString() {
        return "BatteryManagementProfile with profilePointer: " + batteryProfilePointer_kW;
    }

    /**
     * This algorithm follows the set profile.
     */
    public void manageBattery(TimeVariables timeVariables) {
        if (gc.p_batteryAsset != null
                && gc.p_batteryAsset.getStorageCapacity_kWh() > 0
                && batteryProfilePointer_kW != null) {
            gc.f_updateFlexAssetFlows(
                    gc.p_batteryAsset,
                    batteryProfilePointer_kW.getCurrentValue() / gc.p_batteryAsset.getCapacityElectric_kW(),
                    timeVariables
            );
        }
    }

    // Get parentagent
    public Agent getParentAgent() {
        return this.gc;
    }

    // Store and reset states
    public void storeStatesAndReset() {
        // Nothing to store and reset
    }
}
