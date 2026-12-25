package energy.lux.engine.energyassets;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.I_AssetOwner;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.optionlists.*;

/**
 * Airco
 */
public class EAAirConditioner extends EAFlex {
    double capacityElectric_kW;
    int remainingONtimesteps = 0;

    /**
     * Empty constructor for serialization
     */
    public EAAirConditioner() {
    }

    /**
     * Constructor initializing the fields
     */
    public EAAirConditioner(I_AssetOwner owner, double capacityElectric_kW, TimeParameters timeParameters) {
        this.setOwner(owner);
        this.timeParameters = timeParameters;
        this.capacityElectric_kW = capacityElectric_kW;
        this.activeConsumptionEnergyCarriers.add(OL_EnergyCarriers.ELECTRICITY);
        // this.assetFlowCategory = OL_AssetFlowCategories.AIRCO; // bestaat nog niet!
        this.registerEnergyAsset(timeParameters);
    }

    @Override
    public void operate(double powerFraction_fr, TimeVariables timeVariables) {
        if (remainingONtimesteps > 0) {
            this.remainingONtimesteps--;
            double electricityConsumption_kW = powerFraction_fr * this.capacityElectric_kW;
            this.energyUse_kW = electricityConsumption_kW;
            this.energyUsed_kWh += this.energyUse_kW * this.timeParameters.getTimeStep_h();
            this.flowsMap.put(OL_EnergyCarriers.ELECTRICITY, electricityConsumption_kW);
        }
    }

    public void turnOnAirConditioner(int numberOfTimesteps) {
        this.remainingONtimesteps = numberOfTimesteps;
    }

    @Override
    public String toString() {
        return super.toString();
    }
}
