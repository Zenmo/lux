package energy.lux.engine.energyassets;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.I_AssetOwner;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.energyassets.I_HeatingAsset;
import energy.lux.engine.optionlists.*;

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
