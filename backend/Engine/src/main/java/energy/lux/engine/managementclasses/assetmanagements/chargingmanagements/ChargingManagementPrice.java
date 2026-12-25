package energy.lux.engine.managementclasses.assetmanagements.chargingmanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_ChargingAttitude;

/**
 * ChargingManagementPrice
 */
public class ChargingManagementPrice implements I_ChargingManagement {
    private GridConnection gc;
    private TimeParameters timeParameters;
    private OL_ChargingAttitude activeChargingType = OL_ChargingAttitude.PRICE;
    private double initialValueElectricityPriceLowPassed_eurpkWh = 0.1;
    private double electricityPriceLowPassed_eurpkWh = this.initialValueElectricityPriceLowPassed_eurpkWh;
    private double priceFilterTimeScale_h = 5 * 24;
    private double priceFilterDifferenceGain_r;
    private boolean v2gActive = false;
    private double storedElectricityPriceLowPassed_eurpkWh;

    /**
     * Default constructor
     */
    public ChargingManagementPrice() {
    }

    public ChargingManagementPrice(GridConnection gc, TimeParameters timeParameters) {
        this.gc = gc;
        this.timeParameters = timeParameters;
        this.priceFilterDifferenceGain_r = 1 / (priceFilterTimeScale_h / timeParameters.getTimeStep_h());
    }

    public OL_ChargingAttitude getCurrentChargingType() {
        return activeChargingType;
    }

    public void manageCharging(ChargePoint chargePoint, TimeVariables timeVariables) {
        double time_h = timeVariables.getTime_h();
        double currentElectricityPriceConsumption_eurpkWh =
                gc.energyModel.dayAheadElectricityPricingProfilePointer_eurpMWh.getCurrentValue() * 0.001;
        electricityPriceLowPassed_eurpkWh += (currentElectricityPriceConsumption_eurpkWh - electricityPriceLowPassed_eurpkWh) * priceFilterDifferenceGain_r;
        for (I_ChargingRequest chargingRequest : chargePoint.getCurrentActiveChargingRequests()) {
            double timeToCharge_h = chargingRequest.getLeaveTime_h() - time_h;
            if (timeToCharge_h <= 0) {
                traceln("ChargingRequest starting after endtime! Skipping session! Duration_h: %s", timeToCharge_h);
            }
            double chargeNeedForNextTrip_kWh =
                    chargingRequest.getEnergyNeedForNextTrip_kWh() - chargingRequest
                // Can be negative if recharging is not needed for next
                .getCurrentStateOfCharge_kWh();
            // trip!
            double remainingFlexTime_h = chargePoint
                // measure of flexiblity left in current charging session.
                .getChargeDeadline_h(chargingRequest) - time_h;
            double willingnessToPayOffset_eurpkW =
                    // Drops willingness to pay price for charging, combined with remainingFlexTime_h.
            0.01;
            double chargeSetpoint_kW = 0;
            if (remainingFlexTime_h <= 0 && chargeNeedForNextTrip_kWh > 0) {
                // Must-charge time at max charging power
                chargeSetpoint_kW = chargePoint.getMaximumChargingCapacity_kW(chargingRequest);
            } else {
                double willingnessToPayCharging_eurpkWh =
                        // + urgencyGain_eurpkWh * (
                electricityPriceLowPassed_eurpkWh - willingnessToPayOffset_eurpkW * remainingFlexTime_h;
                // max(0,maximumSpreadChargingPower_kW) /
                // electricVehicle.getCapacityElectric_kW() ); // Scale WTP based on
                // flexibility expressed in terms of power-fraction
                double priceGain_r =
                        // When WTP is higher than current electricity price, ramp up charging power with
                0.5;
                // this gain based on the price-delta.
                chargeSetpoint_kW = max(
                        0,
                        chargePoint.getMaximumChargingCapacity_kW(chargingRequest) * (willingnessToPayCharging_eurpkWh / currentElectricityPriceConsumption_eurpkWh - 1) * priceGain_r
                );
                if (this.v2gActive
                        && chargePoint.getV2GCapable()
                        && chargingRequest.getV2GCapable()
                        && remainingFlexTime_h > 1
                        && chargeSetpoint_kW == 0) {
                    // Surpluss SOC and high energy price
                    double v2gWillingnessToSellOffset_eurpkWh =
                            // Price must be at least this amount above the moving average to decide to
                    0.02;
                    // discharge EV battery.
                    double willingnessToSellV2G_eurpkWh =
                            v2gWillingnessToSellOffset_eurpkWh
                            + electricityPriceLowPassed_eurpkWh // Scale WillingnessToSell based on
                    ;
                    // flexibility expressed in terms of
                    // power-fraction
                    chargeSetpoint_kW = min(
                            0,
                            -chargePoint.getMaximumChargingCapacity_kW(chargingRequest) * (currentElectricityPriceConsumption_eurpkWh / willingnessToSellV2G_eurpkWh - 1) * priceGain_r
                    );
                }
            }
            // Send the chargepower setpoints to the chargepoint
            chargePoint.charge(chargingRequest, chargeSetpoint_kW, timeVariables, gc);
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
        return true;
    }

    public Agent getParentAgent() {
        return this.gc;
    }

    public void storeStatesAndReset() {
        this.storedElectricityPriceLowPassed_eurpkWh = this.electricityPriceLowPassed_eurpkWh;
        this.electricityPriceLowPassed_eurpkWh = this.initialValueElectricityPriceLowPassed_eurpkWh;
    }

    public void restoreStates() {
        this.electricityPriceLowPassed_eurpkWh = this.storedElectricityPriceLowPassed_eurpkWh;
    }

    @Override
    public String toString() {
        return "Active charging type: " + this.activeChargingType;
    }
}
