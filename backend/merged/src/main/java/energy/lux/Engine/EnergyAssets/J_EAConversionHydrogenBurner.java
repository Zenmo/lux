package energy.lux.Engine.EnergyAssets;

import energy.lux.Engine.I_AssetOwner;
import energy.lux.Engine.EnergyAssets.I_HeatingAsset;
import energy.lux.Engine.DataClasses.J_TimeParameters;
import energy.lux.Engine.OptionLists.OL_EnergyAssetType;
import energy.lux.Engine.OptionLists.OL_EnergyCarriers;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;

/**
 * J_EAConversionGasBurner
 */
public class J_EAConversionHydrogenBurner extends J_EAConversion implements I_HeatingAsset {
    protected double outputTemperature_degC;

    /**
     * Empty constructor for serialization
     */
    public J_EAConversionHydrogenBurner() {
    }

    /**
     * Constructor initializing the fields
     */
    public J_EAConversionHydrogenBurner(
            I_AssetOwner owner,
            double outputHeatCapacity_kW,
            double efficiency_r,
            J_TimeParameters timeParameters,
            double outputTemperature_degC
    ) {
        this.setOwner(owner);
        this.timeParameters = timeParameters;
        this.outputCapacity_kW = outputHeatCapacity_kW;
        this.eta_r = efficiency_r;
        this.inputCapacity_kW = this.outputCapacity_kW / this.eta_r;
        this.outputTemperature_degC = outputTemperature_degC;

        this.energyAssetType = OL_EnergyAssetType.HYDROGEN_BURNER;

        this.energyCarrierProduced = OL_EnergyCarriers.HEAT;
        this.energyCarrierConsumed = OL_EnergyCarriers.HYDROGEN;

        this.activeProductionEnergyCarriers.add(this.energyCarrierProduced);
        this.activeConsumptionEnergyCarriers.add(this.energyCarrierConsumed);
        registerEnergyAsset(timeParameters);
    }
}
