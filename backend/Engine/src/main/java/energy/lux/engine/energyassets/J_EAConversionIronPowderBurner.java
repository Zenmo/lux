package energy.lux.engine.energyassets;

import energy.lux.engine.I_AssetOwner;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import java.io.Serializable;

/**
 * A burner that makes heat from iron powder.
 *
 * <p>Like a gas burner, it burns as much as it is asked for, from off up to its full power. The
 * installation its figures come from can't burn below a share of its full power. The burner itself
 * doesn't keep to that: a management that runs it can, with that share from the averages.
 */
public class J_EAConversionIronPowderBurner extends J_EAConversion implements Serializable, I_HeatingAsset {
    protected double outputTemperature_degC;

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
        this.energyAssetType = OL_EnergyAssetType.IRON_POWDER_BURNER;
        this.energyCarrierProduced = OL_EnergyCarriers.HEAT;
        this.energyCarrierConsumed = OL_EnergyCarriers.IRON_POWDER;
        this.activeProductionEnergyCarriers.add(this.energyCarrierProduced);
        this.activeConsumptionEnergyCarriers.add(this.energyCarrierConsumed);
        registerEnergyAsset(timeParameters);
    }
}
