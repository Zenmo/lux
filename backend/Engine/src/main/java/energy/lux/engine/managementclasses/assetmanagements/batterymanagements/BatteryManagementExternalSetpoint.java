package energy.lux.engine.managementclasses.assetmanagements.batterymanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.gridconnections.GridConnection;

/**
 * BatteryManagementExternalSetpoint
 */
public class BatteryManagementExternalSetpoint implements I_BatteryManagement {
    GridConnection gc;
    private TimeParameters timeParameters;
    private double currentChargeSetpoint_kW = 0;
    private double storedCurrentChargeSetpoint_kW;

    /**
     * Default constructor
     */
    public BatteryManagementExternalSetpoint() {
    }

    public BatteryManagementExternalSetpoint(GridConnection gc, TimeParameters timeParameters) {
        this.gc = gc;
        this.timeParameters = timeParameters;
    }

    public double setChargeSetpoint_kW(double chargeSetpoint_kW) {
        if (gc.p_batteryAsset != null) {
            this.currentChargeSetpoint_kW = max(
                    min(chargeSetpoint_kW, gc.p_batteryAsset.getMaximumChargePower_kW()),
                    -gc.p_batteryAsset.getMaximumDischargePower_kW()
            );
        } else {
            this.currentChargeSetpoint_kW = 0.0;
        }
        return this.currentChargeSetpoint_kW;
    }

    public double getChargeSetpoint_kW() {
        return this.currentChargeSetpoint_kW;
    }

    public void manageBattery(TimeVariables timeVariables) {
        if (gc.p_batteryAsset != null && gc.p_batteryAsset.getStorageCapacity_kWh() > 0) {
            // Manage the battery with the set charge setpoint
            gc.updateFlexAssetFlows(
                    gc.p_batteryAsset,
                    this.currentChargeSetpoint_kW / gc.p_batteryAsset.getCapacityElectric_kW(),
                    timeVariables
            );
            // Reset the value again.
            this.currentChargeSetpoint_kW = 0;
        }
    }

    public void restoreStates() {
        this.currentChargeSetpoint_kW = this.storedCurrentChargeSetpoint_kW;
    }

    @Override
    public String toString() {
        return "BatteryManagementExternalSetpoint with currentChargeSetpoint_kW "
                + this.currentChargeSetpoint_kW
                + " kW";
    }

    // Get parentagent
    public Agent getParentAgent() {
        return this.gc;
    }

    // Store and reset states
    public void storeStatesAndReset() {
        this.storedCurrentChargeSetpoint_kW = currentChargeSetpoint_kW;
        this.currentChargeSetpoint_kW = 0;
    }
}
