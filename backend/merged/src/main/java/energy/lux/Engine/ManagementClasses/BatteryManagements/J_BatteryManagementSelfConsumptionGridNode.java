package energy.lux.Engine.ManagementClasses.BatteryManagements;

import energy.lux.Engine.GridConnection;
import energy.lux.Engine.DataClasses.J_TimeParameters;
import energy.lux.Engine.DataClasses.J_TimeVariables;

import energy.lux.Engine.OptionLists.OL_EnergyCarriers;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;

/**
 * J_BatteryManagementSelfConsumption1
 */
@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE, setterVisibility = Visibility.NONE, creatorVisibility = Visibility.NONE)
public class J_BatteryManagementSelfConsumptionGridNode implements I_BatteryManagement {
    private GridConnection gc;
    private J_TimeParameters timeParameters;

    /**
     * Default constructor
     */
    public J_BatteryManagementSelfConsumptionGridNode() {
    }

    public J_BatteryManagementSelfConsumptionGridNode(GridConnection gc, J_TimeParameters timeParameters) {
        this.gc = gc;
        this.timeParameters = timeParameters;
    }

    public void restoreStates() {
        // Nothing to restore
    }

    @Override
    public String toString() {
        return super.toString();
    }

    /**
     * One of the simplest battery algorithms. This algorithm tries to steer the GridConnection load
     * towards 0. If there is overproduction and room in the battery it will charge. If there is more
     * consumption than production it will discharge the battery to make up for the difference untill
     * the battery is empty.
     */
    public void manageBattery(J_TimeVariables timeVariables) {
        if (gc.p_batteryAsset != null && gc.p_batteryAsset.getStorageCapacity_kWh() > 0) {
            double nodePreviousLoad_kW = gc.p_parentNodeElectric.v_currentLoad_kW;
            double chargeSetpoint_kW =
                    -(nodePreviousLoad_kW - gc.p_batteryAsset.getLastFlows().get(OL_EnergyCarriers.ELECTRICITY));

            gc.f_updateFlexAssetFlows(
                    gc.p_batteryAsset,
                    chargeSetpoint_kW / gc.p_batteryAsset.getCapacityElectric_kW(),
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
