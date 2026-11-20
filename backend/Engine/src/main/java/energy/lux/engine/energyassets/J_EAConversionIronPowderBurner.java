package energy.lux.engine.energyassets;

import energy.lux.engine.I_AssetOwner;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import java.io.Serializable;

/**
 * A burner that makes heat from iron powder.
 *
 * <p>It is either off, or it burns somewhere between its minimum power and its full power. Asked for less
 * than its minimum, it still burns at its minimum and delivers only the heat that was asked for; the rest
 * of the heat is lost.
 */
public class J_EAConversionIronPowderBurner extends J_EAConversion implements Serializable, I_HeatingAsset {
    protected double outputTemperature_degC;
    /**
     * The lowest power it can burn at, as a share of its full power.
     */
    protected double minimumPower_fr;

    /**
     * Empty constructor for serialization
     */
    public J_EAConversionIronPowderBurner() {
    }

    public J_EAConversionIronPowderBurner(
            I_AssetOwner owner,
            double outputHeatCapacity_kW,
            double efficiency_r,
            double minimumPower_fr,
            J_TimeParameters timeParameters,
            double outputTemperature_degC
    ) {
        if (outputHeatCapacity_kW <= 0) {
            throw new RuntimeException(
                    "An iron powder burner needs a heat capacity above zero, not " + outputHeatCapacity_kW + " kW."
            );
        }
        if (minimumPower_fr < 0 || minimumPower_fr > 1) {
            throw new RuntimeException(
                    "The minimum power of an iron powder burner is a share between 0 and 1, not " + minimumPower_fr + "."
            );
        }
        this.setOwner(owner);
        this.timeParameters = timeParameters;
        this.outputCapacity_kW = outputHeatCapacity_kW;
        this.eta_r = efficiency_r;
        this.inputCapacity_kW = this.outputCapacity_kW / this.eta_r;
        this.minimumPower_fr = minimumPower_fr;
        this.outputTemperature_degC = outputTemperature_degC;
        this.energyAssetType = OL_EnergyAssetType.IRON_POWDER_BURNER;
        this.energyCarrierProduced = OL_EnergyCarriers.HEAT;
        this.energyCarrierConsumed = OL_EnergyCarriers.IRON_POWDER;
        this.activeProductionEnergyCarriers.add(this.energyCarrierProduced);
        this.activeConsumptionEnergyCarriers.add(this.energyCarrierConsumed);
        registerEnergyAsset(timeParameters);
    }

    /**
     * Only called while the burner is on: a power of zero switches it off before it gets here.
     */
    @Override
    public void operate(double powerFraction_fr, J_TimeVariables timeVariables) {
        // Below its minimum it still burns at its minimum; the heat that was not asked for is lost.
        double burnFraction_fr = Math.max(powerFraction_fr, this.minimumPower_fr);
        double ironPowderUse_kW = burnFraction_fr * this.inputCapacity_kW;
        double heatDelivered_kW = powerFraction_fr * this.outputCapacity_kW;
        this.energyUse_kW = ironPowderUse_kW - heatDelivered_kW;
        this.energyUsed_kWh += this.energyUse_kW * this.timeParameters.getTimeStep_h();
        this.flowsMap.put(this.energyCarrierConsumed, ironPowderUse_kW);
        this.flowsMap.addFlow(this.energyCarrierProduced, -heatDelivered_kW);
    }

    public double getMinimumPower_fr() {
        return this.minimumPower_fr;
    }

    public double getMinimumPower_kW() {
        return this.minimumPower_fr * this.outputCapacity_kW;
    }
}
