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
 * ChargingManagementOffPeak
 */
public class ChargingManagementOffPeak implements I_ChargingManagement {
    private GridConnection gc;
    private TimeParameters timeParameters;
    private OL_ChargingAttitude activeChargingType = OL_ChargingAttitude.BALANCE_GRID;
    private double filterTimeScale_h = 5 * 24;
    private double filterDifferenceGain_r;
    private double initialValueGCdemandLowPassed_kW = 0.5;
    private double GCdemandLowPassed_kW = this.initialValueGCdemandLowPassed_kW;
    private double startTimeOfReducedChargingInterval_hr = 17;
    // Hour of the day
    private double endTimeOfReducedChargingInterval_hr = 21;
    // Hour of the day
    private boolean v2gActive = false;
    // Stored
    private double storedGCdemandLowPassed_kW;

    /**
     * Default constructor
     */
    public ChargingManagementOffPeak() {
    }

    public ChargingManagementOffPeak(GridConnection gc, TimeParameters timeParameters) {
        this.gc = gc;
        this.timeParameters = timeParameters;
        this.filterDifferenceGain_r = 1 / (filterTimeScale_h / timeParameters.getTimeStep_h());
    }

    public OL_ChargingAttitude getCurrentChargingType() {
        return activeChargingType;
    }

    public void setStartTimeOfReducedChargingInterval_hr(double startTimeOfReducedChargingInterval_hr) {
        this.startTimeOfReducedChargingInterval_hr = startTimeOfReducedChargingInterval_hr;
    }

    public void setEndTimeOfReducedChargingInterval_hr(double endTimeOfReducedChargingInterval_hr) {
        this.endTimeOfReducedChargingInterval_hr = endTimeOfReducedChargingInterval_hr;
    }

    public double getStartTimeOfReducedChargingInterval_hr() {
        return this.startTimeOfReducedChargingInterval_hr;
    }

    public double getEndTimeOfReducedChargingInterval_hr() {
        return this.endTimeOfReducedChargingInterval_hr;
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
        return false;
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
    public void manageCharging(ChargePoint chargePoint, TimeVariables timeVariables) {
        double time_h = timeVariables.getTime_h();
        // Use current GC-load (so without EV charging!) as an 'equivalent price' signal, and use EV
        // battery flexibility to make local load flatter.
        double currentBalanceBeforeElectricVehicle_kW = gc.currentBalanceFlowsMap_kW.get(OL_EnergyCarriers.ELECTRICITY);
        GCdemandLowPassed_kW += (currentBalanceBeforeElectricVehicle_kW - GCdemandLowPassed_kW) * filterDifferenceGain_r;
        // Determine if time is currently in reduced charging interval
        double hourOfTheDay = time_h % 24;

        double intervalLength_hr =
                (endTimeOfReducedChargingInterval_hr - startTimeOfReducedChargingInterval_hr + 24) % 24;
        if (intervalLength_hr == 0) {
            // (Start time == End time: for now defined as charge as little as possible all day.
            intervalLength_hr = 24;
        }
        double intervalEndTimeSinceModelStart_hr =
                time_h - ((time_h - startTimeOfReducedChargingInterval_hr + 24) % 24) + intervalLength_hr;
        boolean timeIsInReducedChargingInterval =
                ((hourOfTheDay - startTimeOfReducedChargingInterval_hr + 24) % 24) < intervalLength_hr;

        for (I_ChargingRequest chargingRequest : chargePoint.getCurrentActiveChargingRequests()) {
            double chargeNeedForNextTrip_kWh =
                    chargingRequest.getEnergyNeedForNextTrip_kWh() - chargingRequest
                // Can be negative if recharging is not needed for next
                .getCurrentStateOfCharge_kWh();
            // trip!
            double chargeSetpoint_kW = 0;
            if (time_h >= chargePoint.getChargeDeadline_h(chargingRequest) && chargeNeedForNextTrip_kWh > 0) {
                // Must-charge time at max charging power
                chargeSetpoint_kW = chargePoint.getMaximumChargingCapacity_kW(chargingRequest);
            } else {
                if (timeIsInReducedChargingInterval && chargeNeedForNextTrip_kWh > 0) {
                    // Margin to be ready with charging before start of next trip
                    double // Margin to be ready with charging before start of next trip
                    chargeTimeMargin_h = 0.5;
                    double timeBetweenEndOfIntervalAndNextTripStartTime_hr =
                            max(
                                    0,
                                    chargingRequest.getLeaveTime_h() - intervalEndTimeSinceModelStart_hr - chargeTimeMargin_h
                    );
                    double energyThatCanBeChargedAfterIntervalEnded_kWh =
                            timeBetweenEndOfIntervalAndNextTripStartTime_hr * chargePoint.getMaximumChargingCapacity_kW(
                                    chargingRequest
                    );
                    double energyThatNeedsToBeChargedDuringInterval_kWh =
                            max(0, chargeNeedForNextTrip_kWh - energyThatCanBeChargedAfterIntervalEnded_kWh);

                    double averagePowerDemandTillEndOfInterval_kW =
                            energyThatNeedsToBeChargedDuringInterval_kWh / (intervalEndTimeSinceModelStart_hr - time_h);
                    chargeSetpoint_kW = averagePowerDemandTillEndOfInterval_kW;
                } else {
                    // Dom laden
                    chargeSetpoint_kW = chargePoint.getMaximumChargingCapacity_kW(chargingRequest);
                }
            }
            // Send the chargepower setpoints to the chargepoint
            chargePoint.charge(chargingRequest, chargeSetpoint_kW, timeVariables, gc);
        }
    }

    // Get parentagent
    public Agent getParentAgent() {
        return this.gc;
    }

    // Store and reset states
    public void storeStatesAndReset() {
        this.storedGCdemandLowPassed_kW = this.GCdemandLowPassed_kW;
        this.GCdemandLowPassed_kW = this.initialValueGCdemandLowPassed_kW;
    }
}
