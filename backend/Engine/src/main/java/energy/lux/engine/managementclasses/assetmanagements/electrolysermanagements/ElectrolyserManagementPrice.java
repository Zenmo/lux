package energy.lux.engine.managementclasses.assetmanagements.electrolysermanagements;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.EAConversionElectrolyser;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.*;
import java.util.*;

/**
 * ElectrolyserManagementPrice
 */
public class ElectrolyserManagementPrice implements I_ElectrolyserManagement {
    private GridConnection gc;
    private TimeParameters timeParameters;
    // Management specific
    private double electricityPriceMaximumForProfit_eurpkWh = 0;
    // Default only produce hydrogen when electricity price is negative. Possible to set
    // differently.
    private List<Double> forecastElectricityPrice_eurpkWh = new ArrayList<>();
    // Storing
    private List<Double> storedForecastElectricityPrice_eurpkWh = new ArrayList<>();

    /**
     * Empty constructor for serialization
     */
    public ElectrolyserManagementPrice() {
    }

    /**
     * Default constructor
     */
    public ElectrolyserManagementPrice(GridConnection gc, TimeParameters timeParameters) {
        this.gc = gc;
        this.timeParameters = timeParameters;
    }

    /**
     * Default constructor initializing electricity price limit
     */
    public ElectrolyserManagementPrice(
            GridConnection gc,
            double electricityPriceMaximumForProfit_eurpkWh,
            TimeParameters timeParameters
    ) {
        this.gc = gc;
        this.timeParameters = timeParameters;
        this.electricityPriceMaximumForProfit_eurpkWh = electricityPriceMaximumForProfit_eurpkWh;
    }

    public void manageElectrolyser(TimeVariables timeVariables) {
        // Get the electrolyser asset
        EAConversionElectrolyser electrolyserAsset = (EAConversionElectrolyser) findFirst(gc.conversionAssets, asset -> asset.getEAType() == OL_EnergyAssetType.ELECTROLYSER);
        // Define forecast time
        double forecastTime_h = electrolyserAsset.getStartUpTimeStandby_h() + 2 * timeParameters.getTimeStep_h();
        // Set electrolyser state
        if (electrolyserAsset.usesElectrolyserStates()) {
            electrolyserStateControlPrice(electrolyserAsset, forecastTime_h, timeVariables);
        }
        // Get the limit of the GC itself
        double allowedDeliveryCapacity_kW = gc.liveConnectionMetaData.getContractedDeliveryCapacity_kW();
        double availableElectricPower_kW =
                max(0, allowedDeliveryCapacity_kW - gc.currentBalanceFlowsMap_kW.get(OL_EnergyCarriers.ELECTRICITY));
        // Define the electrolyserSetpoint_kW based on the current state
        double electrolyserSetpointElectric_kW = 0;
        if (electrolyserAsset.usesElectrolyserStates()) {
            switch (electrolyserAsset.getState()) {
                case SHUTDOWN:
                case STANDBY:
                    electrolyserSetpointElectric_kW = 0;
                    break;
                case POWER_UP:
                case IDLE:
                    electrolyserSetpointElectric_kW = electrolyserAsset.getInputCapacity_kW() * electrolyserAsset.getIdlePowerLoadRatio_r();
                    break;
                case FUNCTIONAL:
                    electrolyserSetpointElectric_kW = electrolyserAsset.getInputCapacity_kW() * electrolyserAsset.getMinimumProductionRatio_r();
                    break;
                case FULLCAPACITY:
                    electrolyserSetpointElectric_kW = electrolyserAsset.getInputCapacity_kW();
                    break;
            }
        } else if (gc.energyModel.dayAheadElectricityPricingProfilePointer_eurpMWh.getCurrentValue() / 1000.0 < this.electricityPriceMaximumForProfit_eurpkWh) {
            electrolyserSetpointElectric_kW = electrolyserAsset.getInputCapacity_kW();
        }
        // Limit to the GC limit
        electrolyserSetpointElectric_kW = min(availableElectricPower_kW, electrolyserSetpointElectric_kW);
        // Run the asset
        gc.updateFlexAssetFlows(
                electrolyserAsset,
                electrolyserSetpointElectric_kW / electrolyserAsset.getInputCapacity_kW(),
                timeVariables
        );
    }

