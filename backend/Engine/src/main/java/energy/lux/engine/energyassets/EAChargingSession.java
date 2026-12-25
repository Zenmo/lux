package energy.lux.engine.energyassets;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.*;
import energy.lux.engine.optionlists.*;
import energy.lux.engine.utils.DoubleCompare;
import java.util.*;

/**
 * EAChargingSession
 */
public class EAChargingSession extends EAFlex implements I_ChargingRequest {
    private List<ChargingSessionData> chargingSessionDataList;
    private int socketNumber;
    // Current session information
    private ChargingSessionData currentChargingSessionData;
    private double currentChargingSessionStateOfCharge_kWh = 0;
    private double currentSessionChargingBalance_kWh = 0;
    // Next session
    private int nextSessionIndex = 0;
    // Vehicle scaling
    private double vehicleScaling = 1;
    // v2gActive/capability (override) parameters
    private boolean v2gActive = false;
    private double v2gCapabilityProbabilityOverride = 0;
    private boolean overrideV2GCapability = false;
    // Monitoring
    private double totalCharged_kWh = 0;
    private double totalDischarged_kWh = 0;
    // Stored live sim values
    private ChargingSessionData storedCurrentChargingSessionData;
    private double storedCurrentChargingSessionStateOfCharge_kWh;
    private double storedCurrentSessionChargingBalance_kWh;
    private double storedTotalCharged_kWh;
    private double storedTotalDischarged_kWh;
    private int storedNextSessionIndex;

    /**
     * Constructor for (de-)serialisation
     */
    public EAChargingSession() {
    }

    /**
     * Default constructor initializing the fields
     */
    public EAChargingSession(
            I_AssetOwner owner,
            List<ChargingSessionData> chargingSessionDataList,
            int socketNumber,
            TimeParameters timeParameters
    ) {
        this.setOwner(owner);
        this.timeParameters = timeParameters;
        this.socketNumber = socketNumber;
        this.chargingSessionDataList = chargingSessionDataList;

        this.activeProductionEnergyCarriers.add(OL_EnergyCarriers.ELECTRICITY);
        this.activeConsumptionEnergyCarriers.add(OL_EnergyCarriers.ELECTRICITY);
        this.setV2GActive(this.v2gActive);

        registerEnergyAsset(timeParameters);
    }

    @Override
    public void operate(double ratioOfChargeCapacity_r, TimeVariables timeVariables) {
        double chargeSetpoint_kW = ratioOfChargeCapacity_r * this
            // capped between -1 and 1 does already happen in
            .getVehicleChargingCapacity_kW();
        // updateAllFlows()!
        double chargePower_kW = max(
                min(
                        chargeSetpoint_kW,
                        (this.getStorageCapacity_kWh() - this.getCurrentStateOfCharge_kWh()) / this.timeParameters.getTimeStep_h()
                ),
                -this.getCurrentStateOfCharge_kWh() / this.timeParameters
                    // Limit charge power to stay within SoC 0-100
                    .getTimeStep_h()
        );
        // Round to floating point precision
        chargePower_kW = roundToDecimal(chargePower_kW, 10);
        // Bookkeeping of energy flows
        double electricityProduction_kW = max(-chargePower_kW, 0);
        double electricityConsumption_kW = max(chargePower_kW, 0);
        this.currentChargingSessionStateOfCharge_kWh += chargePower_kW * this.timeParameters.getTimeStep_h();
        this.currentSessionChargingBalance_kWh += chargePower_kW * this.timeParameters.getTimeStep_h();

        updateChargingHistory(electricityProduction_kW, electricityConsumption_kW);
        // Update the EC flows map
        flowsMap.put(OL_EnergyCarriers.ELECTRICITY, electricityConsumption_kW - electricityProduction_kW);
        // Update the assetFlowsMap
        if (chargePower_kW > 0) {
            // charging
            assetFlowsMap.put(OL_AssetFlowCategories.evChargingPower_kW, electricityConsumption_kW);
        } else if (chargePower_kW < 0) {
            if (this.currentChargingSessionData.getV2GCapable() && this.v2gActive) {
                assetFlowsMap.put(OL_AssetFlowCategories.V2GPower_kW, electricityProduction_kW);
            } else {
                throw new RuntimeException(

                        "Trying to discharge a chargingsession, that does not have the capability or where v2g is not activated! (chargePower_kW = "
                        + chargePower_kW
                        + ")"
                );
            }
        }
    }

