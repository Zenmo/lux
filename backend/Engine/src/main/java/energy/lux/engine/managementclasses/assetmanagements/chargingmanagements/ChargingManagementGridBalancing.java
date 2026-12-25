package energy.lux.engine.managementclasses.assetmanagements.chargingmanagements;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_ChargingAttitude;

/**
 * ChargingManagementGridBalancing
 */
public class ChargingManagementGridBalancing implements I_ChargingManagement {
    private GridConnection gc;
    private TimeParameters timeParameters;
    private double timeStep_h;
    private OL_ChargingAttitude activeChargingType = OL_ChargingAttitude.BALANCE_GRID;
    private boolean v2gActive = false;

    /**
     * Default constructor
     */
    public ChargingManagementGridBalancing() {
    }

    public ChargingManagementGridBalancing(GridConnection gc, TimeParameters timeParameters) {
        this.gc = gc;
        this.timeParameters = timeParameters;
        this.timeStep_h = timeParameters.getTimeStep_h();
    }

    public OL_ChargingAttitude getCurrentChargingType() {
        return activeChargingType;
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
     * One of the simplest charging algorithms.
     */
    public void manageCharging(ChargePoint chargePoint, TimeVariables timeVariables) {
        double time_h = timeVariables.getTime_h();

        for (I_ChargingRequest chargeRequest : chargePoint.getCurrentActiveChargingRequests()) {
            double chargeSetpoint_kW = 0;
            double maximumChargePower = chargePoint.getMaximumChargingCapacity_kW(chargeRequest);
            double remainingChargeDemand_kWh = chargeRequest
                // Can be negative if recharging is not needed for
                .getRemainingChargeDemand_kWh();
            // next trip!
            GridNode parentNode = gc.parentNodeElectric;
            double currentBalanceOnGridNodeWithoutElectricVehicle_kW =
                    parentNode.currentLoad_kW - parentNode.getCurrentChargingPowerBalancingThisGridNode_kW();
            double gridNodeLowPassedLoad_kW = parentNode.lowPassedLoadFilter_kW;

            double nextTripStartTime_h = chargeRequest.getLeaveTime_h();
            // Margin to be ready with charging before start of next trip
            double chargeTimeMargin_h = 0.5;
            double chargeDeadline_h =
                    nextTripStartTime_h - remainingChargeDemand_kWh / maximumChargePower - chargeTimeMargin_h;
            // measure of flexiblity left in current charging session.
            double // measure of flexiblity left in current charging session.
            remainingFlexTime_h = chargeDeadline_h - time_h;
            double remainingTimeToCharge = nextTripStartTime_h - time_h - chargeTimeMargin_h;

            if (time_h >= chargeDeadline_h && remainingChargeDemand_kWh > 0) {
                // Must-charge time at max charging power
                chargeSetpoint_kW = min(maximumChargePower, remainingChargeDemand_kWh / this.timeStep_h);
            } else {
                double flexGainManual_r = 0.8;
                double flexGain_r =
                        // how strongly to 'follow' currentBalanceBeforeElectricVehicle_kW ->
                1 / max(1, (double) parentNode.getCurrentNumberOfChargeRequestsBalancingThisGridNode()) * flexGainManual_r;
                // influenced by the amount of charging chargers at this
                // momment
                chargeSetpoint_kW = max(
                        0,
                                chargeRequest.getRemainingAverageChargingDemand_kW(time_h)
                        + (gridNodeLowPassedLoad_kW - currentBalanceOnGridNodeWithoutElectricVehicle_kW) * (min(1, flexGain_r))
                );
                if (this.v2gActive
                        && chargePoint.getV2GCapable()
                        && chargeRequest.getV2GCapable()
                        && remainingFlexTime_h > 1
                        && chargeSetpoint_kW == 0) {
                    // Surpluss flexibility
                    chargeSetpoint_kW = min(
                            0,
                                    chargeRequest.getRemainingAverageChargingDemand_kW(time_h)
                            + (gridNodeLowPassedLoad_kW - currentBalanceOnGridNodeWithoutElectricVehicle_kW) * (min(1, flexGain_r))
                    );
                }
            }
            // Send the chargepower setpoint to the chargepoint
            chargePoint.charge(chargeRequest, chargeSetpoint_kW, timeVariables, gc);
        }
    }

    // Get parentagent
    public Agent getParentAgent() {
        return this.gc;
    }

    // Store and reset states
    public void storeStatesAndReset() {}
}
