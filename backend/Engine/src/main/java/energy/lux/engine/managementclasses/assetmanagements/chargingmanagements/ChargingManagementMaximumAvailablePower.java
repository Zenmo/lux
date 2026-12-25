package energy.lux.engine.managementclasses.assetmanagements.chargingmanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static energy.lux.engine.optionlists.OL_EnergyCarriers.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.*;
import java.util.*;

/**
 * ChargingManagementMaximumAvailablePower
 */
public class ChargingManagementMaximumAvailablePower implements I_ChargingManagement {
    private GridConnection gc;
    private TimeParameters timeParameters;
    private OL_ChargingAttitude activeChargingType = OL_ChargingAttitude.MAX_POWER;
    private boolean v2gActive = false;

    /**
     * Default constructor
     */
    public ChargingManagementMaximumAvailablePower() {
    }

    public ChargingManagementMaximumAvailablePower(GridConnection gc, TimeParameters timeParameters) {
        this.gc = gc;
        this.timeParameters = timeParameters;
    }

    public OL_ChargingAttitude getCurrentChargingType() {
        return activeChargingType;
    }

    public void manageCharging(ChargePoint chargePoint, TimeVariables timeVariables) {
        double time_h = timeVariables.getTime_h();

        double remainingChargingPower_kW = gc.liveConnectionMetaData.getContractedDeliveryCapacity_kW() - gc.currentBalanceFlowsMap_kW.get(
                ELECTRICITY
        );
        if (gc.batteryAsset != null) {
            remainingChargingPower_kW += gc.batteryAsset.getCapacityAvailable_kW();
        }
        ArrayList<I_ChargingRequest> copiedChargingRequestList =
                new ArrayList<>(chargePoint.getCurrentActiveChargingRequests());
        // this.chargePoint.getCurrentActiveChargingRequests().forEach(chargingRequest ->
        // {if(electricVehicle.getAvailability() && electricVehicle.getCurrentStateOfCharge_fr()<1) {
        // copiedVehicleList.add(electricVehicle);}}); // only vehicle that are available and not full
        // int countDeletedItems = 0;
        // Sort chargingRequests by time until charge deadline
        copiedChargingRequestList.sort((chargingRequest1, chargingRequest2) -> Double.compare(
                chargePoint.getChargeDeadline_h(chargingRequest1),
                chargePoint.getChargeDeadline_h(chargingRequest2)
        ));

        for (I_ChargingRequest chargingRequest : copiedChargingRequestList) {
            double chargeNeedForNextTrip_kWh =
                    max(0, chargingRequest.getEnergyNeedForNextTrip_kWh() - chargingRequest.getCurrentStateOfCharge_kWh());

            double chargingSetpoint_kW;
            if (time_h >= chargePoint.getChargeDeadline_h(chargingRequest) && chargeNeedForNextTrip_kWh > 0) {
                // Must-charge time at max charging power
                chargingSetpoint_kW = chargePoint.getMaximumChargingCapacity_kW(chargingRequest);
            } else {
                chargingSetpoint_kW = remainingChargingPower_kW;
            }

            double chargingPower_kW =
                    min(max(0, chargingSetpoint_kW), chargePoint.getMaximumChargingCapacity_kW(chargingRequest));
            // Send the chargepower setpoints to the chargepoint
            chargePoint.charge(chargingRequest, chargingPower_kW, timeVariables, gc);
            remainingChargingPower_kW = max(
                    // Assumes the asset complies with the command!
                    0,
                    remainingChargingPower_kW - chargingPower_kW
            );
        }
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

    public void restoreStates() {}

    @Override
    public String toString() {
        return "Active charging type: " + this.activeChargingType;
    }

    // Get parentagent
    public Agent getParentAgent() {
        return this.gc;
    }

    // Store and reset states
    public void storeStatesAndReset() {}
}
