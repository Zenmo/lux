package energy.lux.engine.managementclasses.assetmanagements.batterymanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.gridconnections.GridConnection;

/**
 * BatteryManagementOff
 */
public class BatteryManagementOff implements I_BatteryManagement {
    /**
     * This number is here for model snapshot storing purpose<br>
     * It needs to be changed when this class gets changed
     */
    private static final long serialVersionUID = 1L;
    GridConnection gc;
    private TimeParameters timeParameters;

    /**
     * Default constructor
     */
    public BatteryManagementOff() {
    }

    public BatteryManagementOff(GridConnection gc, TimeParameters timeParameters) {
        this.gc = gc;
        this.timeParameters = timeParameters;
    }

    public void manageBattery(TimeVariables timeVariables) {
        if (gc.p_batteryAsset != null && gc.p_batteryAsset.getStorageCapacity_kWh() > 0) {
            gc.f_updateFlexAssetFlows(gc.p_batteryAsset, 0.0, timeVariables);
        }
    }

    public void restoreStates() {
        // Nothing to store/reset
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
        // Nothing to store/reset
    }
}