    public void manageCurrentChargingSession(
            TimeVariables timeVariables,
            I_ChargePointRegistration chargePointRegistration,
            GridConnection GC
    ) {
        if (this.currentChargingSessionData != null
                && timeVariables.getTime_h() >= this.currentChargingSessionData.getLeaveTime_h()) {
            // End session
            if (DoubleCompare.greaterThanZero(this.getRemainingChargeDemand_kWh())) {
                traceln(
                        "!!Chargesession ended but charge demand not fullfilled!! Remaining demand: %s kWh",
                        this.getRemainingChargeDemand_kWh()
                );
            }
            // Add all netto energy charged to the vehicle as
            this.energyUsed_kWh += this.currentSessionChargingBalance_kWh;
            // final consumption
            this.energyUse_kW += this.currentSessionChargingBalance_kWh / this.timeParameters
                // Add all netto energy charged to the vehicle as final
                .getTimeStep_h();
            // consumption
            // Call needed to transfer energyUse_kW to add flows
            GC
                // Call needed to transfer energyUse_kW to add flows
                .updateFlexAssetFlows(
                        // Call needed to transfer energyUse_kW to add flows
                        this,
                        // Call needed to transfer energyUse_kW to add flows
                        0.0,
                        timeVariables
                );
            this.currentChargingSessionData = null;
            chargePointRegistration.deregisterChargingRequest(this);
            this.currentSessionChargingBalance_kWh = 0;
            this.currentChargingSessionStateOfCharge_kWh = 0;
        }
        if (this.currentChargingSessionData == null) {
            // socket currently free
            // check if we are not already past the last charging session.
            // Find next charging session on this socket
            while (this.nextSessionIndex < this.chargingSessionDataList.size() && (this.chargingSessionDataList.get(nextSessionIndex).getSocketNumber() != this.socketNumber || this.chargingSessionDataList.get(nextSessionIndex).getStartTime_h() < timeVariables.getTime_h())) {
                this.nextSessionIndex++;
            }

            if (this.nextSessionIndex >= this.chargingSessionDataList.size()) {
                // no more sessions available
                return;
            } else {
                loadChargingSessionData(this.chargingSessionDataList.get(nextSessionIndex));

                if (timeVariables.getTime_h() > this.currentChargingSessionData.getStartTime_h()) {
                    traceln(
                            "Chargesession %s started %s hours too late!",
                            this.nextSessionIndex,
                            timeVariables.getTime_h() - this.currentChargingSessionData.getStartTime_h()
                    );
                    if (timeVariables.getTime_h() >= this.currentChargingSessionData.getLeaveTime_h()) {
                        traceln("!!Chargesession started after its endTime_h!!");
                    }
                }
                this.nextSessionIndex++;
            }
        }

        if (this.currentChargingSessionData != null
                && this.currentChargingSessionData.getStartTime_h() == timeVariables.getTime_h()) {
            chargePointRegistration.registerChargingRequest(this);
        }
    }

    public void loadChargingSessionData(ChargingSessionData chargingSessionData) {
        this.currentChargingSessionData = chargingSessionData.getClone();
        if (this.overrideV2GCapability) {
            this.currentChargingSessionData.overrideV2GCapability(
                    this.overrideV2GCapability,
                    random() < this.v2gCapabilityProbabilityOverride
            );
        }
        this.currentChargingSessionStateOfCharge_kWh = currentChargingSessionData.getInitialStateOfCharge_kWh() * this.vehicleScaling;
    }

