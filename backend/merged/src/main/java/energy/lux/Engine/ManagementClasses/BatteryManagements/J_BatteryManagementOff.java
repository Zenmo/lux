package energy.lux.Engine.ManagementClasses.BatteryManagements;

import energy.lux.Engine.GridConnection;
import energy.lux.Engine.DataClasses.J_TimeParameters;
import energy.lux.Engine.DataClasses.J_TimeVariables;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;

/**
 * J_BatteryManagementOff
 */
@JsonAutoDetect(
        //
fieldVisibility = Visibility.ANY,
        getterVisibility = Visibility.NONE,
        isGetterVisibility = Visibility.NONE,
        setterVisibility = Visibility.NONE,
        creatorVisibility = Visibility.NONE
        )
public class J_BatteryManagementOff implements I_BatteryManagement {
    /**
     * This number is here for model snapshot storing purpose<br>
     * It needs to be changed when this class gets changed
     */
    private static final long serialVersionUID = 1L;
    GridConnection gc;
    private J_TimeParameters timeParameters;

    /**
     * Default constructor
     */
    public J_BatteryManagementOff() {
    }

    public J_BatteryManagementOff(GridConnection gc, J_TimeParameters timeParameters) {
        this.gc = gc;
        this.timeParameters = timeParameters;
    }

    public void manageBattery(J_TimeVariables timeVariables) {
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
