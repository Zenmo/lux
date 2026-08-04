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
import java.io.*;

/**
 * J_EAConversionGasBurner
 */
public class J_EAConversionGasBurner extends J_EAConversion implements Serializable, I_HeatingAsset {
    protected double outputTemperature_degC;

    /**
     * Empty constructor for serialization
     */
    public J_EAConversionGasBurner() {
    }

    /**
     * Constructor initializing the fields
     */
    public J_EAConversionGasBurner(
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

        this.energyAssetType = OL_EnergyAssetType.GAS_BURNER;

        this.energyCarrierProduced = OL_EnergyCarriers.HEAT;
        this.energyCarrierConsumed = OL_EnergyCarriers.METHANE;

        this.activeProductionEnergyCarriers.add(this.energyCarrierProduced);
        this.activeConsumptionEnergyCarriers.add(this.energyCarrierConsumed);

        if (outputHeatCapacity_kW == 0) {
            throw new RuntimeException(String.format(
                    "Exception: J_EAGasBurner with capacityHeat_kW = 0, invalid state! Energy Asset: %s",
                    this
            ));
        }

        registerEnergyAsset(timeParameters);
    }
}
