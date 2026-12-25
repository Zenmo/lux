package energy.lux.engine.managementclasses.assetmanagements.chargingmanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_ChargingAttitude;
import java.util.*;

/**
 * ChargingManagementExternalSetpoint
 */
public class ChargingManagementExternalSetpoint implements I_ChargingManagement {
    private GridConnection gc;
    private TimeParameters timeParameters;
    private OL_ChargingAttitude activeChargingType = OL_ChargingAttitude.CUSTOM;
    private boolean v2gActive = false;
    // Transient (not saved): set again every timestep, and a map with object keys cannot be read back from JSON
    private transient Map<I_ChargingRequest, Double> chargingSetpointsMap_kW = new HashMap<>();

    /**
     * Default constructor
     */
    public ChargingManagementExternalSetpoint() {
    }

    public ChargingManagementExternalSetpoint(GridConnection gc, TimeParameters timeParameters) {
        this.gc = gc;
        this.timeParameters = timeParameters;
    }

    public OL_ChargingAttitude getCurrentChargingType() {
        return activeChargingType;
    }

    public void setChargingSetpoints(Map<I_ChargingRequest, Double> chargingSetpointsMap_kW) {
        this.chargingSetpointsMap_kW = chargingSetpointsMap_kW;
    }

    public void setV2GActive(boolean activateV2G) {
        this.v2gActive = activateV2G;
        this.gc.electricVehicles.forEach(
                // NEEDED TO HAVE EV ASSET IN CORRECT assetFlowCatagory
        electricVehicle -> electricVehicle.setV2GActive(activateV2G));
        this.gc.chargingSessions.forEach(
                // NEEDED TO HAVE CS ASSET IN CORRECT assetFlowCatagory
        chargingSession -> chargingSession.setV2GActive(activateV2G));
    }

    public boolean getV2GActive() {
        return this.v2gActive;
    }

    public boolean supportsV2G() {
        return true;
    }

    public void restoreStates() {}

    @Override
    public String toString() {
        return "Active charging type: " + this.activeChargingType;
    }

    /**
     * One of the simplest charging algorithms. Charges at full power untill the battery is full or
     * the next trip starts.
     */
    public void manageCharging(ChargePoint chargePoint, TimeVariables timeVariables) {
        for (I_ChargingRequest chargingRequest : chargePoint.getCurrentActiveChargingRequests()) {
            if (chargingSetpointsMap_kW.keySet().contains(chargingRequest)) {
                if (chargingSetpointsMap_kW.get(chargingRequest) < 0
                        && (!this.v2gActive || !chargingRequest.getV2GCapable())) {
                    throw new RuntimeException(
                            "Trying to discharge a vehicle using an external setpoint while V2G is not activated or possible."
                    );
                }
                chargePoint.charge(chargingRequest, chargingSetpointsMap_kW.get(chargingRequest), timeVariables, gc);
            } else {
                // chargerequest not found in external setpoints map: Don't charge.
                chargePoint.charge(chargingRequest, 0, timeVariables, gc);
            }
        }
        chargingSetpointsMap_kW = new HashMap<>();
    }

    // Store and reset states
    public void storeStatesAndReset() {
        chargingSetpointsMap_kW = new HashMap<>();
    }
}
