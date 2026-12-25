package energy.lux.engine.managementclasses.assetmanagements.chargingmanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_ChargingAttitude;

/**
 * ChargingManagementSimple
 */
public class ChargingManagementSimple implements I_ChargingManagement {
    private GridConnection gc;
    private TimeParameters timeParameters;
    private OL_ChargingAttitude activeChargingType = OL_ChargingAttitude.SIMPLE;
    private boolean v2gActive = false;

    /**
     * Default constructor
     */
    public ChargingManagementSimple() {
    }

    public ChargingManagementSimple(GridConnection gc, TimeParameters timeParameters) {
        this.gc = gc;
        this.timeParameters = timeParameters;
    }

    public OL_ChargingAttitude getCurrentChargingType() {
        return activeChargingType;
    }

    public void setV2GActive(boolean activateV2G) {
        if (activateV2G) {
            throw new RuntimeException("Trying to Activate V2G for chargingManagement Simple -> Not supported");
        }
    }

    public boolean getV2GActive() {
        return this.v2gActive;
    }

    public boolean supportsV2G() {
        return false;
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
            double duration_h = chargingRequest.getLeaveTime_h() - timeVariables.getTime_h();
            if (duration_h <= 0) {
                traceln(
                        "ChargingRequest duration negative! leaveTime_h: %s, time_h %s",
                        chargingRequest.getLeaveTime_h(),
                        timeVariables.getTime_h()
                );
            }
            chargePoint.charge(
                    chargingRequest,
                    chargePoint.getMaximumChargingCapacity_kW(chargingRequest),
                    timeVariables,
                    gc
            );
        }
    }

    // Get parentagent
    public Agent getParentAgent() {
        return this.gc;
    }

    // Store and reset states
    public void storeStatesAndReset() {}
}
