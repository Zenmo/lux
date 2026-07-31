package energy.lux.Engine.EnergyAssets;

import energy.lux.Engine.I_AssetOwner;
import energy.lux.Engine.DataClasses.J_TimeParameters;
import energy.lux.Engine.DataClasses.J_TimeVariables;
import energy.lux.Engine.OptionLists.OL_AssetFlowCategories;
import energy.lux.Engine.OptionLists.OL_EnergyCarriers;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;

/**
 * Airco
 */
public class J_EAAirco extends J_EAFlex {
    double capacityElectric_kW;
    int remainingONtimesteps = 0;

    /**
     * Empty constructor for serialization
     */
    public J_EAAirco() {
    }

    /**
     * Constructor initializing the fields
     */
    public J_EAAirco(I_AssetOwner owner, double capacityElectric_kW, J_TimeParameters timeParameters) {
        this.setOwner(owner);
        this.timeParameters = timeParameters;
        this.capacityElectric_kW = capacityElectric_kW;
        this.activeConsumptionEnergyCarriers.add(OL_EnergyCarriers.ELECTRICITY);
        // this.assetFlowCategory = OL_AssetFlowCategories.AIRCO; // bestaat nog niet!
        this.registerEnergyAsset(timeParameters);
    }

    @Override
    public void operate(double powerFraction_fr, J_TimeVariables timeVariables) {
        if (remainingONtimesteps > 0) {
            this.remainingONtimesteps--;
            double electricityConsumption_kW = powerFraction_fr * this.capacityElectric_kW;
            this.energyUse_kW = electricityConsumption_kW;
            this.energyUsed_kWh += this.energyUse_kW * this.timeParameters.getTimeStep_h();
            this.flowsMap.put(OL_EnergyCarriers.ELECTRICITY, electricityConsumption_kW);
        }
    }

    public void turnOnAirco(int nbTimesteps) {
        this.remainingONtimesteps = nbTimesteps;
    }

    @Override
    public String toString() {
        return super.toString();
    }
}
