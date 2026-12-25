package energy.lux.engine.energyassets;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.I_AssetOwner;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.I_HeatingAsset;
import energy.lux.engine.optionlists.*;

/**
 * EAConversionElectricHeater
 */
public class EAConversionElectricHeater extends EAConversion implements I_HeatingAsset {
    protected double outputTemperature_degC;

    /**
     * Empty constructor for serialization
     */
    public EAConversionElectricHeater() {
    }

    /**
     * Default constructor initializing the fields
     */
    public EAConversionElectricHeater(
            I_AssetOwner owner,
            double outputHeatCapacity_kW,
            double efficiency_r,
            TimeParameters timeParameters,
            double outputTemperature_degC
    ) {
        this.setOwner(owner);
        this.timeParameters = timeParameters;
        this.outputCapacity_kW = outputHeatCapacity_kW;
        this.eta_r = efficiency_r;
        this.inputCapacity_kW = this.outputCapacity_kW / this.eta_r;

        this.outputTemperature_degC = outputTemperature_degC;

        this.energyAssetType = OL_EnergyAssetType.ELECTRIC_HEATER;

        this.energyCarrierProduced = OL_EnergyCarriers.HEAT;
        this.energyCarrierConsumed = OL_EnergyCarriers.ELECTRICITY;

        this.activeProductionEnergyCarriers.add(this.energyCarrierProduced);
        this.activeConsumptionEnergyCarriers.add(this.energyCarrierConsumed);
        this.assetFlowCategory = OL_AssetFlowCategories.electricHeaterElectricityConsumption_kW;
        registerEnergyAsset(timeParameters);
    }

    @Override
    public void operate(double powerFraction_fr, TimeVariables timeVariables) {
        super.operate(powerFraction_fr, timeVariables);
    }

    // @Override
    public double getCurrentTemperature() {
        return outputTemperature_degC;
    }
}
