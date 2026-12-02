package energy.lux.engine.energyassets;

import energy.lux.engine.I_AssetOwner;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;

/**
 * A burner that makes heat from iron powder.
 *
 * <p>Like a gas burner, it burns as much as it is asked for, from off up to its full power. A real
 * installation can't burn below a share of its full power. The burner can be given that share; without
 * it, the share is zero. The burner itself doesn't keep to it: a management that runs it can.
 */
public class J_EAConversionIronPowderBurner extends J_EAConversion implements I_HeatingAsset {
    protected double outputTemperature_degC;
    private double minimumPowerIronPowderBurner_fr = 0.0;

    /**
     * Empty constructor for serialization
     */
    public J_EAConversionIronPowderBurner() {
    }

    public J_EAConversionIronPowderBurner(
            I_AssetOwner owner,
            double outputHeatCapacity_kW,
            double efficiency_r,
            J_TimeParameters timeParameters,
            double outputTemperature_degC
    ) {
        this(owner, outputHeatCapacity_kW, efficiency_r, timeParameters, outputTemperature_degC, 0.0);
    }

    public J_EAConversionIronPowderBurner(
            I_AssetOwner owner,
            double outputHeatCapacity_kW,
            double efficiency_r,
            J_TimeParameters timeParameters,
            double outputTemperature_degC,
            double minimumPowerIronPowderBurner_fr
    ) {
        if (outputHeatCapacity_kW <= 0) {
            throw new RuntimeException(
                    "An iron powder burner needs a heat capacity above zero, not " + outputHeatCapacity_kW + " kW."
            );
        }
        this.setOwner(owner);
        this.timeParameters = timeParameters;
        this.outputCapacity_kW = outputHeatCapacity_kW;
        this.eta_r = efficiency_r;
        this.inputCapacity_kW = this.outputCapacity_kW / this.eta_r;
        this.outputTemperature_degC = outputTemperature_degC;
        this.minimumPowerIronPowderBurner_fr = minimumPowerIronPowderBurner_fr;
        this.energyAssetType = OL_EnergyAssetType.IRON_POWDER_BURNER;
        this.energyCarrierProduced = OL_EnergyCarriers.HEAT;
        this.energyCarrierConsumed = OL_EnergyCarriers.IRON_POWDER;
        this.activeProductionEnergyCarriers.add(this.energyCarrierProduced);
        this.activeConsumptionEnergyCarriers.add(this.energyCarrierConsumed);
        registerEnergyAsset(timeParameters);
    }

    public double getMinimumPowerIronPowderBurner_fr() {
        return this.minimumPowerIronPowderBurner_fr;
    }

    public void setMinimumPowerIronPowderBurner_fr(double minimumPowerIronPowderBurner_fr) {
        this.minimumPowerIronPowderBurner_fr = minimumPowerIronPowderBurner_fr;
    }
}
