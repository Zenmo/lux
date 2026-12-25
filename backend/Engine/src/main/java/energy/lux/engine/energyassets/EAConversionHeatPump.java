package energy.lux.engine.energyassets;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.I_AssetOwner;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.I_HeatingAsset;
import energy.lux.engine.optionlists.*;

/**
 * EAConversionHeatPump
 */
public class EAConversionHeatPump extends EAConversion implements I_HeatingAsset {
    private double coefficientOfPerformance_r;
    private double belowZeroHeatpumpEtaReductionFactor;
    protected double outputTemperature_degC;
    private double baseTemperature_degC;
    // for water-water heatpump functionality
    private double sourceAssetHeatPower_kW;
    protected OL_AmbientTempType ambientTemperatureType;
    public double totalElectricityConsumed_kWh = 0;
    public EA linkedSourceEnergyAsset;
    public double baseTemperatureReference;

    /**
     * Empty constructor for serialization
     */
    public EAConversionHeatPump() {
    }

    /**
     * Constructor initializing the fields
     */
    public EAConversionHeatPump(
            I_AssetOwner owner,
            double inputElectricCapacity_kW,
            double eta_r,
            TimeParameters timeParameters,
            double outputTemperature_degC,
            double baseTemperature_degC,
            double sourceAssetHeatPower_kW,
            double belowZeroHeatpumpEtaReductionFactor,
            OL_AmbientTempType ambientTemperatureType
    ) {
        this.setOwner(owner);
        this.timeParameters = timeParameters;
        this.inputCapacity_kW = inputElectricCapacity_kW;
        this.eta_r = eta_r;
        this.outputTemperature_degC = outputTemperature_degC;

        this.ambientTemperatureType = ambientTemperatureType;
        this.energyAssetType = switch (ambientTemperatureType) {
            case AMBIENT_AIR, BUILDING -> OL_EnergyAssetType.HEAT_PUMP_AIR;
            case FIXED -> OL_EnergyAssetType.HEAT_PUMP_GROUND;
            case HEAT_GRID, HEAT_STORAGE -> OL_EnergyAssetType.HEAT_PUMP_WATER;
        };
        this.updateAmbientTemperature(this.baseTemperature_degC);

        this.coefficientOfPerformance_r = calculateCoefficientOfPerformance(this.outputTemperature_degC, this.baseTemperature_degC);

        this.sourceAssetHeatPower_kW = sourceAssetHeatPower_kW;
        this.belowZeroHeatpumpEtaReductionFactor = belowZeroHeatpumpEtaReductionFactor;

        this.energyCarrierProduced = OL_EnergyCarriers.HEAT;
        this.energyCarrierConsumed = OL_EnergyCarriers.ELECTRICITY;

        this.activeProductionEnergyCarriers.add(this.energyCarrierProduced);
        this.activeConsumptionEnergyCarriers.add(this.energyCarrierConsumed);
        this.assetFlowCategory = OL_AssetFlowCategories.heatPumpElectricityConsumption_kW;
        registerEnergyAsset(timeParameters);
    }

    public void updateParameters(double baseTemperature_degC, double outputTemperature_degC) {
        this.baseTemperature_degC = baseTemperature_degC;
        this.outputTemperature_degC = outputTemperature_degC;
        if (this.baseTemperature_degC > this.outputTemperature_degC) {
            traceln(
                    "**** EXCEPTION **** Heatpump baseTemperature ( "
                    + this.baseTemperature_degC
                    + ") > outputTemperature ( "
                    + this.outputTemperature_degC
                    + ") "
            );
        }

        this.coefficientOfPerformance_r = calculateCoefficientOfPerformance(this.outputTemperature_degC, this.baseTemperature_degC);
        // water heatpump should take sourceAsset power transfer limitations into account (e.g. residual
        // heat). Ugly but effectively limiting heat power output.
        if (this.sourceAssetHeatPower_kW > 0) {
            this.outputCapacity_kW = min(this.outputCapacity_kW, this.sourceAssetHeatPower_kW / (1 - (1 / coefficientOfPerformance_r)));
        } else {
            this.outputCapacity_kW = this.inputCapacity_kW * this.coefficientOfPerformance_r;
            if (baseTemperature_degC < 0) {
                this.coefficientOfPerformance_r = this.coefficientOfPerformance_r / this.belowZeroHeatpumpEtaReductionFactor;
            }
        }
    }