    public void setElectricityPriceMaximumForProfit_eurpkWh(double electricityPriceMaximumForProfit_eurpkWh) {
        this.electricityPriceMaximumForProfit_eurpkWh = electricityPriceMaximumForProfit_eurpkWh;
    }

    public void restoreStates() {
        this.forecastElectricityPrice_eurpkWh = this.storedForecastElectricityPrice_eurpkWh;
    }

    @Override
    public String toString() {
        return "ElectrolyserManagementPrice: \n"
                + "electricityPriceMaximumForProfit_eurpkWh: "
                + this.electricityPriceMaximumForProfit_eurpkWh;
    }

    //// Store and reset states
    public void storeStatesAndReset() {
        this.storedForecastElectricityPrice_eurpkWh = this.forecastElectricityPrice_eurpkWh;
        this.forecastElectricityPrice_eurpkWh = new ArrayList<>();
    }

    private void electrolyserStateControlPrice(
            EAConversionElectrolyser electrolyserAsset,
            double forecastTime_h,
            TimeVariables timeVariables
    ) {
        double currentElectricityPrice_eurpkWh =
                gc.energyModel.dayAheadElectricityPricingProfilePointer_eurpMWh.getCurrentValue() / 1000.0;
        int forecastSteps = roundToInt(forecastTime_h / timeParameters.getTimeStep_h());
        // Initialize forecast list
        if (forecastElectricityPrice_eurpkWh.size() == 0) {
            for (int i = timeVariables.getTimeStepsElapsed(); i < timeVariables.getTimeStepsElapsed() + forecastSteps; i++) {
                forecastElectricityPrice_eurpkWh.add(
                        gc.energyModel.dayAheadElectricityPricingProfilePointer_eurpMWh.getValue(
                                timeVariables.getTime_h() + i * timeParameters.getTimeStep_h()
                        ) / 1000.0
                );
            }
        } else // Roll forecast forward
        {
            forecastElectricityPrice_eurpkWh.remove(0);
            forecastElectricityPrice_eurpkWh.add(
                    gc.energyModel.dayAheadElectricityPricingProfilePointer_eurpMWh.getValue(
                            timeVariables.getTime_h() + forecastTime_h
                    ) / 1000.0
            );
        }

        switch (electrolyserAsset.getState()) {
            case SHUTDOWN:
            case STANDBY:
                // Only power up if price is profitable for at least 2 timesteps after startup
                if (forecastElectricityPrice_eurpkWh.get(forecastSteps - 2) < this.electricityPriceMaximumForProfit_eurpkWh
                        && forecastElectricityPrice_eurpkWh.get(forecastSteps - 1) < this.electricityPriceMaximumForProfit_eurpkWh) {
                    electrolyserAsset.setElectrolyserState(OL_ElectrolyserState.POWER_UP);
                    electrolyserAsset.setRemainingPowerUpDuration_timesteps(
                            roundToInt(electrolyserAsset.getStartUpTimeStandby_h() / timeParameters.getTimeStep_h())
                    );
                }
                break;
            case POWER_UP:
                if (electrolyserAsset.getRemainingPowerUpDuration_timesteps() == 0) {
                    electrolyserAsset.setElectrolyserState(OL_ElectrolyserState.IDLE);
                }
                break;
            case IDLE:
                if (currentElectricityPrice_eurpkWh < this.electricityPriceMaximumForProfit_eurpkWh) {
                    electrolyserAsset.setElectrolyserState(OL_ElectrolyserState.FUNCTIONAL);
                } else {
                    electrolyserAsset.setElectrolyserState(OL_ElectrolyserState.STANDBY);
                }
                break;
            case FUNCTIONAL:
                if (currentElectricityPrice_eurpkWh < this.electricityPriceMaximumForProfit_eurpkWh) {
                    electrolyserAsset.setElectrolyserState(OL_ElectrolyserState.FULLCAPACITY);
                } else {
                    electrolyserAsset.setElectrolyserState(OL_ElectrolyserState.IDLE);
                }
                break;
            case FULLCAPACITY:
                if (currentElectricityPrice_eurpkWh < this.electricityPriceMaximumForProfit_eurpkWh) {
                    // Stay at full capacity
                } else {
                    electrolyserAsset.setElectrolyserState(OL_ElectrolyserState.IDLE);
                }
                break;
        }
    }
}