    public double getVehicleChargingCapacity_kW() {
        return this.currentChargingSessionData.getChargingCapacity_kW() * this.vehicleScaling;
    }

    public double getCurrentStateOfCharge_kWh() {
        return this.currentChargingSessionStateOfCharge_kWh;
    }

    public double getStorageCapacity_kWh() {
        return this.currentChargingSessionData.getStorageCapacity_kWh() * this.vehicleScaling;
    }

    public double getEnergyNeedForNextTrip_kWh() {
        return this.currentChargingSessionData.getEnergyNeededForNextTrip_kWh() * this.vehicleScaling;
    }

    public double getRemainingChargeDemand_kWh() {
        return (this.currentChargingSessionData.getEnergyNeededForNextTrip_kWh() * this.vehicleScaling) - getCurrentStateOfCharge_kWh();
    }

    public double getRemainingAverageChargingDemand_kW(double time_h) {
        return getLeaveTime_h() > time_h ? getRemainingChargeDemand_kWh() / (getLeaveTime_h() - time_h) : 0;
    }

    public double getVehicleScaling_fr() {
        return this.vehicleScaling;
    }

    public boolean getV2GCapable() {
        return this.currentChargingSessionData.getV2GCapable();
    }

    public boolean getV2GActive() {
        return this.v2gActive;
    }

    public void updateChargingHistory(double electricityProduced_kW, double electricityConsumed_kW) {
        this.totalCharged_kWh += electricityConsumed_kW * this.timeParameters.getTimeStep_h();
        this.totalDischarged_kWh += electricityProduced_kW * this.timeParameters.getTimeStep_h();
    }

    public double getTotalChargeAmount_kWh() {
        return this.totalCharged_kWh;
    }

    public double getTotalDischargeAmount_kWh() {
        return this.totalDischarged_kWh;
    }

    public void storeStatesAndReset() {
        // Store
        this.energyUsedStored_kWh = this.energyUsed_kWh;
        this.storedCurrentChargingSessionStateOfCharge_kWh = this.currentChargingSessionStateOfCharge_kWh;
        this.storedCurrentSessionChargingBalance_kWh = this.currentSessionChargingBalance_kWh;
        this.storedTotalCharged_kWh = totalCharged_kWh;
        this.storedTotalDischarged_kWh = totalDischarged_kWh;
        this.storedCurrentChargingSessionData = this.currentChargingSessionData;
        this.storedNextSessionIndex = this.nextSessionIndex;
        // Reset
        this.energyUsed_kWh = 0.0;
        this.currentChargingSessionStateOfCharge_kWh = 0;
        this.currentSessionChargingBalance_kWh = 0;
        this.totalCharged_kWh = 0;
        this.totalDischarged_kWh = 0;
        this.currentChargingSessionData = null;
        this.nextSessionIndex = 0;
        clear();
    }

    public void restoreStates() {
        this.energyUsed_kWh = this.energyUsedStored_kWh;
        this.currentChargingSessionStateOfCharge_kWh = this.storedCurrentChargingSessionStateOfCharge_kWh;
        this.currentSessionChargingBalance_kWh = this.storedCurrentSessionChargingBalance_kWh;
        this.totalCharged_kWh = this.storedTotalCharged_kWh;
        this.totalDischarged_kWh = this.storedTotalDischarged_kWh;
        this.currentChargingSessionData = this.storedCurrentChargingSessionData;
        this.nextSessionIndex = this.storedNextSessionIndex;
    }

    @Override
    public String toString() {
        return "Current session info: chargingCapacity_kW: "
                + getVehicleChargingCapacity_kW()
                + ", getEnergyNeedForNextTrip_kWh: "
                + getEnergyNeedForNextTrip_kWh()
                + ", getCurrentStateOfCharge_kWh(): "
                + getCurrentStateOfCharge_kWh()
                + ", getRemainingChargeDemand_kWh: "
                + getRemainingChargeDemand_kWh()
                + ", getLeaveTime_h: "
                + getLeaveTime_h();
    }

