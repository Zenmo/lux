package energy.lux.Engine.ManagementClasses.ChargingManagements;

import energy.lux.Engine.GridConnection;
import energy.lux.Engine.DataClasses.J_TimeParameters;
import energy.lux.Engine.DataClasses.J_TimeVariables;

import energy.lux.Engine.OptionLists.OL_ChargingAttitude;
import energy.lux.Engine.OptionLists.OL_EnergyCarriers;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;
import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;

/**
 * J_ChargingManagementLocalBalancing
 */
@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE, setterVisibility = Visibility.NONE, creatorVisibility = Visibility.NONE)
public class J_ChargingManagementLocalBalancing implements I_ChargingManagement {
    private GridConnection gc;
    private J_TimeParameters timeParameters;
    private OL_ChargingAttitude activeChargingType = OL_ChargingAttitude.BALANCE_LOCAL;
    private double filterTimeScale_h = 5 * 24;
    private double filterDiffGain_r;
    private double initialValueGCdemandLowPassed_kW = 0.5;
    private double GCdemandLowPassed_kW = this.initialValueGCdemandLowPassed_kW;
    private boolean V2GActive = false;
    // Stored
    private double storedGCdemandLowPassed_kW;

    /**
     * Default constructor
     */
    public J_ChargingManagementLocalBalancing() {
    }

    public J_ChargingManagementLocalBalancing(GridConnection gc, J_TimeParameters timeParameters) {
        this.gc = gc;
        this.timeParameters = timeParameters;
        this.filterDiffGain_r = 1 / (filterTimeScale_h / timeParameters.getTimeStep_h());
    }

    public OL_ChargingAttitude getCurrentChargingType() {
        return activeChargingType;
    }

    public void setV2GActive(boolean activateV2G) {
        this.V2GActive = activateV2G;
        this.gc.c_electricVehicles.forEach(
                // NEEDED TO HAVE EV ASSET IN CORRECT assetFlowCatagory
        ev -> ev.setV2GActive(activateV2G));
        this.gc.c_chargingSessions.forEach(
                // NEEDED TO HAVE CS ASSET IN CORRECT assetFlowCatagory
        cs -> cs.setV2GActive(activateV2G));
    }

    public boolean getV2GActive() {
        return this.V2GActive;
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
     * One of the simplest charging algorithms.
     */
    public void manageCharging(J_ChargePoint chargePoint, J_TimeVariables timeVariables) {
        double t_h = timeVariables.getT_h();
        // Use current GC-load (so without EV charging!) as an 'equivalent price' signal, and use EV
        // battery flexibility to make local load flatter.
        double currentBalanceBeforeEV_kW = gc.fm_currentBalanceFlows_kW.get(OL_EnergyCarriers.ELECTRICITY);
        GCdemandLowPassed_kW += (currentBalanceBeforeEV_kW - GCdemandLowPassed_kW) * filterDiffGain_r;

        for (I_ChargingRequest chargingRequest : chargePoint.getCurrentActiveChargingRequests()) {
            double chargeNeedForFullBattery_kWh =
                    chargingRequest.getStorageCapacity_kWh() - chargingRequest
                // try to charge completely.
                .getCurrentSOC_kWh();
            double remainingFlexTime_h = chargePoint
                // measure of flexiblity left in current charging session. (this relates to
                .getChargeDeadline_h(chargingRequest) - t_h;
            // minimum SoC need for next trip, not to a full battery!)
            double avgPowerDemandTillTrip_kW = chargeNeedForFullBattery_kWh / (chargingRequest
                // Avg power needed to achieve full battery
                .getLeaveTime_h() - t_h);
            double chargeSetpoint_kW = 0;
            if (remainingFlexTime_h <= 0.25) {
                // Must-charge time at max charging power
                chargeSetpoint_kW = chargePoint.getMaxChargingCapacity_kW(chargingRequest);
            } else {
                double flexGain_r_manual =
                        // 'Optimal' value depends on the relative magnitude of the peaks/dips in the
                0.2;
                // GCdemand-before-EV compared to the total charging volume. Too high flexgain
                // could quickly 'drain' flexiblity, too small would mean that peaks/valleys are
                // not filled as much as possible.
                int currentNbActiveChargingSessions = chargePoint.getCurrentNumberOfChargeRequests();
                double flexGain_r =
                        // how strongly to 'follow'
                flexGain_r_manual / (double) max(1, currentNbActiveChargingSessions);
                // currentBalanceBeforeEV_kW
                chargeSetpoint_kW = max(
                        0,
                        avgPowerDemandTillTrip_kW
                        + (GCdemandLowPassed_kW - currentBalanceBeforeEV_kW) * (min(
                                1 / (double) currentNbActiveChargingSessions,
                                // limit 'local-balance-term' to
                                remainingFlexTime_h * flexGain_r
                        ))
                );
                // 1/currentNbActiveChargingSessions to prevent
                // overcompensation from multiple chargeSessions.
                if (this.V2GActive
                        && chargePoint.getV2GCapable()
                        && chargingRequest.getV2GCapable()
                        && remainingFlexTime_h > 1
                        && chargeSetpoint_kW == 0) {
                    // Surpluss flexibility
                    chargeSetpoint_kW = min(
                            0,
                            avgPowerDemandTillTrip_kW - (currentBalanceBeforeEV_kW - GCdemandLowPassed_kW) * (min(
                                    1 / (double) currentNbActiveChargingSessions,
                                    remainingFlexTime_h * flexGain_r
                            ))
                    );
                }
            }
            // Send the chargepower setpoint to the chargepoint
            chargePoint.charge(chargingRequest, chargeSetpoint_kW, timeVariables, gc);
        }
    }
}
