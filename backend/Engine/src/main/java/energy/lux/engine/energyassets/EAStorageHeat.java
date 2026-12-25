package energy.lux.engine.energyassets;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.I_AssetOwner;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.optionlists.*;

/**
 * EAStorageHeat
 */
public class EAStorageHeat extends EAStorage {
    public OL_EnergyCarriers storageMedium = OL_EnergyCarriers.HEAT;
    protected double lossFactor_WpK;
    protected double capacityHeat_kW;
    protected double heatCharged_kWh;
    protected double heatDischarged_kWh;
    protected double temperature_degC;
    protected double temperatureStored_degC;
    protected double initialTemperature_degC;
    protected double minimumTemperature_degC;
    protected double maximumTemperature_degC;
    private double setTemperature_degC;
    protected double heatCapacity_JpK;
    protected double ambientTemperature_degC;
    protected double ambientEnergyAbsorbed_kWh = 0;
    protected double ambientEnergyAbsorbedStored_kWh = 0;
    protected OL_AmbientTempType ambientTemperatureType;
    // Secureing updates
    private boolean updateAmbientTemperatureHasBeenCalled = false;

    /**
     * Default constructor
     */
    public EAStorageHeat() {
    }

    /**
     * Constructor initializing the fields
     */
    public EAStorageHeat(
            I_AssetOwner owner,
            OL_EnergyAssetType energyAssetType,
            double capacityHeat_kW,
            double lossFactor_WpK,
            TimeParameters timeParameters,
            double initialTemperature_degC,
            double minimumTemperature_degC,
            double maximumTemperature_degC,
            double setTemperature_degC,
            double heatCapacity_JpK,
            OL_AmbientTempType ambientTemperatureType
    ) {
        this.setOwner(owner);
        this.timeParameters = timeParameters;
        this.energyAssetType = energyAssetType;
        this.capacityHeat_kW = capacityHeat_kW;
        this.lossFactor_WpK = lossFactor_WpK;
        this.temperature_degC = initialTemperature_degC;
        this.initialTemperature_degC = initialTemperature_degC;
        this.minimumTemperature_degC = minimumTemperature_degC;
        this.maximumTemperature_degC = maximumTemperature_degC;
        this.setTemperature_degC = setTemperature_degC;

        if (maximumTemperature_degC <= minimumTemperature_degC) {
            throw new IllegalArgumentException(
                    "Heatbuffer maximumTemperature_degC (" + maximumTemperature_degC
                    + ") must be greater than minimumTemperature_degC (" + minimumTemperature_degC + ")."
            );
        }
        if (this.initialTemperature_degC > this.maximumTemperature_degC
                || this.initialTemperature_degC < this.minimumTemperature_degC) {
            new RuntimeException(
                    "Heatbuffer initial temperature is not within the defined min/max temperature limits of the buffer"
            );
        }
        if (this.setTemperature_degC > this.maximumTemperature_degC
                || this.setTemperature_degC < this.minimumTemperature_degC) {
            new RuntimeException(
                    "Heatbuffer set temperature is not within the defined min/max temperature limits of the buffer"
            );
        }

        this.heatCapacity_JpK = heatCapacity_JpK;
        this.ambientTemperatureType = ambientTemperatureType;
        this.storageCapacity_kWh = (maximumTemperature_degC - minimumTemperature_degC) * heatCapacity_JpK / 3.6e+6;
        this.stateOfCharge_fr = ((initialTemperature_degC - minimumTemperature_degC) / (maximumTemperature_degC - minimumTemperature_degC));
        this.activeProductionEnergyCarriers.add(OL_EnergyCarriers.HEAT);
        this.activeConsumptionEnergyCarriers.add(OL_EnergyCarriers.HEAT);
        registerEnergyAsset(timeParameters);
    }

