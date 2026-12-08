package energy.lux.engine.energyassets;

import static java.lang.Math.max;

import energy.lux.engine.I_AssetOwner;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.optionlists.OL_AmbientTempType;
import energy.lux.engine.optionlists.OL_AssetFlowCategories;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;

/**
 * A WKO (warmte-koudeopslag, aquifer thermal energy storage) that feeds a heat network, run by
 * J_HeatingManagementDistrictHeatingWKO. It is a heat storage without losses, given in kW and kWh rather than
 * by its temperatures.
 *
 * <p>Like a battery it carries two asset flow categories: heat put in is heatIntoWKO_kW,
 * heat taken out is heatOutOfWKO_kW.
 *
 * <p>The energy balance sees it as a storage. Heat taken out lowers the stored energy; it is not counted as
 * production. A WKO that ends the year emptier than it started therefore lowers the area's self-sufficiency, which
 * leaves energy taken from storage out of what the area made itself.
 *
 * <p>The temperatures are bookkeeping only. The store runs between MIN_TEMPERATURE_degC and
 * MAX_TEMPERATURE_degC, its heat capacity chosen so that this band holds the storage capacity. Nothing reads
 * the temperature: with no losses it changes no flow.
 */
public class J_EAStorageHeatWKO extends J_EAStorageHeat {
    /** Bottom of the bookkeeping temperature band: an empty WKO. */
    public static final double MIN_TEMPERATURE_degC = 5.0;
    /** Top of the bookkeeping temperature band: a full WKO. */
    public static final double MAX_TEMPERATURE_degC = 20.0;

    /**
     * Empty constructor for serialization.
     */
    public J_EAStorageHeatWKO() {
    }

    /**
     * @param capacityHeat_kW         the most heat it can take in or give out, in kW
     * @param storageCapacity_kWh     the heat it holds when full, in kWh
     * @param initialStateOfCharge_fr how full it starts, 0 (empty) to 1 (full); it returns to this at every reset
     */
    public J_EAStorageHeatWKO(
            I_AssetOwner owner,
            double capacityHeat_kW,
            double storageCapacity_kWh,
            double initialStateOfCharge_fr,
            J_TimeParameters timeParameters
    ) {
        // Set up here rather than through J_EAStorageHeat's constructor, like J_EABuilding: that constructor
        // registers the asset, and the asset flow category must be set before it registers.
        double deltaT_degC = MAX_TEMPERATURE_degC - MIN_TEMPERATURE_degC;
        this.setOwner(owner);
        this.timeParameters = timeParameters;
        this.energyAssetType = OL_EnergyAssetType.STORAGE_HEAT_WKO;
        this.assetFlowCategory = OL_AssetFlowCategories.heatIntoWKO_kW;
        this.capacityHeat_kW = validCapacityHeat_kW(capacityHeat_kW);
        this.lossFactor_WpK = 0.0;
        this.ambientTempType = OL_AmbientTempType.FIXED;
        this.minTemperature_degC = MIN_TEMPERATURE_degC;
        this.maxTemperature_degC = MAX_TEMPERATURE_degC;
        this.storageCapacity_kWh = validStorageCapacity_kWh(storageCapacity_kWh);
        this.heatCapacity_JpK = this.storageCapacity_kWh * 3.6e6 / deltaT_degC;
        this.stateOfCharge_fr = validStateOfCharge_fr(initialStateOfCharge_fr);
        this.initialTemperature_degC = MIN_TEMPERATURE_degC + this.stateOfCharge_fr * deltaT_degC;
        this.temperature_degC = this.initialTemperature_degC;
        this.activeProductionEnergyCarriers.add(OL_EnergyCarriers.HEAT);
        this.activeConsumptionEnergyCarriers.add(OL_EnergyCarriers.HEAT);
        registerEnergyAsset(timeParameters);
    }

    @Override
    public void operate(double powerFraction_fr, J_TimeVariables timeVariables) {
        super.operate(powerFraction_fr, timeVariables);
        // Positive is heat going in, negative heat coming out.
        double heat_kW = this.flowsMap.get(OL_EnergyCarriers.HEAT);
        this.assetFlowsMap.put(OL_AssetFlowCategories.heatIntoWKO_kW, max(0.0, heat_kW));
        this.assetFlowsMap.put(OL_AssetFlowCategories.heatOutOfWKO_kW, max(0.0, -heat_kW));
    }

    @Override
    public String toString() {
        return "J_EAStorageHeatWKO: "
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
            throw new IllegalArgumentException("WKO capacityHeat_kW must be positive and finite, was " + capacityHeat_kW);
        }
        return capacityHeat_kW;
    }

    private static double validStorageCapacity_kWh(double storageCapacity_kWh) {
        if (!(storageCapacity_kWh > 0) || !Double.isFinite(storageCapacity_kWh)) {
            throw new IllegalArgumentException(
                    "WKO storageCapacity_kWh must be positive and finite, was " + storageCapacity_kWh
            );
        }
        return storageCapacity_kWh;
    }

    private static double validStateOfCharge_fr(double stateOfCharge_fr) {
        if (!(stateOfCharge_fr >= 0 && stateOfCharge_fr <= 1)) {
            throw new IllegalArgumentException(
                    "WKO initialStateOfCharge_fr must be between 0 and 1, was " + stateOfCharge_fr
            );
        }
        return stateOfCharge_fr;
    }
}
