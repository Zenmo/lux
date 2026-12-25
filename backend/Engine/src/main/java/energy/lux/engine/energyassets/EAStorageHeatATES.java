package energy.lux.engine.energyassets;

import static java.lang.Math.max;

import energy.lux.engine.I_AssetOwner;
import energy.lux.engine.dataclasses.TimeParameters;
import energy.lux.engine.dataclasses.TimeVariables;
import energy.lux.engine.optionlists.OL_AmbientTempType;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;

/**
 * An ATES (aquifer thermal energy storage, WKO in Dutch): a heat storage without losses, sized in kW and kWh.
 */
public class EAStorageHeatATES extends EAStorageHeat {
    /**
     * Empty constructor for serialization.
     */
    public EAStorageHeatATES() {
    }

    /**
     * @param capacityHeat_kW         the most heat it can take in or give out, in kW
     * @param storageCapacity_kWh     the heat it holds when full, in kWh
     * @param storageTemperature_degC the temperature it stores heat at: 1 degC lower when empty, 1 degC higher when full
     * @param initialStateOfCharge_fr how full it starts, 0 (empty) to 1 (full); it returns to this at every reset
     */
    public EAStorageHeatATES(
            I_AssetOwner owner,
            double capacityHeat_kW,
            double storageCapacity_kWh,
            double storageTemperature_degC,
            double initialStateOfCharge_fr,
            TimeParameters timeParameters
    ) {
        // Set up here rather than through EAStorageHeat's constructor, like EABuilding: that constructor
        // registers the asset, and the asset flow category must be set before it registers.
        this.setOwner(owner);
        this.timeParameters = timeParameters;
        this.energyAssetType = OL_EnergyAssetType.STORAGE_HEAT_ATES;
        this.assetFlowCategory = OL_AssetFlowCategories.heatIntoATES_kW;
        this.capacityHeat_kW = validCapacityHeat_kW(capacityHeat_kW);
        this.lossFactor_WpK = 0.0;
        this.ambientTemperatureType = OL_AmbientTempType.FIXED;
        this.minimumTemperature_degC = storageTemperature_degC - 1;
        this.maximumTemperature_degC = storageTemperature_degC + 1;
        double temperatureDifference_degC = this.maximumTemperature_degC - this.minimumTemperature_degC;
        this.storageCapacity_kWh = validStorageCapacity_kWh(storageCapacity_kWh);
        this.heatCapacity_JpK = this.storageCapacity_kWh * 3.6e6 / temperatureDifference_degC;
        this.stateOfCharge_fr = validStateOfCharge_fr(initialStateOfCharge_fr);
        this.initialTemperature_degC = this.minimumTemperature_degC + this.stateOfCharge_fr * temperatureDifference_degC;
        this.temperature_degC = this.initialTemperature_degC;
        this.activeProductionEnergyCarriers.add(OL_EnergyCarriers.HEAT);
        this.activeConsumptionEnergyCarriers.add(OL_EnergyCarriers.HEAT);
        registerEnergyAsset(timeParameters);
    }

    @Override
    public void operate(double powerFraction_fr, TimeVariables timeVariables) {
        super.operate(powerFraction_fr, timeVariables);
        // Positive is heat going in, negative heat coming out.
        double heat_kW = this.flowsMap.get(OL_EnergyCarriers.HEAT);
        this.assetFlowsMap.put(OL_AssetFlowCategories.heatIntoATES_kW, max(0.0, heat_kW));
        this.assetFlowsMap.put(OL_AssetFlowCategories.heatOutOfATES_kW, max(0.0, -heat_kW));
    }

    @Override
    public String toString() {
        return "EAStorageHeatATES: "
                + "capacityHeat_kW = "
                + getCapacityHeat_kW()
                + ", storageCapacity_kWh = "
                + getStorageCapacity_kWh()
                + ", remaining_kWh = "
                + getRemainingHeatStorageHeat_kWh()
                + ", heatCharged_kWh = "
                + this.heatCharged_kWh
                + ", heatDischarged_kWh = "
                + this.heatDischarged_kWh;
    }

    private static double validCapacityHeat_kW(double capacityHeat_kW) {
        if (!(capacityHeat_kW > 0) || !Double.isFinite(capacityHeat_kW)) {
            throw new IllegalArgumentException("ATES capacityHeat_kW must be positive and finite, was " + capacityHeat_kW);
        }
        return capacityHeat_kW;
    }

    private static double validStorageCapacity_kWh(double storageCapacity_kWh) {
        if (!(storageCapacity_kWh > 0) || !Double.isFinite(storageCapacity_kWh)) {
            throw new IllegalArgumentException(
                    "ATES storageCapacity_kWh must be positive and finite, was " + storageCapacity_kWh
            );
        }
        return storageCapacity_kWh;
    }

    private static double validStateOfCharge_fr(double stateOfCharge_fr) {
        if (!(stateOfCharge_fr >= 0 && stateOfCharge_fr <= 1)) {
            throw new IllegalArgumentException(
                    "ATES initialStateOfCharge_fr must be between 0 and 1, was " + stateOfCharge_fr
            );
        }
        return stateOfCharge_fr;
    }
}
