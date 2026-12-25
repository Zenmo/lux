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
 * EAConversionAirConditioner
 */
public class EAConversionAirConditioner extends EAConversion {
    private double coefficientOfPerformance_r;
    protected OL_AmbientTempType ambientTemperatureType;
    public double totalElectricityConsumed_kWh = 0;
    public EABuilding building;

    /**
     * Empty constructor for serialization
     */
    public EAConversionAirConditioner() {
    }

    // Only supports cooling functionality (extracting heat from building). In reality ACs can also be
    // used for heating, in which case it's basically operating as a heatpump. This code is an adapted
    // form of the EAConversionHeatPump.
    /**
     * Constructor initializing the fields
     */
    public EAConversionAirConditioner(
            I_AssetOwner owner,
            double inputElectricCapacity_kW,
            TimeParameters timeParameters,
            EABuilding building
    ) {
        this.energyAssetType = OL_EnergyAssetType.AIR_CONDITIONER;

        this.setOwner(owner);
        this.timeParameters = timeParameters;
        this.inputCapacity_kW = inputElectricCapacity_kW;
        this.building = building;
        this.ambientTemperatureType = OL_AmbientTempType.AMBIENT_AIR;
        // also updates COP
        this.updateAmbientTemperature(building.getAmbientTemperature_degC());
        // Heat is actually 'consumed', but this is the 'useful energy' of the AC; heat
        this.energyCarrierProduced = OL_EnergyCarriers.HEAT;
        // is extracted from the building and exhausted outside. In terms of 'final
        // energy consumption' however, this is counted as energy consumption.
        this.energyCarrierConsumed = OL_EnergyCarriers.ELECTRICITY;

        this.activeProductionEnergyCarriers.add(this.energyCarrierProduced);
        this.activeConsumptionEnergyCarriers.add(this.energyCarrierConsumed);
        this.assetFlowCategory = OL_AssetFlowCategories.airConditionersElectricPower_kW;
        registerEnergyAsset(timeParameters);
    }

    public void updateAmbientTemperature(double ambientTemperature_degC) {
        double buildingTemperature_degC = building.getCurrentTemperature();
        this.coefficientOfPerformance_r = calculateCoefficientOfPerformance(ambientTemperature_degC, buildingTemperature_degC);
        // this represents the current maximum cooling power (heat extracted from
        this.outputCapacity_kW = this.inputCapacity_kW * this.coefficientOfPerformance_r;
        // building!)
    }

    public double getCoefficientOfPerformance() {
        return this.coefficientOfPerformance_r;
    }

    @Override
    public void operate(double powerFraction_fr, TimeVariables timeVariables) {
        double electricityConsumption_kW = powerFraction_fr * this.inputCapacity_kW;
        this.totalElectricityConsumed_kWh += electricityConsumption_kW * this.timeParameters.getTimeStep_h();

        double coldProduction_kW = electricityConsumption_kW * this.coefficientOfPerformance_r;

        this.energyUse_kW = electricityConsumption_kW + coldProduction_kW;
        flowsMap.put(
                OL_EnergyCarriers.HEAT,
                // coldProduction can be seen as the heat flowing into the asset (from
                coldProduction_kW
        );
        // the building), so from the GC-perspective it looks like heat
        // consumption.
        flowsMap.put(OL_EnergyCarriers.ELECTRICITY, electricityConsumption_kW);

        this.assetFlowsMap.addFlow(OL_AssetFlowCategories.airConditionersElectricPower_kW, electricityConsumption_kW);
        this.energyUsed_kWh += energyUse_kW * this.timeParameters.getTimeStep_h();
    }

    public OL_AmbientTempType getAmbientTemperatureType() {
        return this.ambientTemperatureType;
    }

    @Override
    public String toString() {
        return this.energyAssetType
                + ", "
                // + this.energyCarrierConsumed + " -> " + this.energyCarrierProduced + ", "
        + "Electric capacity: "
                + this.inputCapacity_kW
                + " kW, "
                + "with efficiency: "
                + this.getCoefficientOfPerformance()
                + ", "
                + "Energy used: "
                + this.energyUsed_kWh
                + ", "
                + "Current output: "
                + -this.getLastFlows().get(this.energyCarrierProduced)
                + " kW";
    }

    private double calculateCoefficientOfPerformance(double ambientTemperature_degC, double buildingTemperature_degC) {
        // This is the cooling COP, defined as the extracted heat
        // power divided by the input electric power.
        // double coefficientOfPerformance_r = this.eta_r * ( 273.15 + this.outputTemperature_degC ) / (
        // this.outputTemperature_degC - this.baseTemperature_degC );
        double temperatureDifference = max(
                // Limit temperatureDifference to 0-or-higher, meaning outside temp is
                0,
                ambientTemperature_degC - buildingTemperature_degC
        );
        // equal or higher than inside temp. In reality, it can
        // happen that an AC runs with a lower outside temp,
        // but we 'cap' the COP this way.
        double coefficientOfPerformance_r = 5 - 0.10 * temperatureDifference // 'expert judgement'-curve, not based on manufacturer or measurement data
                + 0.00126 * temperatureDifference * temperatureDifference;
        // but on 'typical' efficiencies found online.
        // Ratio of cooling power (extracted heat) to input electric power.
        return coefficientOfPerformance_r;
    }

    @Override
    public void storeStatesAndReset() {
        super.storeStatesAndReset();
        this.totalElectricityConsumed_kWh = 0;
    }
}
