package energy.lux.Engine.ManagementClasses.AggregatorManagements.AggregatorBatteryManagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import energy.lux.Engine.Actors.EnergyCoop;
import energy.lux.Engine.DataClasses.J_TimeVariables;

/**
 * J_AggregatorBatteryManagementOff
 */
@JsonAutoDetect(
        //
fieldVisibility = Visibility.ANY,
        getterVisibility = Visibility.NONE,
        isGetterVisibility = Visibility.NONE,
        setterVisibility = Visibility.NONE,
        creatorVisibility = Visibility.NONE
        )
public class J_AggregatorBatteryManagementOff implements I_AggregatorBatteryManagement {
    /**
     * This number is here for model snapshot storing purpose<br>
     * It needs to be changed when this class gets changed
     */
    private static final long serialVersionUID = 1L;
    EnergyCoop energyCoop;

    /**
     * Default constructor
     */
    public J_AggregatorBatteryManagementOff() {
    }

    public J_AggregatorBatteryManagementOff(EnergyCoop energyCoop) {
        this.energyCoop = energyCoop;
    }

    public void manageExternalBatterySetpoints(J_TimeVariables timeVariables) {
        // Do nothing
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
        return this.energyCoop;
    }

    // Store and reset states
    public void storeStatesAndReset() {
        // Nothing to store/reset
    }
}
