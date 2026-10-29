package energy.lux.engine.energyassets;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.I_AssetOwner;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;

/**
 * J_EAStorageGas
 */
public class J_EAStorageGas extends J_EAStorage {
    private OL_EnergyCarriers energyCarrier = OL_EnergyCarriers.METHANE;
    private double lossFactor_r = 0;
    protected double capacityGas_kW;

    /**
     * Default constructor
     */
    public J_EAStorageGas() {
    }

    /**
     * Constructor initializing the fields
     */
    public J_EAStorageGas(
            I_AssetOwner owner,
            double capacityGas_kW,
            double storageCapacity_kWh,
            double stateOfCharge_fr,
            J_TimeParameters timeParameters
    ) {
        this.setOwner(owner);
        this.timeParameters = timeParameters;
        this.capacityGas_kW = capacityGas_kW;
        this.storageCapacity_kWh = storageCapacity_kWh;
        this.stateOfCharge_fr = stateOfCharge_fr;
        this.energyAssetType = OL_EnergyAssetType.STORAGE_GAS;
        this.activeProductionEnergyCarriers.add(this.energyCarrier);
        this.activeConsumptionEnergyCarriers.add(this.energyCarrier);
        registerEnergyAsset(timeParameters);
    }

    @Override
    public void operate(double powerFraction_fr, J_TimeVariables timeVariables) {
        // Gas power going into Storage, negative if going out.
        double // Gas power going into Storage, negative if going out.
        inputPower_kW = powerFraction_fr * capacityGas_kW;

        double deltaEnergy_kWh = inputPower_kW * timeParameters.getTimeStep_h();
        // Prevent negative charge
        deltaEnergy_kWh = -min(-deltaEnergy_kWh, (stateOfCharge_fr * storageCapacity_kWh));
        // Prevent overcharge
        deltaEnergy_kWh = min(deltaEnergy_kWh, (1 - stateOfCharge_fr) * storageCapacity_kWh);

        inputPower_kW = deltaEnergy_kWh / timeParameters.getTimeStep_h();

        double methaneProduction_kW = max(-inputPower_kW, 0);
        double methaneConsumption_kW = max(inputPower_kW, 0);
        discharged_kWh += methaneProduction_kW * timeParameters.getTimeStep_h();
        charged_kWh += methaneConsumption_kW * timeParameters.getTimeStep_h();

        updateStateOfCharge(deltaEnergy_kWh);
        flowsMap.put(OL_EnergyCarriers.METHANE, methaneConsumption_kW - methaneProduction_kW);
    }

    @Override
    public String toString() {
        return "type = "
                + this.getClass().toString()
                + " "
                + "stateOfCharge_fr = "
                + this.stateOfCharge_fr
                + " "
                + "storageCapacity_kWh = "
                + this.storageCapacity_kWh
                + " "
                + "capacityGas_kW = "
                + this.capacityGas_kW
                + " "
                + "discharged_kWh "
                + this.discharged_kWh
                + " "
                + "charged_kWh "
                + this.charged_kWh
                + " ";
    }

    public double getCapacityAvailable_kW() {
        double availableCapacity_kW;
        if (stateOfCharge_fr * storageCapacity_kWh > capacityGas_kW * timeParameters.getTimeStep_h()) {
            availableCapacity_kW = capacityGas_kW;
        } else {
            availableCapacity_kW = stateOfCharge_fr * storageCapacity_kWh / timeParameters
                // Allow to drain completely
                .getTimeStep_h();
        }
        return availableCapacity_kW;
    }

    public double getCapacityGas_kW() {
        return capacityGas_kW;
    }

    public double getTotalChargeAmount_kWh() {
        return charged_kWh;
    }

    public double getTotalDischargeAmount_kWh() {
        return discharged_kWh;
    }

    @Override
    protected void updateStateOfCharge(double deltaEnergy_kWh) {
        stateOfCharge_fr += deltaEnergy_kWh / storageCapacity_kWh;
    }
}