    public void updateAmbientTemperature(double baseTemperature_degC) {
        // water heatpump should take sourceAsset power transfer limitations into account (e.g. residual
        // heat). Ugly but effectively limiting heat power output.
        updateParameters(baseTemperature_degC, this.outputTemperature_degC);
        this.coefficientOfPerformance_r = calculateCoefficientOfPerformance(this.outputTemperature_degC, this.baseTemperature_degC);
        this.outputCapacity_kW = this.inputCapacity_kW * this.coefficientOfPerformance_r;
    }

    public void setCoefficientOfPerformance(double coefficientOfPerformance_r) {
        this.coefficientOfPerformance_r = coefficientOfPerformance_r;
        this.outputCapacity_kW = this.inputCapacity_kW * this.coefficientOfPerformance_r;
    }

    public double getCoefficientOfPerformance() {
        return this.coefficientOfPerformance_r;
    }

    @Override
    public void operate(double powerFraction_fr, TimeVariables timeVariables) {
        double electricityConsumption_kW = powerFraction_fr * this.inputCapacity_kW;
        this.totalElectricityConsumed_kWh += electricityConsumption_kW * this.timeParameters.getTimeStep_h();
        double heatProduction_kW = electricityConsumption_kW * this.coefficientOfPerformance_r;
        /*
    double heatConsumption_kW = 0;
    if(this.ambientTemperatureType.equals("WATER")) {
    	//traceln("test water heatpump EA code for heat consumption. WATER ambient temp type detected ");
    	double maximumAvailableSourcePower_kW = this.sourceAssetHeatPower_kW;

    	heatConsumption_kW = heatProduction_kW - electricityConsumption_kW;
    	//update effective energy production of source asset!
    	this.linkedSourceEnergyAsset.powerFraction_fr += ( heatConsumption_kW / ((EAProduction)this.linkedSourceEnergyAsset).getCapacityHeat_kW() );
    	this.ownerAsset.linkedSourceEnergyAsset.ea.heatProduction_kW += this.heatConsumption_kW;
      	}
      	*/
        if (this.ambientTemperatureType == OL_AmbientTempType.HEAT_GRID) {
            this.energyUse_kW = 0;
            flowsMap.put(OL_EnergyCarriers.HEAT, -electricityConsumption_kW);
            flowsMap.put(OL_EnergyCarriers.ELECTRICITY, electricityConsumption_kW);
        } else {
            this.energyUse_kW = electricityConsumption_kW - heatProduction_kW;
            flowsMap.put(OL_EnergyCarriers.HEAT, -heatProduction_kW);
            flowsMap.put(OL_EnergyCarriers.ELECTRICITY, electricityConsumption_kW);
        }
        this.assetFlowsMap.addFlow(OL_AssetFlowCategories.heatPumpElectricityConsumption_kW, electricityConsumption_kW);
        this.energyUsed_kWh += energyUse_kW * this.timeParameters.getTimeStep_h();
    }

    public void setSourceAssetHeatPower(double sourceAssetHeatPower_kW) {
        this.sourceAssetHeatPower_kW = sourceAssetHeatPower_kW;
    }

    public void setBaseTemperature_degC(double baseTemperature_degC) {
        this.baseTemperature_degC = baseTemperature_degC;
        this.updateParameters(this.baseTemperature_degC, this.outputTemperature_degC);
    }

    public OL_AmbientTempType getAmbientTemperatureType() {
        return this.ambientTemperatureType;
    }

    public double calculateCoefficientOfPerformance(double outputTemperature_degC, double baseTemperature_degC) {
        // double coefficientOfPerformance_r = this.eta_r * ( 273.15 + this.outputTemperature_degC ) / (
        // this.outputTemperature_degC - this.baseTemperature_degC );
        double temperatureDifference =
                max(
                // Limit temperatureDifference to at least 1 degree.
        1,
                outputTemperature_degC - baseTemperature_degC);
        double coefficientOfPerformance_r = 8.74 - 0.190 * temperatureDifference + 0.00126 * temperatureDifference * temperatureDifference;
        return coefficientOfPerformance_r;
    }

    public double getOutputTemperature_degC() {
        return this.outputTemperature_degC;
    }

    @Override
    public String toString() {
        return "EAConversionHeatPump: "
                + "inputCapacity_kW = "
                + inputCapacity_kW
                + ","
                + "outputCapacity_kW = "
                + outputCapacity_kW
                + ","
                + "baseTemperature_degC = "
                + baseTemperature_degC
                + ","
                + "ambientTemperatureType = "
                + ambientTemperatureType
                + ","
                + "sourceAssetHeatPower_kW = "
                + sourceAssetHeatPower_kW
                + ","
                + "outputTemperature_degC = "
                + outputTemperature_degC;
    }

    @Override
    public void storeStatesAndReset() {
        super.storeStatesAndReset();
        this.totalElectricityConsumed_kWh = 0;
    }
}