    // Get current ChargingRequest (interface) information
    public double getLeaveTime_h() {
        return this.currentChargingSessionData.getLeaveTime_h();
    }

    public boolean hasLoadedSession() {
        return this.currentChargingSessionData != null;
    }

    public double getSessionStartTime_h() {
        return this.currentChargingSessionData.getStartTime_h();
    }

    public List<ChargingSessionData> getUpcomingSessions(double untilTime_h) {
        List<ChargingSessionData> out = new ArrayList<>();
        for (int i = this.nextSessionIndex; i < this.chargingSessionDataList.size(); i++) {
            ChargingSessionData s = this.chargingSessionDataList.get(i);
            if (s.getSocketNumber() != this.socketNumber) continue;
            if (s.getStartTime_h() > untilTime_h) break;
            out.add(s);
        }
        return out;
    }

    // Availability (If chargingsession is currently active)
    public boolean getAvailability(double time_h) {
        return this.currentChargingSessionData != null ? this.currentChargingSessionData.getAvailability(time_h) : false;
    }

    // V2G activation and capabilities
    public void enableV2GCapabilityOverride(boolean enableV2GCapabilityOverride, Double v2gCapabilityProbabilityOverride) {
        this.overrideV2GCapability = enableV2GCapabilityOverride;
        this.v2gCapabilityProbabilityOverride = v2gCapabilityProbabilityOverride;
        setV2GActive(getV2GActive());
    }

    // Fast forward charging sessions when GC is unpaused to prevent massive peaks for GCs that are
    // trying to catch up
    public void fastForwardChargingSessions(double time_h, I_ChargePointRegistration chargePointRegistration) {
        // Clear current charging session
        this.currentChargingSessionData = null;
        this.currentSessionChargingBalance_kWh = 0;
        this.currentChargingSessionStateOfCharge_kWh = 0;

        if (chargePointRegistration.isRegistered(this)) {
            chargePointRegistration.deregisterChargingRequest(this);
        }
        // Find next charging session that starts after the current time
        while (this.nextSessionIndex < this.chargingSessionDataList.size()
                && (this.chargingSessionDataList.get(this.nextSessionIndex).getSocketNumber() != socketNumber
                || this.chargingSessionDataList.get(this.nextSessionIndex).getStartTime_h() <= time_h)) {
            this.nextSessionIndex++;
        }

        if (this.nextSessionIndex >= this.chargingSessionDataList.size()) {
            // no more sessions available
            return;
        } else {
            // Load upcomming charger session and increase next session index
            loadChargingSessionData(this.chargingSessionDataList.get(nextSessionIndex));
            this.nextSessionIndex++;
        }

        if (this.currentChargingSessionData != null && this.currentChargingSessionData.getStartTime_h() == time_h) {
            chargePointRegistration.registerChargingRequest(this);
        }
    }

    public void restartSessionIndex(I_ChargePointRegistration chargePointRegistration) {
        this.currentChargingSessionData = null;
        this.currentSessionChargingBalance_kWh = 0;
        this.currentChargingSessionStateOfCharge_kWh = 0;
        if (chargePointRegistration.isRegistered(this)) {
            chargePointRegistration.deregisterChargingRequest(this);
        }
        this.nextSessionIndex = 0;
    }

    public void setV2GActive(boolean activateV2G) {
        // Should only be called by the chargingManagement class or
        // EAChargingSession during initialization itself. (No such thing as
        // friend class in java, so only can put on protected).
        this.v2gActive = activateV2G;
        if ((!this.overrideV2GCapability || (this.overrideV2GCapability && this.v2gCapabilityProbabilityOverride > 0))
                && activateV2G) {
            this.assetFlowCategory = OL_AssetFlowCategories.V2GPower_kW;
        } else {
            this.assetFlowCategory = OL_AssetFlowCategories.evChargingPower_kW;
        }
    }
}