    public double calculateLoss_kW() {
        if (ambientTemperatureType != OL_AmbientTempType.FIXED && !this.updateAmbientTemperatureHasBeenCalled) {
            new RuntimeException(
                    "Ambient temperature has not been updated for the heat storage asset, make sure to call "
                    + "the updateAmbientTemperature() method while using a heat storage"
            );
        } else {
            updateAmbientTemperatureHasBeenCalled = false;
        }
        double heatLoss_kW = lossFactor_WpK * (temperature_degC - ambientTemperature_degC) * 0.001;
        return heatLoss_kW;
    }

    @Override
    public void operate(double powerFraction_fr, TimeVariables timeVariables) {
        // traceln("StorageAsset Heat Operatefunctie: ambienttemperature = "+ambientTemperature_degC);
        // traceln("StorageAsset Heat Operatefunctie: ambienttemperature = "+ambientTemperature_degC+" |
        // powerFraction_fr = " + ratioOfChargeCapacity_r + ".");
        // traceln("<><><><> heatstorage reset heatproduction = "+heatProduction_kW+",
        // heatconsumption_kW = "+heatConsumption_kW+" heatProduced_kWh = "+heatProduced_kWh +
        // "heatConsumed = "+heatConsumed_kWh + ", losses= "+energyUsed_kWh );
        // Heat lost to the environment; this call also updates energyUse_kW and
        double // Heat lost to the environment; this call also updates energyUse_kW and
        lossPower_kW = calculateLoss_kW();
        // the 'state of charge' (temperature).
        this.energyUse_kW = lossPower_kW;
        energyUsed_kWh += max(0, energyUse_kW * timeParameters
            // Only heat loss! Not heat gain when outside is hotter than
            .getTimeStep_h());
        // inside!
        // Calculate requested input power
        // positive power means adding heat to the buffer
        double // positive power means adding heat to the buffer
        inputPower_kW = powerFraction_fr * capacityHeat_kW;
        // Limit input power to usable SoC range (0-1) (Only limits power requests and input, not
        // losses!)
        double usableEnergyInStorage_kWh =
                (stateOfCharge_fr * storageCapacity_kWh) - (lossPower_kW * timeParameters.getTimeStep_h());
        inputPower_kW = -min(
                // Prevent negative charge
                -inputPower_kW,
                usableEnergyInStorage_kWh / timeParameters.getTimeStep_h()
        );
        inputPower_kW = min(
                inputPower_kW,
                (storageCapacity_kWh - usableEnergyInStorage_kWh) / timeParameters
                    // Prevent overcharge
                    .getTimeStep_h()
        );
        // Accounting of (dis)charged heat
        double heatDischarged_kW = max(-inputPower_kW, 0);
        double heatCharged_kW = max(inputPower_kW, 0);
        heatDischarged_kWh += heatDischarged_kW * timeParameters.getTimeStep_h();
        heatCharged_kWh += heatCharged_kW * timeParameters.getTimeStep_h();

        double deltaEnergy_kWh = (inputPower_kW - lossPower_kW) * timeParameters
            // to check the request with the energy currently in storage
            .getTimeStep_h();
        updateStateOfCharge(deltaEnergy_kWh);

        if (this.temperature_degC > this.maximumTemperature_degC) {
            traceln("Warning!! Heat storage temperature too high! Strorage asset: %s", this);
        } else if (this.temperature_degC < this.minimumTemperature_degC) {
            traceln("Warning!! Heat storage temperature too low! Strorage asset: %s", this);
        }

        flowsMap.put(OL_EnergyCarriers.HEAT, heatCharged_kW - heatDischarged_kW);
    }

    @Override
    public void storeStatesAndReset() {
        // Each energy asset that has some states should overwrite this function!
        energyUsedStored_kWh = energyUsed_kWh;
        ambientEnergyAbsorbedStored_kWh = ambientEnergyAbsorbed_kWh;
        energyUsed_kWh = 0.0;
        ambientEnergyAbsorbed_kWh = 0.0;
        temperatureStored_degC = temperature_degC;
        temperature_degC = initialTemperature_degC;
        stateOfCharge_fr = computeStateOfCharge_fr(temperature_degC);
        heatCharged_kWh = 0;
        heatDischarged_kWh = 0;
        clear();
    }

