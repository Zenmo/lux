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
 * BatteryManagementPrice
 */
public class BatteryManagementPrice implements I_BatteryManagement {
    private GridConnection gc;
    TimeParameters timeParameters;
    // Parameters used:
    private boolean stayWithinConnectionLimits = true;
    // When this flag is true the battery stays within the contracted capacity of the GC
    private double chargeDischargeOffset_eurpkWh = 0.0;
    // This term determines the minimal price difference before the battery is used
    private double willingnessToPayFeedbackGain_eurpSOC = 0.5;
    // This term determines the unwillingness to use the battery when it is almost full or
    // empty
    private double priceGain_kWhpeur = 2.0;
    // This term determines how strongly to ramp up power with price-delta's
    private double lowPassFactor_fr = 0.001;
    // Internal State
    private double electricityPriceLowPassed_eurpkWh;
    private double storedElectricityPriceLowPassed_eurpkWh;

    /**
     * Default constructor
     */
    public BatteryManagementPrice() {
    }

    public BatteryManagementPrice(GridConnection gc, TimeParameters timeParameters) {
        this.gc = gc;
        this.timeParameters = timeParameters;
    }

    public BatteryManagementPrice(
            GridConnection gc,
            TimeParameters timeParameters,
            boolean stayWithinConnectionLimits,
            double chargeDischargeOffset_eurpkWh,
            double willingnessToPayFeedbackGain_eurpSOC,
            double priceGain_kWhpeur,
            double priceTimescale_h
    ) {
        this.gc = gc;
        this.timeParameters = timeParameters;
        this.stayWithinConnectionLimits = stayWithinConnectionLimits;
        this.chargeDischargeOffset_eurpkWh = chargeDischargeOffset_eurpkWh;
        this.willingnessToPayFeedbackGain_eurpSOC = willingnessToPayFeedbackGain_eurpSOC;
        this.priceGain_kWhpeur = priceGain_kWhpeur;
        this.lowPassFactor_fr = timeParameters.getTimeStep_h() / priceTimescale_h;
    }

    public void restoreStates() {
        this.electricityPriceLowPassed_eurpkWh = this.storedElectricityPriceLowPassed_eurpkWh;
    }

    @Override
    public String toString() {
        return super.toString();
    }

    /**
     * This algorithm determines the battery behaviour with the historical national EPEX price. It has
     * a boolean flag wether or not to take the GC's connection capacity into account.
     */
    public void manageBattery(TimeVariables timeVariables) {
        if (gc.batteryAsset != null && gc.batteryAsset.getStorageCapacity_kWh() > 0) {
            // Get the national EPEX price
            double currentElectricityPriceCharge_eurpkWh =
                    gc.energyModel.nationalEnergyMarket.getNationalElectricityPrice_eurpMWh() / 1000;
            // Base the WTP on a moving average price and the SOC
            electricityPriceLowPassed_eurpkWh += lowPassFactor_fr * (currentElectricityPriceCharge_eurpkWh - electricityPriceLowPassed_eurpkWh);

            double stateOfChargeSetpoint_fr = 0.5;
            double stateOfChargeDeficit_fr = stateOfChargeSetpoint_fr - gc.batteryAsset
                // How far away from desired SOC? SOC too LOW is a
                .getCurrentStateOfCharge_fr();
            // POSITIVE deficit
            // Define WTP price for charging and discharging!
            double willingnessToPayCharge_eurpkWh = electricityPriceLowPassed_eurpkWh - chargeDischargeOffset_eurpkWh
                    + stateOfChargeDeficit_fr * willingnessToPayFeedbackGain_eurpSOC;
            double willingnessToPayDischarge_eurpkWh = electricityPriceLowPassed_eurpkWh
                    + chargeDischargeOffset_eurpkWh
                    + stateOfChargeDeficit_fr * willingnessToPayFeedbackGain_eurpSOC;
            // Choose charging power based on prices and desired SOC level
            double chargeSetpoint_kW = 0;
            if (willingnessToPayCharge_eurpkWh > currentElectricityPriceCharge_eurpkWh) {
                chargeSetpoint_kW = gc.batteryAsset.getCapacityElectric_kW() * (willingnessToPayCharge_eurpkWh - currentElectricityPriceCharge_eurpkWh) * priceGain_kWhpeur;
            } else if (willingnessToPayDischarge_eurpkWh < currentElectricityPriceCharge_eurpkWh) {
                chargeSetpoint_kW = -gc.batteryAsset.getCapacityElectric_kW() * (currentElectricityPriceCharge_eurpkWh - willingnessToPayDischarge_eurpkWh) * priceGain_kWhpeur;
            }
            // limit charging power to available connection capacity
            if (stayWithinConnectionLimits) {
                double availableChargePower_kW = gc.liveConnectionMetaData.getContractedDeliveryCapacity_kW() - gc.currentBalanceFlowsMap_kW.get(
                        // Max battery charging power within grid capacity
                        OL_EnergyCarriers.ELECTRICITY
                );
                double availableDischargePower_kW = gc.liveConnectionMetaData.getContractedFeedinCapacity_kW()
                        // Max discharging power within grid capacity
                + gc.currentBalanceFlowsMap_kW.get(OL_EnergyCarriers.ELECTRICITY);
                chargeSetpoint_kW = min(
                        max(chargeSetpoint_kW, -availableDischargePower_kW),
                        // Don't allow too much (dis)charging!
                        availableChargePower_kW
                );
            }

            gc.updateFlexAssetFlows(
                    gc.batteryAsset,
                    chargeSetpoint_kW / gc.batteryAsset.getCapacityElectric_kW(),
                    timeVariables
            );
        }
    }

    // Get parentagent
    public Agent getParentAgent() {
        return this.gc;
    }

    // Store and reset states
    public void storeStatesAndReset() {
        this.storedElectricityPriceLowPassed_eurpkWh = electricityPriceLowPassed_eurpkWh;
        this.electricityPriceLowPassed_eurpkWh = 0;
    }
}
