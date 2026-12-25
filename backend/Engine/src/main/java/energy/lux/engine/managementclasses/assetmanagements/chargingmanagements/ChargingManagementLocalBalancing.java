package energy.lux.engine.managementclasses.assetmanagements.chargingmanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.*;

/**
 * ChargingManagementLocalBalancing
 */
public class ChargingManagementLocalBalancing implements I_ChargingManagement {
    private GridConnection gc;
    private TimeParameters timeParameters;
    private OL_ChargingAttitude activeChargingType = OL_ChargingAttitude.BALANCE_LOCAL;
    private double filterTimeScale_h = 5 * 24;
    private double filterDifferenceGain_r;
    private double initialValueGCdemandLowPassed_kW = 0.5;
    private double GCdemandLowPassed_kW = this.initialValueGCdemandLowPassed_kW;
    private boolean v2gActive = false;
    // Stored
    private double storedGCdemandLowPassed_kW;

    /**
     * Default constructor
     */
    public ChargingManagementLocalBalancing() {
    }

    public ChargingManagementLocalBalancing(GridConnection gc, TimeParameters timeParameters) {
        this.gc = gc;
        this.timeParameters = timeParameters;
        this.filterDifferenceGain_r = 1 / (filterTimeScale_h / timeParameters.getTimeStep_h());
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

    public Agent getParentAgent() {
        return this.gc;
    }

    public void storeStatesAndReset() {
        this.storedGCdemandLowPassed_kW = this.GCdemandLowPassed_kW;
        this.GCdemandLowPassed_kW = this.initialValueGCdemandLowPassed_kW;
    }

    public void restoreStates() {
        this.GCdemandLowPassed_kW = this.storedGCdemandLowPassed_kW;
    }

    @Override
    public String toString() {
        return "Active charging type: " + this.activeChargingType;
    }

    /**
     * Uses the flexibility of the EVs to flatten the local load: charges more when the load is below its average and
     * less when it is above. The battery does not have to be full at departure, but a setpoint that would
     * leave too little time to charge for the next trip is raised.
     */
    public void manageCharging(ChargePoint chargePoint, TimeVariables timeVariables) {
        double time_h = timeVariables.getTime_h();
        double timeStep_h = timeParameters.getTimeStep_h();
        // Use current GC-load (so without EV charging!) as an 'equivalent price' signal, and use EV
        // battery flexibility to make local load flatter.
        double currentBalanceBeforeElectricVehicle_kW = gc.currentBalanceFlowsMap_kW.get(OL_EnergyCarriers.ELECTRICITY);
        GCdemandLowPassed_kW += (currentBalanceBeforeElectricVehicle_kW - GCdemandLowPassed_kW) * filterDifferenceGain_r;

        // 'Optimal' value depends on the relative magnitude of the peaks/dips in the GCdemand-before-EV compared to
        // the total charging volume. Too high flexgain could quickly 'drain' flexiblity, too small would mean that
        // peaks/valleys are not filled as much as possible.
        double flexGainManual_r = 0.2;
        // Divided by the number of sessions to prevent overcompensation from multiple chargeSessions.
        double shareOfLocalBalance_r = 1 / (double) max(1, chargePoint.getCurrentNumberOfChargeRequests());

        for (I_ChargingRequest chargingRequest : chargePoint.getCurrentActiveChargingRequests()) {
            double maximumChargingCapacity_kW = chargePoint.getMaximumChargingCapacity_kW(chargingRequest);
            // For the next trip, not for a full battery
            double remainingChargeDemand_kWh = max(0, chargingRequest.getRemainingChargeDemand_kWh());
            // Time left before charging at max power has to start
            double remainingFlexTime_h = chargePoint.getChargeDeadline_h(chargingRequest) - time_h;
            double timeUntilChargingMustBeDone_h =
                    remainingFlexTime_h + remainingChargeDemand_kWh / maximumChargingCapacity_kW;

            double averagePowerDemandTillTrip_kW =
                    remainingChargeDemand_kWh / max(timeStep_h, timeUntilChargingMustBeDone_h);

            double chargeSetpoint_kW = averagePowerDemandTillTrip_kW
                    + (GCdemandLowPassed_kW - currentBalanceBeforeElectricVehicle_kW)
                    * shareOfLocalBalance_r * min(1, max(0, remainingFlexTime_h) * flexGainManual_r);

            boolean canDischarge = this.v2gActive
                    && chargePoint.getV2GCapable()
                    && chargingRequest.getV2GCapable()
                    && remainingFlexTime_h > 1;
            if (!canDischarge) {
                chargeSetpoint_kW = max(0, chargeSetpoint_kW);
            }

            // The least power now with which max power from the next timestep on still meets the deadline
            double minimumSetpoint_kW = min(
                    min(maximumChargingCapacity_kW, remainingChargeDemand_kWh / timeStep_h),
                    maximumChargingCapacity_kW * (1 - remainingFlexTime_h / timeStep_h)
            );
            chargeSetpoint_kW = max(chargeSetpoint_kW, minimumSetpoint_kW);

            // Send the chargepower setpoint to the chargepoint
            chargePoint.charge(chargingRequest, chargeSetpoint_kW, timeVariables, gc);
        }
    }
}