    @Override
    public void restoreStates() {
        // Each energy asset that has some states should overwrite this function!
        energyUsed_kWh = energyUsedStored_kWh;
        ambientEnergyAbsorbed_kWh = ambientEnergyAbsorbedStored_kWh;
        temperature_degC = temperatureStored_degC;
        stateOfCharge_fr = computeStateOfCharge_fr(temperature_degC);
    }

    @Override
    public String toString() {
        return "type = "
                + this.getClass().toString()
                + " "
                + "Energy consumed = "
                + this.energyUsed_kWh
                + " temp = "
                + this.temperature_degC
                + " "
                + "capacityHeat_kW = "
                + this.capacityHeat_kW
                + " "
                + "stateOfCharge_fr = "
                + this.stateOfCharge_fr
                + " "
                + "minimumTemperature_degC = "
                + this.minimumTemperature_degC
                + " "
                + "maximumTemperature_degC = "
                + this.maximumTemperature_degC
                + " "
                + "setTemperature_degC = "
                + this.setTemperature_degC
                + " "
                + "ambientTemperature_degC = "
                + this.ambientTemperature_degC
                + " "
                + "energyUsed_kWh (losses) = "
                + this.energyUsed_kWh
                + " "
                + "heatDischarged_kWh = "
                + this.heatDischarged_kWh
                + " "
                + "heatCharged_kWh = "
                + this.heatCharged_kWh
                + " ";
    }

    public double getInitialTemperature_degC() {
        return this.initialTemperature_degC;
    }

    public double getSetTemperature_degC() {
        return setTemperature_degC;
    }

    public double getMinimumTemperature_degC() {
        return minimumTemperature_degC;
    }

    public double getMaximumTemperature_degC() {
        return maximumTemperature_degC;
    }

    public double getCapacityHeat_kW() {
        return this.capacityHeat_kW;
    }

    public double getHeatCapacity_JpK() {
        return heatCapacity_JpK;
    }

    public double getLossFactor_WpK() {
        return lossFactor_WpK;
    }

    public double getAmbientEnergyAbsorbed_kWh() {
        return ambientEnergyAbsorbed_kWh;
    }

    public double getAmbientTemperature_degC() {
        return ambientTemperature_degC;
    }

    public OL_AmbientTempType getAmbientTemperatureType() {
        return this.ambientTemperatureType;
    }

    public double getStartingHeatStorageHeat_kWh() {
        return (this.initialTemperature_degC - this.minimumTemperature_degC) * heatCapacity_JpK / 3.6e6;
    }

    public double getRemainingHeatStorageHeat_kWh() {
        return (this.temperature_degC - this.minimumTemperature_degC) * heatCapacity_JpK / 3.6e6;
    }

    public void updateAmbientTemperature(double currentAmbientTemperature_degC) {
        this.updateAmbientTemperatureHasBeenCalled = true;
        ambientTemperature_degC = currentAmbientTemperature_degC;
    }

    // @Override
    public double getCurrentTemperature() {
        return temperature_degC;
    }

    private double computeStateOfCharge_fr(double temperature_degC) {
        return (temperature_degC - minimumTemperature_degC) / (maximumTemperature_degC - minimumTemperature_degC);
    }

    @Override
    protected void updateStateOfCharge(double deltaEnergy_kWh) {
        double temperatureDelta_degC = deltaEnergy_kWh / (heatCapacity_JpK / 3.6E6);
        this.temperature_degC += temperatureDelta_degC;
        stateOfCharge_fr = computeStateOfCharge_fr(this.temperature_degC);
    }
}
