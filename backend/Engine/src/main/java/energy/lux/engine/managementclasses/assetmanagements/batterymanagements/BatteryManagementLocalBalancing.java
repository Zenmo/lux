package energy.lux.engine.managementclasses.assetmanagements.batterymanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyCarriers;

/**
 * BatteryManagementLocalBalancing
 */
public class BatteryManagementLocalBalancing implements I_BatteryManagement {
    private GridConnection gc;
    private TimeParameters timeParameters;
    // Parameters used:
    private double filterTimeScale_h = 5 * 24;
    private double filterDifferenceGain_r;
    private double initialValueGCdemandLowPassed_kW = 0.5;
    private double GCdemandLowPassed_kW = this.initialValueGCdemandLowPassed_kW;
    private double storedGCdemandLowPassed_kW;
    private double stateOfChargeSetpoint_fr = 0.5;
    // If there are no other influences such as vehicles or production the battery will aim
    // for this stateOfCharge_fr
    // private double feedbackGain_fr = 1.5; // This parameter determines how strongly to aim for the
    // SOC setpoint
    private double feedbackGain_kWpSOC;
    private double balancingGain_fr = 0.25;

    // How much 'peakshaving' around the average load? 1.0 is 100% peakshaving, which would
    // result in an approximately flat profile, if the battery is big enough.
    /**
     * Default constructor
     */
    public BatteryManagementLocalBalancing() {
    }

    public BatteryManagementLocalBalancing(GridConnection gc, TimeParameters timeParameters) {
        this.gc = gc;
        this.timeParameters = timeParameters;
        this.filterDifferenceGain_r = 1 / (filterTimeScale_h / timeParameters.getTimeStep_h());
        double feedbackGain_ph = 1.0 / 5;
        this.feedbackGain_kWpSOC = gc.batteryAsset.getStorageCapacity_kWh() * feedbackGain_ph;
    }

    public BatteryManagementLocalBalancing(
            GridConnection gc,
            double stateOfChargeSetpoint_fr,
            double feedbackGain_ph,
            TimeParameters timeParameters
    ) {
        this.gc = gc;
        this.timeParameters = timeParameters;
        this.filterDifferenceGain_r = 1 / (filterTimeScale_h / timeParameters.getTimeStep_h());
        this.stateOfChargeSetpoint_fr = stateOfChargeSetpoint_fr;
        this.feedbackGain_kWpSOC = gc.batteryAsset.getStorageCapacity_kWh() * feedbackGain_ph;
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
        return super.toString();
    }

    /**
     * This algorithm tries to aim for a flat load profile by using the battery to steer towards the a
     * weighted averaged load of the past filterTimeScale hours
     */
    public void manageBattery(TimeVariables timeVariables) {
        double currentBalanceBeforeBattery_kW = getBalanceElectricity_kW();
        GCdemandLowPassed_kW += (currentBalanceBeforeBattery_kW - GCdemandLowPassed_kW) * filterDifferenceGain_r;
        if (gc.batteryAsset != null && gc.batteryAsset.getStorageCapacity_kWh() > 0) {
            double chargeSetpoint_kW = (stateOfChargeSetpoint_fr - gc.batteryAsset.getCurrentStateOfCharge_fr()) * feedbackGain_kWpSOC
                    + balancingGain_fr * (GCdemandLowPassed_kW - currentBalanceBeforeBattery_kW);
            // Try to stay within the target connection capacity
            double allowedDeliveryCapacity_kW = getDeliveryCapacity_kW();
            double allowedFeedinCapacity_kW = getFeedinCapacity_kW();
            // Max battery charging power within safety margins
            double // Max battery charging power within safety margins
            availableChargePower_kW = allowedDeliveryCapacity_kW - currentBalanceBeforeBattery_kW;
            double availableDischargePower_kW =
                    allowedFeedinCapacity_kW
                    + currentBalanceBeforeBattery_kW // Max discharging power within safety margins
            ;

            chargeSetpoint_kW = min(
                    max(chargeSetpoint_kW, -availableDischargePower_kW),
                    // Don't allow too much (dis)charging!
                    availableChargePower_kW
            );
            gc.updateFlexAssetFlows(
                    gc.batteryAsset,
                    chargeSetpoint_kW / gc.batteryAsset.getCapacityElectric_kW(),
                    timeVariables
            );
        }
    }

    private double getDeliveryCapacity_kW() {
        return gc.liveConnectionMetaData.getContractedDeliveryCapacity_kW();
    }

    private double getFeedinCapacity_kW() {
        return gc.liveConnectionMetaData.getContractedFeedinCapacity_kW();
    }

    private double getBalanceElectricity_kW() {
        return gc.currentBalanceFlowsMap_kW.get(OL_EnergyCarriers.ELECTRICITY);
    }
}
