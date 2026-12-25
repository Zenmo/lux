package energy.lux.engine.dataclasses;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;
import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.JsonIgnoreType;
import energy.lux.engine.*;
import energy.lux.engine.datastructures.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.*;
import energy.lux.engine.utils.LUXMath;
import energy.lux.engine.utils.NullUtil;

import java.util.*;

/**
 * RapidRunData
 */
@JsonIgnoreType
public class RapidRunData {
    private TimeParameters timeParameters;
    private boolean storeTotalAssetFlows = true;
    public EnumSet<OL_EnergyCarriers> activeEnergyCarriers;
    public EnumSet<OL_EnergyCarriers> activeConsumptionEnergyCarriers;
    public EnumSet<OL_EnergyCarriers> activeProductionEnergyCarriers;
    public AssetsMetaData assetsMetaData;
    public ConnectionMetaData connectionMetaData;
    //// Full simulation
    public AccumulatorMap<OL_EnergyCarriers> totalBalanceAccumulators_kW =
            new AccumulatorMap(OL_EnergyCarriers.class);
    public AccumulatorMap<OL_EnergyCarriers> totalHeatFromEnergyCarrierAccumulators_kW =
            new AccumulatorMap(OL_EnergyCarriers.class);
    // exclusief warmtepomp
    public AccumulatorMap<OL_EnergyCarriers> totalConsumptionForHeatingAccumulators_kW =
            new AccumulatorMap(OL_EnergyCarriers.class);
    // exclusief warmtepomp
    public Accumulator totalEnergyCurtailedAccumulator_kW;
    public Accumulator totalPrimaryEnergyProductionHeatpumpsAccumulator_kW;
    public AccumulatorMap<OL_EnergyCarriers> dailyAverageConsumptionAccumulators_kW =
            new AccumulatorMap(OL_EnergyCarriers.class);
    public AccumulatorMap<OL_EnergyCarriers> dailyAverageProductionAccumulators_kW =
            new AccumulatorMap(OL_EnergyCarriers.class);
    public Accumulator dailyAverageFinalEnergyConsumptionAccumulator_kW;
    public Accumulator dailyAverageEnergyProductionAccumulator_kW;
    public AccumulatorMap<OL_AssetFlowCategories> assetFlowsAccumulators_kW =
            new AccumulatorMap(OL_AssetFlowCategories.class);
    public TimeSeries dailyAverageBatteriesStoredEnergy_MWh;
    // public TimeSeries dailyAverageBatteriesStateOfCharge_fr;
    //// Summer week
    public AccumulatorMap summerWeekBalanceAccumulators_kW = new AccumulatorMap(OL_EnergyCarriers.class);
    public AccumulatorMap<OL_EnergyCarriers> summerWeekHeatFromEnergyCarrierAccumulators_kW =
            new AccumulatorMap(OL_EnergyCarriers.class);
    public AccumulatorMap<OL_EnergyCarriers> summerWeekConsumptionForHeatingAccumulators_kW =
            new AccumulatorMap(OL_EnergyCarriers.class);
    public Accumulator summerWeekDeliveryCapacityAccumulator_kW;
    public Accumulator summerWeekFeedinCapacityAccumulator_kW;
    public Accumulator summerWeekFinalEnergyConsumptionAccumulator_kW;
    public Accumulator summerWeekEnergyCurtailedAccumulator_kW;
    public Accumulator summerWeekEnergyProductionAccumulator_kW;
    public Accumulator summerWeekPrimaryEnergyProductionHeatpumpsAccumulator_kW;
    public AccumulatorMap summerWeekConsumptionAccumulators_kW = new AccumulatorMap(OL_EnergyCarriers.class);
    public AccumulatorMap summerWeekProductionAccumulators_kW = new AccumulatorMap(OL_EnergyCarriers.class);
    public AccumulatorMap<OL_AssetFlowCategories> assetFlowsSummerWeekAccumulators_kW =
            new AccumulatorMap(OL_AssetFlowCategories.class);
    public TimeSeries summerWeekBatteriesStoredEnergy_MWh;
    public TimeSeries summerWeekBatteriesStateOfCharge_fr;
    //// Winter week
    public AccumulatorMap winterWeekBalanceAccumulators_kW = new AccumulatorMap(OL_EnergyCarriers.class);
    public AccumulatorMap<OL_EnergyCarriers> winterWeekHeatFromEnergyCarrierAccumulators_kW =
            new AccumulatorMap(OL_EnergyCarriers.class);
    public AccumulatorMap<OL_EnergyCarriers> winterWeekConsumptionForHeatingAccumulators_kW =
            new AccumulatorMap(OL_EnergyCarriers.class);
    public Accumulator winterWeekDeliveryCapacityAccumulator_kW;
    public Accumulator winterWeekFeedinCapacityAccumulator_kW;
    public Accumulator winterWeekFinalEnergyConsumptionAccumulator_kW;
    public Accumulator winterWeekEnergyProductionAccumulator_kW;
    public Accumulator winterWeekEnergyCurtailedAccumulator_kW;
    public Accumulator winterWeekPrimaryEnergyProductionHeatpumpsAccumulator_kW;
    public AccumulatorMap winterWeekConsumptionAccumulators_kW = new AccumulatorMap(OL_EnergyCarriers.class);
    public AccumulatorMap winterWeekProductionAccumulators_kW = new AccumulatorMap(OL_EnergyCarriers.class);
    public AccumulatorMap<OL_AssetFlowCategories> assetFlowsWinterWeekAccumulators_kW =
            new AccumulatorMap(OL_AssetFlowCategories.class);
    public TimeSeries winterWeekBatteriesStoredEnergy_MWh;
    public TimeSeries winterWeekBatteriesStateOfCharge_fr;
    //// Daytime / Nighttime
    public AccumulatorMap daytimeExportsAccumulators_kW = new AccumulatorMap(OL_EnergyCarriers.class);
    public AccumulatorMap daytimeImportsAccumulators_kW = new AccumulatorMap(OL_EnergyCarriers.class);
    public AccumulatorMap<OL_EnergyCarriers> daytimeHeatFromEnergyCarrierAccumulators_kW =
            new AccumulatorMap(OL_EnergyCarriers.class);
    public AccumulatorMap<OL_EnergyCarriers> daytimeConsumptionForHeatingAccumulators_kW =
            new AccumulatorMap(OL_EnergyCarriers.class);
    public Accumulator daytimeFinalEnergyConsumptionAccumulator_kW;
    public Accumulator daytimeEnergyProductionAccumulator_kW;
    public Accumulator daytimeElectricityConsumptionAccumulator_kW;
    public Accumulator daytimeElectricityProductionAccumulator_kW;
    public Accumulator daytimePrimaryEnergyProductionHeatpumpsAccumulator_kW;
    public AccumulatorMap<OL_AssetFlowCategories> assetFlowsDaytimeAccumulators_kW =
            new AccumulatorMap(OL_AssetFlowCategories.class);
    // Weekend/day
    public AccumulatorMap weekendExportsAccumulators_kW = new AccumulatorMap(OL_EnergyCarriers.class);
    public AccumulatorMap weekendImportsAccumulators_kW = new AccumulatorMap(OL_EnergyCarriers.class);
    public AccumulatorMap<OL_EnergyCarriers> weekendHeatFromEnergyCarrierAccumulators_kW =
            new AccumulatorMap(OL_EnergyCarriers.class);
    public AccumulatorMap<OL_EnergyCarriers> weekendConsumptionForHeatingAccumulators_kW =
            new AccumulatorMap(OL_EnergyCarriers.class);
    public Accumulator weekendElectricityConsumptionAccumulator_kW;
    public Accumulator weekendElectricityProductionAccumulator_kW;
    public Accumulator weekendFinalEnergyConsumptionAccumulator_kW;
    public Accumulator weekendEnergyProductionAccumulator_kW;
    public Accumulator weekendPrimaryEnergyProductionHeatpumpsAccumulator_kW;
    public AccumulatorMap<OL_AssetFlowCategories> assetFlowsWeekendAccumulators_kW =
            new AccumulatorMap(OL_AssetFlowCategories.class);

    /**
     * Default constructor
     */
    public RapidRunData(TimeParameters timeParameters, boolean storeTotalAssetFlows) {
        // TODO: Remove parentAgent as an argument and find a way to determine storeAssetFlows in
        // another way (before the constructor is called?)
        this.timeParameters = timeParameters;
        /*
    if (parentAgent instanceof GridConnection) {
    	if (((GridConnection)parentAgent).owner == null) {
    		storeTotalAssetFlows = false;
    	} else {
    		if (!((GridConnection)parentAgent).owner.detailedCompany && !((GridConnection)parentAgent).hasQuarterHourlyValues) {
    			storeTotalAssetFlows = false;
    		}
    	}
    }
    */
        this.storeTotalAssetFlows = storeTotalAssetFlows;
    }

    public boolean setStoreTotalAssetFlows(boolean storeTotalAssetFlows) {
        this.storeTotalAssetFlows = storeTotalAssetFlows;
        return // Check if it has succeeded (Always for now!)
        this.storeTotalAssetFlows == storeTotalAssetFlows;
    }

    public boolean getStoreTotalAssetFlows() {
        return this.storeTotalAssetFlows;
    }

    /**
     * Hands these results to another agent, such as the same connection in a model that replaces this one. The
     * results themselves stay as they are; they just no longer keep their previous agent in memory.
     */
    public void setParentAgent(Agent parentAgent) {
        if (this.assetsMetaData != null) {
            this.assetsMetaData.parentAgent = parentAgent;
        }
        if (this.connectionMetaData != null) {
            this.connectionMetaData.setParentAgent(parentAgent);
        }
    }

    public void initializeAccumulators(
            EnumSet<OL_EnergyCarriers> activeEnergyCarriers,
            EnumSet<OL_EnergyCarriers> activeConsumptionEnergyCarriers,
            EnumSet<OL_EnergyCarriers> activeProductionEnergyCarriers,
            EnumSet<OL_AssetFlowCategories> activeAssetFlows
    ) {
        // This is quite a large function so (for readability) we define
        double timeStep_h = this.timeParameters.getTimeStep_h();
        double simulationDuration_h = this.timeParameters.getRunDuration_h();

        this.activeEnergyCarriers = EnumSet.copyOf(activeEnergyCarriers);
        this.activeConsumptionEnergyCarriers = EnumSet.copyOf(activeConsumptionEnergyCarriers);
        this.activeProductionEnergyCarriers = EnumSet.copyOf(activeProductionEnergyCarriers);
        this.assetsMetaData.activeAssetFlows = EnumSet.copyOf(activeAssetFlows);
        // ========== TOTAL ACCUMULATORS ==========//
        totalBalanceAccumulators_kW.createEmptyAccumulators(this.activeEnergyCarriers, true, 24.0, simulationDuration_h);
        totalBalanceAccumulators_kW.put(
                OL_EnergyCarriers.ELECTRICITY,
                new Accumulator(true, timeStep_h, simulationDuration_h)
        );
        totalHeatFromEnergyCarrierAccumulators_kW.createEmptyAccumulators(
                this.activeEnergyCarriers,
                false,
                timeStep_h,
                simulationDuration_h
        );
        totalConsumptionForHeatingAccumulators_kW.createEmptyAccumulators(
                this.activeEnergyCarriers,
                false,
                timeStep_h,
                simulationDuration_h
        );

        dailyAverageConsumptionAccumulators_kW.createEmptyAccumulators(
                this.activeConsumptionEnergyCarriers,
                true,
                24.0,
                simulationDuration_h
        );
        dailyAverageProductionAccumulators_kW.createEmptyAccumulators(
                this.activeProductionEnergyCarriers,
                true,
                24.0,
                simulationDuration_h
        );

        dailyAverageEnergyProductionAccumulator_kW = new Accumulator(true, 24.0, simulationDuration_h);
        dailyAverageFinalEnergyConsumptionAccumulator_kW = new Accumulator(true, 24.0, simulationDuration_h);

        totalEnergyCurtailedAccumulator_kW = new Accumulator(true, 24.0, simulationDuration_h);
        totalPrimaryEnergyProductionHeatpumpsAccumulator_kW = new Accumulator(true, 24.0, simulationDuration_h);
        // ========== ASSET FLOWS ==========//
        if (storeTotalAssetFlows) {
            assetFlowsAccumulators_kW.createEmptyAccumulators(activeAssetFlows, true, timeStep_h, simulationDuration_h);
            if (this.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.batteriesChargingPower_kW)) {
                dailyAverageBatteriesStoredEnergy_MWh = new TimeSeries(timeStep_h, simulationDuration_h);
            }
            /*else {
        	dailyAverageBatteriesStoredEnergy_MWh = new TimeSeries(24, simulationDuration_h);
        }*/
        } else {
            assetFlowsAccumulators_kW.createEmptyAccumulators(activeAssetFlows, true, 24.0, simulationDuration_h);
            if (this.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.batteriesChargingPower_kW)) {
                dailyAverageBatteriesStoredEnergy_MWh = new TimeSeries(24, simulationDuration_h);
            }
            /*else {
        	dailyAverageBatteriesStoredEnergy_MWh = new TimeSeries(24, simulationDuration_h);
        }*/
        }
        // ========== SUMMER WEEK ACCUMULATORS ==========//
        summerWeekBalanceAccumulators_kW.createEmptyAccumulators(this.activeEnergyCarriers, true, timeStep_h, 168.0);
        summerWeekConsumptionAccumulators_kW.createEmptyAccumulators(
                this.activeConsumptionEnergyCarriers,
                true,
                timeStep_h,
                168.0
        );
        summerWeekProductionAccumulators_kW.createEmptyAccumulators(
                this.activeProductionEnergyCarriers,
                true,
                timeStep_h,
                168.0
        );

        summerWeekHeatFromEnergyCarrierAccumulators_kW.createEmptyAccumulators(
                this.activeEnergyCarriers,
                false,
                timeStep_h,
                simulationDuration_h
        );
        summerWeekConsumptionForHeatingAccumulators_kW.createEmptyAccumulators(
                this.activeEnergyCarriers,
                false,
                timeStep_h,
                simulationDuration_h
        );

        summerWeekEnergyProductionAccumulator_kW = new Accumulator(true, timeStep_h, 168.0);
        summerWeekFinalEnergyConsumptionAccumulator_kW = new Accumulator(true, timeStep_h, 168.0);

        summerWeekEnergyCurtailedAccumulator_kW = new Accumulator(true, timeStep_h, 168.0);
        summerWeekPrimaryEnergyProductionHeatpumpsAccumulator_kW = new Accumulator(true, timeStep_h, 168.0);

        summerWeekFeedinCapacityAccumulator_kW = new Accumulator(true, timeStep_h, 168.0);
        summerWeekDeliveryCapacityAccumulator_kW = new Accumulator(true, timeStep_h, 168.0);

        assetFlowsSummerWeekAccumulators_kW.createEmptyAccumulators(
                this.assetsMetaData.activeAssetFlows,
                true,
                timeStep_h,
                7 * 24
        );
        summerWeekBatteriesStoredEnergy_MWh = new TimeSeries(timeStep_h, 168.0);
        summerWeekBatteriesStateOfCharge_fr = new TimeSeries(timeStep_h, 168.0);
        // ========== WINTER WEEK ACCUMULATORS ==========//
        winterWeekBalanceAccumulators_kW.createEmptyAccumulators(this.activeEnergyCarriers, true, timeStep_h, 168.0);
        winterWeekConsumptionAccumulators_kW.createEmptyAccumulators(
                this.activeConsumptionEnergyCarriers,
                true,
                timeStep_h,
                168.0
        );
        winterWeekProductionAccumulators_kW.createEmptyAccumulators(
                this.activeProductionEnergyCarriers,
                true,
                timeStep_h,
                168.0
        );

        winterWeekHeatFromEnergyCarrierAccumulators_kW.createEmptyAccumulators(
                this.activeEnergyCarriers,
                false,
                timeStep_h,
                simulationDuration_h
        );
        winterWeekConsumptionForHeatingAccumulators_kW.createEmptyAccumulators(
                this.activeEnergyCarriers,
                false,
                timeStep_h,
                simulationDuration_h
        );

        winterWeekEnergyProductionAccumulator_kW = new Accumulator(true, timeStep_h, 168.0);
        winterWeekFinalEnergyConsumptionAccumulator_kW = new Accumulator(true, timeStep_h, 168.0);

        winterWeekEnergyCurtailedAccumulator_kW = new Accumulator(true, timeStep_h, 168.0);
        winterWeekPrimaryEnergyProductionHeatpumpsAccumulator_kW = new Accumulator(true, timeStep_h, 168.0);

        winterWeekFeedinCapacityAccumulator_kW = new Accumulator(true, timeStep_h, 168.0);
        winterWeekDeliveryCapacityAccumulator_kW = new Accumulator(true, timeStep_h, 168.0);

        assetFlowsWinterWeekAccumulators_kW.createEmptyAccumulators(
                this.assetsMetaData.activeAssetFlows,
                true,
                timeStep_h,
                7 * 24
        );
        winterWeekBatteriesStoredEnergy_MWh = new TimeSeries(timeStep_h, 168.0);
        winterWeekBatteriesStateOfCharge_fr = new TimeSeries(timeStep_h, 168.0);
        // ========== DAYTIME ACCUMULATORS ==========//
        daytimeImportsAccumulators_kW.createEmptyAccumulators(
                this.activeConsumptionEnergyCarriers,
                false,
                timeStep_h,
                0.5 * (simulationDuration_h)
        );
        daytimeExportsAccumulators_kW.createEmptyAccumulators(
                this.activeProductionEnergyCarriers,
                false,
                timeStep_h,
                0.5 * (simulationDuration_h)
        );

        daytimeHeatFromEnergyCarrierAccumulators_kW.createEmptyAccumulators(
                this.activeEnergyCarriers,
                false,
                timeStep_h,
                simulationDuration_h
        );
        daytimeConsumptionForHeatingAccumulators_kW.createEmptyAccumulators(
                this.activeEnergyCarriers,
                false,
                timeStep_h,
                simulationDuration_h
        );

        daytimeEnergyProductionAccumulator_kW = new Accumulator(false, timeStep_h, 0.5 * (simulationDuration_h));
        daytimeFinalEnergyConsumptionAccumulator_kW = new Accumulator(false, timeStep_h, 0.5 * (simulationDuration_h));
        // daytimeEnergyCurtailedAccumulator_kW = new Accumulator(false, timeStep_h, simulationDuration_h);
        daytimeElectricityProductionAccumulator_kW = new Accumulator(false, timeStep_h, 0.5 * (simulationDuration_h));
        daytimeElectricityConsumptionAccumulator_kW = new Accumulator(false, timeStep_h, 0.5 * (simulationDuration_h));

        daytimePrimaryEnergyProductionHeatpumpsAccumulator_kW = new Accumulator(false, timeStep_h, 0.5 * (simulationDuration_h));

        assetFlowsDaytimeAccumulators_kW.createEmptyAccumulators(
                this.assetsMetaData.activeAssetFlows,
                false,
                timeStep_h,
                0.5 * (simulationDuration_h)
        );
        // ========== WEEKEND ACCUMULATORS ==========//
        weekendImportsAccumulators_kW.createEmptyAccumulators(
                this.activeConsumptionEnergyCarriers,
                false,
                timeStep_h,
                2.0 / 7 * (simulationDuration_h) + 48
        );
        weekendExportsAccumulators_kW.createEmptyAccumulators(
                this.activeProductionEnergyCarriers,
                false,
                timeStep_h,
                2.0 / 7 * (simulationDuration_h) + 48
        );

        weekendHeatFromEnergyCarrierAccumulators_kW.createEmptyAccumulators(
                this.activeEnergyCarriers,
                false,
                timeStep_h,
                simulationDuration_h
        );
        weekendConsumptionForHeatingAccumulators_kW.createEmptyAccumulators(
                this.activeEnergyCarriers,
                false,
                timeStep_h,
                simulationDuration_h
        );

        weekendEnergyProductionAccumulator_kW = new Accumulator(false, timeStep_h, 2.0 / 7 * (simulationDuration_h) + 48);
        weekendFinalEnergyConsumptionAccumulator_kW = new Accumulator(false, timeStep_h, 2.0 / 7 * (simulationDuration_h) + 48);
        // weekendEnergyCurtailedAccumulator_kW = new Accumulator(false, timeStep_h, simulationDuration_h);
        weekendElectricityProductionAccumulator_kW = new Accumulator(false, timeStep_h, 2.0 / 7 * (simulationDuration_h) + 48);
        weekendElectricityConsumptionAccumulator_kW = new Accumulator(false, timeStep_h, 2.0 / 7 * (simulationDuration_h) + 48);

        weekendPrimaryEnergyProductionHeatpumpsAccumulator_kW = new Accumulator(
                false,
                timeStep_h,
                2.0 / 7 * (simulationDuration_h) + 48
        );

        assetFlowsWeekendAccumulators_kW.createEmptyAccumulators(
                this.assetsMetaData.activeAssetFlows,
                false,
                timeStep_h,
                2.0 / 7 * (simulationDuration_h) + 48
        );
    }

    public void resetAccumulators(
            EnumSet<OL_EnergyCarriers> activeEnergyCarriers,
            EnumSet<OL_EnergyCarriers> activeConsumptionEnergyCarriers,
            EnumSet<OL_EnergyCarriers> activeProductionEnergyCarriers
    ) {
        // For readability we define
        double timeStep_h = this.timeParameters.getTimeStep_h();
        double simulationDuration_h = this.timeParameters.getRunDuration_h();

        this.activeEnergyCarriers = EnumSet.copyOf(activeEnergyCarriers);
        this.activeConsumptionEnergyCarriers = EnumSet.copyOf(activeConsumptionEnergyCarriers);
        this.activeProductionEnergyCarriers = EnumSet.copyOf(activeProductionEnergyCarriers);
        // Total simulation
        totalBalanceAccumulators_kW.createEmptyAccumulators(this.activeEnergyCarriers, true, 24.0, simulationDuration_h);
        totalBalanceAccumulators_kW.put(
                OL_EnergyCarriers.ELECTRICITY,
                new Accumulator(true, timeStep_h, simulationDuration_h)
        );
        dailyAverageConsumptionAccumulators_kW.createEmptyAccumulators(
                this.activeConsumptionEnergyCarriers,
                true,
                24.0,
                simulationDuration_h
        );
        dailyAverageProductionAccumulators_kW.createEmptyAccumulators(
                this.activeProductionEnergyCarriers,
                true,
                24.0,
                simulationDuration_h
        );

        totalHeatFromEnergyCarrierAccumulators_kW.createEmptyAccumulators(
                this.activeEnergyCarriers,
                false,
                timeStep_h,
                simulationDuration_h
        );
        totalConsumptionForHeatingAccumulators_kW.createEmptyAccumulators(
                this.activeEnergyCarriers,
                false,
                timeStep_h,
                simulationDuration_h
        );

        dailyAverageEnergyProductionAccumulator_kW.reset();
        dailyAverageFinalEnergyConsumptionAccumulator_kW.reset();

        totalEnergyCurtailedAccumulator_kW.reset();
        totalPrimaryEnergyProductionHeatpumpsAccumulator_kW.reset();

        if (storeTotalAssetFlows) {
            assetFlowsAccumulators_kW.createEmptyAccumulators(
                    this.assetsMetaData.activeAssetFlows,
                    true,
                    timeStep_h,
                    simulationDuration_h
            );
            if (this.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.batteriesChargingPower_kW)) {
                dailyAverageBatteriesStoredEnergy_MWh = new TimeSeries(timeStep_h, simulationDuration_h);
            }
        } else {
            assetFlowsAccumulators_kW.createEmptyAccumulators(
                    this.assetsMetaData.activeAssetFlows,
                    true,
                    24.0,
                    simulationDuration_h
            );
            if (this.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.batteriesChargingPower_kW)) {
                dailyAverageBatteriesStoredEnergy_MWh = new TimeSeries(24, simulationDuration_h);
            }
        }
        // dailyAverageBatteriesStoredEnergy_MWh.reset();
        // Summerweek
        summerWeekBalanceAccumulators_kW.createEmptyAccumulators(this.activeEnergyCarriers, true, timeStep_h, 24 * 7);
        summerWeekConsumptionAccumulators_kW.createEmptyAccumulators(
                this.activeConsumptionEnergyCarriers,
                true,
                timeStep_h,
                24 * 7
        );
        summerWeekProductionAccumulators_kW.createEmptyAccumulators(
                this.activeProductionEnergyCarriers,
                true,
                timeStep_h,
                24 * 7
        );

        summerWeekHeatFromEnergyCarrierAccumulators_kW.createEmptyAccumulators(
                this.activeEnergyCarriers,
                false,
                timeStep_h,
                simulationDuration_h
        );
        summerWeekConsumptionForHeatingAccumulators_kW.createEmptyAccumulators(
                this.activeEnergyCarriers,
                false,
                timeStep_h,
                simulationDuration_h
        );

        summerWeekEnergyProductionAccumulator_kW.reset();
        summerWeekFinalEnergyConsumptionAccumulator_kW.reset();

        summerWeekEnergyCurtailedAccumulator_kW.reset();
        summerWeekPrimaryEnergyProductionHeatpumpsAccumulator_kW.reset();

        summerWeekFeedinCapacityAccumulator_kW.reset();
        summerWeekDeliveryCapacityAccumulator_kW.reset();

        assetFlowsSummerWeekAccumulators_kW.createEmptyAccumulators(
                this.assetsMetaData.activeAssetFlows,
                true,
                timeStep_h,
                24 * 7
        );
        summerWeekBatteriesStoredEnergy_MWh.reset();
        summerWeekBatteriesStateOfCharge_fr.reset();
        // Winterweek
        winterWeekBalanceAccumulators_kW.createEmptyAccumulators(activeEnergyCarriers, true, timeStep_h, 24 * 7);
        winterWeekConsumptionAccumulators_kW.createEmptyAccumulators(
                this.activeConsumptionEnergyCarriers,
                true,
                timeStep_h,
                24 * 7
        );
        winterWeekProductionAccumulators_kW.createEmptyAccumulators(
                this.activeProductionEnergyCarriers,
                true,
                timeStep_h,
                24 * 7
        );

        winterWeekHeatFromEnergyCarrierAccumulators_kW.createEmptyAccumulators(
                this.activeEnergyCarriers,
                false,
                timeStep_h,
                simulationDuration_h
        );
        winterWeekConsumptionForHeatingAccumulators_kW.createEmptyAccumulators(
                this.activeEnergyCarriers,
                false,
                timeStep_h,
                simulationDuration_h
        );

        winterWeekEnergyProductionAccumulator_kW.reset();
        winterWeekFinalEnergyConsumptionAccumulator_kW.reset();

        winterWeekEnergyCurtailedAccumulator_kW.reset();
        winterWeekPrimaryEnergyProductionHeatpumpsAccumulator_kW.reset();

        winterWeekFeedinCapacityAccumulator_kW.reset();
        winterWeekDeliveryCapacityAccumulator_kW.reset();
        assetFlowsWinterWeekAccumulators_kW.createEmptyAccumulators(
                this.assetsMetaData.activeAssetFlows,
                true,
                timeStep_h,
                24 * 7
        );

        winterWeekBatteriesStoredEnergy_MWh.reset();
        winterWeekBatteriesStateOfCharge_fr.reset();
        // Daytime
        daytimeImportsAccumulators_kW.createEmptyAccumulators(
                this.activeConsumptionEnergyCarriers,
                false,
                timeStep_h,
                0.5 * (simulationDuration_h)
        );
        daytimeExportsAccumulators_kW.createEmptyAccumulators(
                this.activeProductionEnergyCarriers,
                false,
                timeStep_h,
                0.5 * (simulationDuration_h)
        );

        daytimeHeatFromEnergyCarrierAccumulators_kW.createEmptyAccumulators(
                this.activeEnergyCarriers,
                false,
                timeStep_h,
                simulationDuration_h
        );
        daytimeConsumptionForHeatingAccumulators_kW.createEmptyAccumulators(
                this.activeEnergyCarriers,
                false,
                timeStep_h,
                simulationDuration_h
        );

        daytimeElectricityProductionAccumulator_kW.reset();
        daytimeElectricityConsumptionAccumulator_kW.reset();
        daytimeEnergyProductionAccumulator_kW.reset();
        daytimeFinalEnergyConsumptionAccumulator_kW.reset();

        daytimePrimaryEnergyProductionHeatpumpsAccumulator_kW.reset();

        assetFlowsDaytimeAccumulators_kW.createEmptyAccumulators(
                this.assetsMetaData.activeAssetFlows,
                false,
                timeStep_h,
                0.5 * (simulationDuration_h)
        );
        // Weekend
        weekendImportsAccumulators_kW.createEmptyAccumulators(
                this.activeConsumptionEnergyCarriers,
                false,
                timeStep_h,
                2.0 / 7 * (simulationDuration_h) + 48
        );
        weekendExportsAccumulators_kW.createEmptyAccumulators(
                this.activeProductionEnergyCarriers,
                false,
                timeStep_h,
                2.0 / 7 * (simulationDuration_h) + 48
        );

        weekendHeatFromEnergyCarrierAccumulators_kW.createEmptyAccumulators(
                this.activeEnergyCarriers,
                false,
                timeStep_h,
                simulationDuration_h
        );
        weekendConsumptionForHeatingAccumulators_kW.createEmptyAccumulators(
                this.activeEnergyCarriers,
                false,
                timeStep_h,
                simulationDuration_h
        );

        weekendElectricityProductionAccumulator_kW.reset();
        weekendElectricityConsumptionAccumulator_kW.reset();
        weekendEnergyProductionAccumulator_kW.reset();
        weekendFinalEnergyConsumptionAccumulator_kW.reset();

        weekendPrimaryEnergyProductionHeatpumpsAccumulator_kW.reset();

        assetFlowsWeekendAccumulators_kW.createEmptyAccumulators(
                this.assetsMetaData.activeAssetFlows,
                false,
                timeStep_h,
                2.0 / 7 * (simulationDuration_h) + 48
        );
    }

    public RapidRunData getClone() {
        RapidRunData clone = new RapidRunData(this.timeParameters, this.storeTotalAssetFlows);

        clone.activeEnergyCarriers = this.activeEnergyCarriers.clone();
        clone.activeConsumptionEnergyCarriers = this.activeConsumptionEnergyCarriers.clone();
        clone.activeProductionEnergyCarriers = this.activeProductionEnergyCarriers.clone();
        //// Full simulation
        clone.totalBalanceAccumulators_kW = this.totalBalanceAccumulators_kW.getClone();
        clone.totalHeatFromEnergyCarrierAccumulators_kW = this.totalHeatFromEnergyCarrierAccumulators_kW.getClone();
        clone.totalConsumptionForHeatingAccumulators_kW = this.totalConsumptionForHeatingAccumulators_kW.getClone();
        clone.totalEnergyCurtailedAccumulator_kW = this.totalEnergyCurtailedAccumulator_kW.getClone();
        clone.totalPrimaryEnergyProductionHeatpumpsAccumulator_kW = this.totalPrimaryEnergyProductionHeatpumpsAccumulator_kW.getClone();
        clone.dailyAverageConsumptionAccumulators_kW = this.dailyAverageConsumptionAccumulators_kW.getClone();
        clone.dailyAverageProductionAccumulators_kW = this.dailyAverageProductionAccumulators_kW.getClone();
        clone.dailyAverageFinalEnergyConsumptionAccumulator_kW = this.dailyAverageFinalEnergyConsumptionAccumulator_kW.getClone();
        clone.dailyAverageEnergyProductionAccumulator_kW = this.dailyAverageEnergyProductionAccumulator_kW.getClone();

        clone.assetFlowsAccumulators_kW = this.assetFlowsAccumulators_kW.getClone();
        if (this.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.batteriesChargingPower_kW)) {
            clone.dailyAverageBatteriesStoredEnergy_MWh = this.dailyAverageBatteriesStoredEnergy_MWh.getClone();
        }
        // clone.dailyAverageBatteriesStateOfCharge_fr=this.dailyAverageBatteriesStateOfCharge_fr.getClone();
        //// Summer week
        clone.summerWeekBalanceAccumulators_kW = this.summerWeekBalanceAccumulators_kW.getClone();
        clone.summerWeekHeatFromEnergyCarrierAccumulators_kW = this.summerWeekHeatFromEnergyCarrierAccumulators_kW.getClone();
        clone.summerWeekConsumptionForHeatingAccumulators_kW = this.summerWeekConsumptionForHeatingAccumulators_kW.getClone();
        clone.summerWeekDeliveryCapacityAccumulator_kW = this.summerWeekDeliveryCapacityAccumulator_kW.getClone();
        clone.summerWeekFeedinCapacityAccumulator_kW = this.summerWeekFeedinCapacityAccumulator_kW.getClone();
        clone.summerWeekFinalEnergyConsumptionAccumulator_kW = this.summerWeekFinalEnergyConsumptionAccumulator_kW.getClone();
        clone.summerWeekEnergyCurtailedAccumulator_kW = this.summerWeekEnergyCurtailedAccumulator_kW.getClone();
        clone.summerWeekEnergyProductionAccumulator_kW = this.summerWeekEnergyProductionAccumulator_kW.getClone();
        clone.summerWeekConsumptionAccumulators_kW = this.summerWeekConsumptionAccumulators_kW.getClone();
        clone.summerWeekProductionAccumulators_kW = this.summerWeekProductionAccumulators_kW.getClone();

        clone.assetFlowsSummerWeekAccumulators_kW = this.assetFlowsSummerWeekAccumulators_kW.getClone();
        clone.summerWeekPrimaryEnergyProductionHeatpumpsAccumulator_kW = this.summerWeekPrimaryEnergyProductionHeatpumpsAccumulator_kW.getClone();
        clone.summerWeekBatteriesStoredEnergy_MWh = this.summerWeekBatteriesStoredEnergy_MWh.getClone();
        clone.summerWeekBatteriesStateOfCharge_fr = this.summerWeekBatteriesStateOfCharge_fr.getClone();
        //// Winter week
        clone.winterWeekBalanceAccumulators_kW = this.winterWeekBalanceAccumulators_kW.getClone();
        clone.winterWeekHeatFromEnergyCarrierAccumulators_kW = this.winterWeekHeatFromEnergyCarrierAccumulators_kW.getClone();
        clone.winterWeekConsumptionForHeatingAccumulators_kW = this.winterWeekConsumptionForHeatingAccumulators_kW.getClone();
        clone.winterWeekDeliveryCapacityAccumulator_kW = this.winterWeekDeliveryCapacityAccumulator_kW.getClone();
        clone.winterWeekFeedinCapacityAccumulator_kW = this.winterWeekFeedinCapacityAccumulator_kW.getClone();
        clone.winterWeekFinalEnergyConsumptionAccumulator_kW = this.winterWeekFinalEnergyConsumptionAccumulator_kW.getClone();
        clone.winterWeekEnergyProductionAccumulator_kW = this.winterWeekEnergyProductionAccumulator_kW.getClone();
        clone.winterWeekEnergyCurtailedAccumulator_kW = this.winterWeekEnergyCurtailedAccumulator_kW.getClone();
        clone.winterWeekConsumptionAccumulators_kW = this.winterWeekConsumptionAccumulators_kW.getClone();
        clone.winterWeekProductionAccumulators_kW = this.winterWeekProductionAccumulators_kW.getClone();

        clone.assetFlowsWinterWeekAccumulators_kW = this.assetFlowsWinterWeekAccumulators_kW.getClone();
        clone.winterWeekPrimaryEnergyProductionHeatpumpsAccumulator_kW = this.winterWeekPrimaryEnergyProductionHeatpumpsAccumulator_kW.getClone();
        clone.winterWeekBatteriesStoredEnergy_MWh = this.winterWeekBatteriesStoredEnergy_MWh.getClone();
        clone.winterWeekBatteriesStateOfCharge_fr = this.winterWeekBatteriesStateOfCharge_fr.getClone();
        //// Daytime / Nighttime
        clone.daytimeExportsAccumulators_kW = daytimeExportsAccumulators_kW.getClone();
        clone.daytimeImportsAccumulators_kW = daytimeImportsAccumulators_kW.getClone();
        clone.daytimeHeatFromEnergyCarrierAccumulators_kW = this.daytimeHeatFromEnergyCarrierAccumulators_kW.getClone();
        clone.daytimeConsumptionForHeatingAccumulators_kW = this.daytimeConsumptionForHeatingAccumulators_kW.getClone();
        clone.daytimeFinalEnergyConsumptionAccumulator_kW = daytimeFinalEnergyConsumptionAccumulator_kW.getClone();
        clone.daytimeEnergyProductionAccumulator_kW = daytimeEnergyProductionAccumulator_kW.getClone();
        clone.daytimeElectricityConsumptionAccumulator_kW = daytimeElectricityConsumptionAccumulator_kW.getClone();
        clone.daytimeElectricityProductionAccumulator_kW = daytimeElectricityProductionAccumulator_kW.getClone();
        clone.daytimePrimaryEnergyProductionHeatpumpsAccumulator_kW = daytimePrimaryEnergyProductionHeatpumpsAccumulator_kW.getClone();
        clone.assetFlowsDaytimeAccumulators_kW = assetFlowsDaytimeAccumulators_kW.getClone();
        // Weekend/day
        clone.weekendHeatFromEnergyCarrierAccumulators_kW = this.weekendHeatFromEnergyCarrierAccumulators_kW.getClone();
        clone.weekendConsumptionForHeatingAccumulators_kW = this.weekendConsumptionForHeatingAccumulators_kW.getClone();
        clone.weekendElectricityConsumptionAccumulator_kW = this.weekendElectricityConsumptionAccumulator_kW.getClone();
        clone.weekendElectricityProductionAccumulator_kW = this.weekendElectricityProductionAccumulator_kW.getClone();
        clone.weekendFinalEnergyConsumptionAccumulator_kW = this.weekendFinalEnergyConsumptionAccumulator_kW.getClone();
        clone.weekendEnergyProductionAccumulator_kW = this.weekendEnergyProductionAccumulator_kW.getClone();
        clone.weekendExportsAccumulators_kW = this.weekendExportsAccumulators_kW.getClone();
        clone.weekendImportsAccumulators_kW = this.weekendImportsAccumulators_kW.getClone();
        clone.weekendPrimaryEnergyProductionHeatpumpsAccumulator_kW = weekendPrimaryEnergyProductionHeatpumpsAccumulator_kW.getClone();
        clone.assetFlowsWeekendAccumulators_kW = assetFlowsWeekendAccumulators_kW.getClone();

        clone.assetsMetaData = this.assetsMetaData.getClone();
        clone.connectionMetaData = this.connectionMetaData.getClone();
        return clone;
    }

    public void addTimeStep(
            FlowsMap currentBalanceFlowsMap_kW,
            FlowsMap currentConsumptionFlowsMap_kW,
            FlowsMap currentProductionFlowsMap_kW,
            FlowsMap heatFromEnergyCarrierFlowsMap_kW,
            FlowsMap consumptionForHeatingFlowsMap_kW,
            ValueMap currentAssetFlowsMap_kW,
            double currentPrimaryEnergyProduction_kW,
            double currentFinalEnergyConsumption_kW,
            double currentPrimaryEnergyProductionHeatpumps_kW,
            double currentEnergyCurtailed_kW,
            double currentStoredEnergyBatteries_kWh,
            TimeVariables timeVariables
    ) {
        // EnergyCarrier import/exports
        for (OL_EnergyCarriers energyCarrier : activeEnergyCarriers) {
            this.totalBalanceAccumulators_kW.get(energyCarrier).addStep(currentBalanceFlowsMap_kW.get(energyCarrier));
            this.totalHeatFromEnergyCarrierAccumulators_kW.get(energyCarrier).addStep(heatFromEnergyCarrierFlowsMap_kW.get(energyCarrier));
            this.totalConsumptionForHeatingAccumulators_kW.get(energyCarrier).addStep(consumptionForHeatingFlowsMap_kW.get(energyCarrier));
        }
        // AssetFlows
        for (OL_AssetFlowCategories assetFlowCategory : assetsMetaData.activeAssetFlows) {
            this.assetFlowsAccumulators_kW.get(assetFlowCategory).addStep(currentAssetFlowsMap_kW.get(assetFlowCategory));
        }
        // Daytime totals. Use overal-total minus daytime total to get nighttime totals.
        if (timeVariables.isDaytime()) {
            for (OL_EnergyCarriers energyCarrier : activeEnergyCarriers) {
                double currentBalance_kW = currentBalanceFlowsMap_kW.get(energyCarrier);
                if (activeConsumptionEnergyCarriers.contains(energyCarrier)) {
                    daytimeImportsAccumulators_kW.get(energyCarrier).addStep(max(0, currentBalance_kW));
                }
                if (activeProductionEnergyCarriers.contains(energyCarrier)) {
                    daytimeExportsAccumulators_kW.get(energyCarrier).addStep(max(0, -currentBalance_kW));
                }
                this.daytimeHeatFromEnergyCarrierAccumulators_kW.get(energyCarrier).addStep(heatFromEnergyCarrierFlowsMap_kW.get(energyCarrier));
                this.daytimeConsumptionForHeatingAccumulators_kW.get(energyCarrier).addStep(consumptionForHeatingFlowsMap_kW.get(energyCarrier));
            }

            daytimeElectricityProductionAccumulator_kW.addStep(currentProductionFlowsMap_kW.get(OL_EnergyCarriers.ELECTRICITY));
            daytimeElectricityConsumptionAccumulator_kW.addStep(currentConsumptionFlowsMap_kW.get(
                    OL_EnergyCarriers.ELECTRICITY
            ));
            daytimeEnergyProductionAccumulator_kW.addStep(currentPrimaryEnergyProduction_kW);
            daytimeFinalEnergyConsumptionAccumulator_kW.addStep(currentFinalEnergyConsumption_kW);
            daytimePrimaryEnergyProductionHeatpumpsAccumulator_kW.addStep(currentPrimaryEnergyProductionHeatpumps_kW);

            for (OL_AssetFlowCategories assetFlowCategory : assetsMetaData.activeAssetFlows) {
                this.assetFlowsDaytimeAccumulators_kW.get(assetFlowCategory).addStep(currentAssetFlowsMap_kW.get(assetFlowCategory));
            }
        }
        // Weekend totals. Use overal-totals minus weekend totals to get weekday totals.
        if (!timeVariables.isWeekday()) {
            //
            for (OL_EnergyCarriers energyCarrier : activeEnergyCarriers) {
                double currentBalance_kW = currentBalanceFlowsMap_kW.get(energyCarrier);
                if (activeConsumptionEnergyCarriers.contains(energyCarrier)) {
                    weekendImportsAccumulators_kW.get(energyCarrier).addStep(max(0, currentBalance_kW));
                }
                if (activeProductionEnergyCarriers.contains(energyCarrier)) {
                    weekendExportsAccumulators_kW.get(energyCarrier).addStep(max(0, -currentBalance_kW));
                }
                this.weekendHeatFromEnergyCarrierAccumulators_kW.get(energyCarrier).addStep(heatFromEnergyCarrierFlowsMap_kW.get(energyCarrier));
                this.weekendConsumptionForHeatingAccumulators_kW.get(energyCarrier).addStep(consumptionForHeatingFlowsMap_kW.get(energyCarrier));
            }

            weekendElectricityProductionAccumulator_kW.addStep(currentProductionFlowsMap_kW.get(OL_EnergyCarriers.ELECTRICITY));
            weekendElectricityConsumptionAccumulator_kW.addStep(currentConsumptionFlowsMap_kW.get(
                    OL_EnergyCarriers.ELECTRICITY
            ));
            weekendEnergyProductionAccumulator_kW.addStep(currentPrimaryEnergyProduction_kW);
            weekendFinalEnergyConsumptionAccumulator_kW.addStep(currentFinalEnergyConsumption_kW);
            weekendPrimaryEnergyProductionHeatpumpsAccumulator_kW.addStep(currentPrimaryEnergyProductionHeatpumps_kW);

            for (OL_AssetFlowCategories assetFlowCategory : assetsMetaData.activeAssetFlows) {
                this.assetFlowsWeekendAccumulators_kW.get(assetFlowCategory).addStep(currentAssetFlowsMap_kW.get(assetFlowCategory));
            }
        }
        // ========== SUMMER WEEK ==========//
        if (timeVariables.isSummerWeek()) {
            for (OL_EnergyCarriers energyCarrier : activeEnergyCarriers) {
                summerWeekBalanceAccumulators_kW.get(energyCarrier).addStep(currentBalanceFlowsMap_kW.get(energyCarrier));
            }
            for (OL_EnergyCarriers energyCarrier : activeConsumptionEnergyCarriers) {
                summerWeekConsumptionAccumulators_kW.get(energyCarrier).addStep(currentConsumptionFlowsMap_kW.get(energyCarrier));
                this.summerWeekHeatFromEnergyCarrierAccumulators_kW.get(energyCarrier).addStep(heatFromEnergyCarrierFlowsMap_kW.get(energyCarrier));
                this.summerWeekConsumptionForHeatingAccumulators_kW.get(energyCarrier).addStep(consumptionForHeatingFlowsMap_kW.get(energyCarrier));
            }
            for (OL_EnergyCarriers energyCarrier : activeProductionEnergyCarriers) {
                summerWeekProductionAccumulators_kW.get(energyCarrier).addStep(currentProductionFlowsMap_kW.get(energyCarrier));
            }

            summerWeekEnergyProductionAccumulator_kW.addStep(currentPrimaryEnergyProduction_kW);
            summerWeekFinalEnergyConsumptionAccumulator_kW.addStep(currentFinalEnergyConsumption_kW);

            summerWeekEnergyCurtailedAccumulator_kW.addStep(currentEnergyCurtailed_kW);
            summerWeekPrimaryEnergyProductionHeatpumpsAccumulator_kW.addStep(currentPrimaryEnergyProductionHeatpumps_kW);

            summerWeekDeliveryCapacityAccumulator_kW.addStep(connectionMetaData.getContractedDeliveryCapacity_kW());
            summerWeekFeedinCapacityAccumulator_kW.addStep(-connectionMetaData.getContractedFeedinCapacity_kW());
            // AssetFlows
            for (OL_AssetFlowCategories assetFlowCategory : assetsMetaData.activeAssetFlows) {
                this.assetFlowsSummerWeekAccumulators_kW.get(assetFlowCategory).addStep(currentAssetFlowsMap_kW.get(assetFlowCategory));
            }

            summerWeekBatteriesStoredEnergy_MWh.addStep(currentStoredEnergyBatteries_kWh / 1000);
            if (NullUtil.zeroIfNull(assetsMetaData.activeAssetsStorageCapacityMap_kWh.get(OL_EnergyAssetType.STORAGE_ELECTRIC)) > 0) {
                summerWeekBatteriesStateOfCharge_fr.addStep(
                        currentStoredEnergyBatteries_kWh / assetsMetaData.activeAssetsStorageCapacityMap_kWh.get(OL_EnergyAssetType.STORAGE_ELECTRIC)
                );
            } else {
                summerWeekBatteriesStateOfCharge_fr.addStep(0);
            }
        }
        // ========== WINTER WEEK ==========//
        if (timeVariables.isWinterWeek()) {
            for (OL_EnergyCarriers energyCarrier : activeEnergyCarriers) {
                winterWeekBalanceAccumulators_kW.get(energyCarrier).addStep(currentBalanceFlowsMap_kW.get(energyCarrier));
            }
            for (OL_EnergyCarriers energyCarrier : activeConsumptionEnergyCarriers) {
                winterWeekConsumptionAccumulators_kW.get(energyCarrier).addStep(currentConsumptionFlowsMap_kW.get(energyCarrier));
                this.winterWeekHeatFromEnergyCarrierAccumulators_kW.get(energyCarrier).addStep(heatFromEnergyCarrierFlowsMap_kW.get(energyCarrier));
                this.winterWeekConsumptionForHeatingAccumulators_kW.get(energyCarrier).addStep(consumptionForHeatingFlowsMap_kW.get(energyCarrier));
            }
            for (OL_EnergyCarriers energyCarrier : activeProductionEnergyCarriers) {
                winterWeekProductionAccumulators_kW.get(energyCarrier).addStep(currentProductionFlowsMap_kW.get(energyCarrier));
            }

            winterWeekEnergyProductionAccumulator_kW.addStep(currentPrimaryEnergyProduction_kW);
            winterWeekFinalEnergyConsumptionAccumulator_kW.addStep(currentFinalEnergyConsumption_kW);

            winterWeekEnergyCurtailedAccumulator_kW.addStep(currentEnergyCurtailed_kW);
            winterWeekPrimaryEnergyProductionHeatpumpsAccumulator_kW.addStep(currentPrimaryEnergyProductionHeatpumps_kW);

            winterWeekDeliveryCapacityAccumulator_kW.addStep(connectionMetaData.getContractedDeliveryCapacity_kW());
            winterWeekFeedinCapacityAccumulator_kW.addStep(-connectionMetaData.getContractedFeedinCapacity_kW());
            // AssetFlows
            for (OL_AssetFlowCategories assetFlowCategory : assetsMetaData.activeAssetFlows) {
                this.assetFlowsWinterWeekAccumulators_kW.get(assetFlowCategory).addStep(currentAssetFlowsMap_kW.get(assetFlowCategory));
            }

            winterWeekBatteriesStoredEnergy_MWh.addStep(currentStoredEnergyBatteries_kWh / 1000);

            if (NullUtil.zeroIfNull(assetsMetaData.activeAssetsStorageCapacityMap_kWh.get(OL_EnergyAssetType.STORAGE_ELECTRIC)) > 0) {
                winterWeekBatteriesStateOfCharge_fr.addStep(
                        currentStoredEnergyBatteries_kWh / assetsMetaData.activeAssetsStorageCapacityMap_kWh.get(OL_EnergyAssetType.STORAGE_ELECTRIC)
                );
            } else {
                winterWeekBatteriesStateOfCharge_fr.addStep(0);
            }
        }
        // ========== TOTALS / DAILY AVERAGES ==========//
        for (OL_EnergyCarriers energyCarrier : activeConsumptionEnergyCarriers) {
            dailyAverageConsumptionAccumulators_kW.get(energyCarrier).addStep(currentConsumptionFlowsMap_kW.get(energyCarrier));
        }
        for (OL_EnergyCarriers energyCarrier : activeProductionEnergyCarriers) {
            dailyAverageProductionAccumulators_kW.get(energyCarrier).addStep(currentProductionFlowsMap_kW.get(energyCarrier));
        }
        dailyAverageEnergyProductionAccumulator_kW.addStep(currentPrimaryEnergyProduction_kW);
        dailyAverageFinalEnergyConsumptionAccumulator_kW.addStep(currentFinalEnergyConsumption_kW);
        totalEnergyCurtailedAccumulator_kW.addStep(currentEnergyCurtailed_kW);
        totalPrimaryEnergyProductionHeatpumpsAccumulator_kW.addStep(currentPrimaryEnergyProductionHeatpumps_kW);

        if (this.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.batteriesChargingPower_kW)) {
            dailyAverageBatteriesStoredEnergy_MWh.addStep(currentStoredEnergyBatteries_kWh / 1000);
        }
    }

    public LoadDurationCurves getLoadDurationCurves() {
        return new LoadDurationCurves(
                this.totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY).getTimeSeries_kW(),
                this.timeParameters
        );
    }

    public double getTotalOverloadDurationDelivery_hr() {
        double totalOverloadDurationDelivery_hr = 0.0;
        double signalResolution_h =
                totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY).getSignalResolution_h();
        for (double electricityBalance_kW :
                totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY).getTimeSeries_kW()) {
            if (electricityBalance_kW > connectionMetaData.getContractedDeliveryCapacity_kW()) {
                totalOverloadDurationDelivery_hr += signalResolution_h;
            }
        }
        return totalOverloadDurationDelivery_hr;
    }

    public double getTotalOverloadDurationFeedin_hr() {
        double totalOverloadDurationFeedin_hr = 0.0;
        double signalResolution_h =
                totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY).getSignalResolution_h();
        for (double electricityBalance_kW :
                totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY).getTimeSeries_kW()) {
            if (electricityBalance_kW < -connectionMetaData.getContractedFeedinCapacity_kW()) {
                totalOverloadDurationFeedin_hr += signalResolution_h;
            }
        }
        return totalOverloadDurationFeedin_hr;
    }

    public double getPeakDelivery_kW() {
        return max(0, getHighestBalance_kW(OL_EnergyCarriers.ELECTRICITY));
    }

    public double getPeakFeedin_kW() {
        return max(0, -getLowestBalance_kW(OL_EnergyCarriers.ELECTRICITY));
    }

    public double getHighestBalance_kW(OL_EnergyCarriers energyCarrier) {
        return max(this.totalBalanceAccumulators_kW.get(energyCarrier).getTimeSeries_kW());
    }

    public double getLowestBalance_kW(OL_EnergyCarriers energyCarrier) {
        return min(this.totalBalanceAccumulators_kW.get(energyCarrier).getTimeSeries_kW());
    }

    public Double getHighestBalanceTime_h(OL_EnergyCarriers energyCarrier) {
        double[] energyCarrierBalance_kW = totalBalanceAccumulators_kW.get(energyCarrier).getTimeSeries_kW();
        return LUXMath.indexOfMaximum(energyCarrierBalance_kW) * this.timeParameters.getTimeStep_h();
    }

    public Double getLowestBalanceTime_h(OL_EnergyCarriers energyCarrier) {
        double[] energyCarrierBalance_kW = totalBalanceAccumulators_kW.get(energyCarrier).getTimeSeries_kW();
        return LUXMath.indexOfMinimum(energyCarrierBalance_kW) * this.timeParameters.getTimeStep_h();
    }

    public double getHighestBalanceWeekStart_h(OL_EnergyCarriers energyCarrier) {
        double peakTime_h = getHighestBalanceTime_h(energyCarrier);
        return getPeakWeekStart_h(peakTime_h);
    }

    public double getLowestBalanceWeekStart_h(OL_EnergyCarriers energyCarrier) {
        double peakTime_h = getLowestBalanceTime_h(energyCarrier);
        return getPeakWeekStart_h(peakTime_h);
    }

    public double getPeakWeekStart_h(double peakTime_h) {
        return getPeakWindowStart_h(peakTime_h, 7 * 24, getRunDuration_h());
    }

    public double getPeakDayStart_h(double peakTime_h) {
        return getPeakWindowStart_h(peakTime_h, 24, getRunDuration_h());
    }

    /**
     * Where a window of the given length around a peak starts: centred on the peak, but kept inside the run, so
     * a peak close to the start or the end gives the first or the last window. The window never wraps around
     * the year and never holds fewer hours. A run shorter than the window starts it at the start of the run.
     */
    public static double getPeakWindowStart_h(double peakTime_h, double window_h, double duration_h) {
        return max(0, min(duration_h - window_h, peakTime_h - window_h / 2));
    }

    private double getRunDuration_h() {
        // Take random balance accumulator for sim duration
        return totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY).getDuration();
    }

    public TimeSeries getBatteriesStateOfChargeTimeSeries_fr() {
        double[] array = this.dailyAverageBatteriesStoredEnergy_MWh.getTimeSeries();
        double totalInstalledBatteryStorageCapacity_MWh = 0;
        if (assetsMetaData.activeAssetsStorageCapacityMap_kWh.get(OL_EnergyAssetType.STORAGE_ELECTRIC) != null &&
                assetsMetaData.activeAssetsStorageCapacityMap_kWh.get(OL_EnergyAssetType.STORAGE_ELECTRIC) > 0) {
            totalInstalledBatteryStorageCapacity_MWh = assetsMetaData.activeAssetsStorageCapacityMap_kWh.get(OL_EnergyAssetType.STORAGE_ELECTRIC) / 1000.0;
        }
        double factor_fr = 1 / totalInstalledBatteryStorageCapacity_MWh;
        TimeSeries timeSeries = new TimeSeries(
                dailyAverageBatteriesStoredEnergy_MWh.getSignalResolution_h(),
                dailyAverageBatteriesStoredEnergy_MWh.getDuration()
        );
        for (int i = 0; i < array.length; i++) {
            timeSeries.addStep(array[i] * factor_fr);
        }
        return timeSeries;
    }

    public Pair<Double, Double> getFlexPotential() {
        // Check if capacity is known
        Double possibleGrowthFactor_fr;
        Double requiredBatteryCapacity_kWh;
        if (connectionMetaData.getContractedDeliveryCapacityKnown()) {
            // Find day with max capacity utilisation
            Accumulator dailyAverageElectricityConsumptionAccumulator_kW =
                    dailyAverageConsumptionAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY);
            Accumulator dailyAverageElectricityProductionAccumulator_kW =
                    dailyAverageProductionAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY);
            Accumulator dailyAverageNettElectricityDeliveryAccumulator_kW =
                    dailyAverageElectricityConsumptionAccumulator_kW.getClone().subtract(dailyAverageElectricityProductionAccumulator_kW);
            double[] dailyAverages_kW = dailyAverageNettElectricityDeliveryAccumulator_kW.getTimeSeries_kW();

            int maximumDay = 0;
            for (int i = 0; i < dailyAverages_kW.length; i++) {
                maximumDay = dailyAverages_kW[i] > dailyAverages_kW[maximumDay] ? i : maximumDay;
            }
            // traceln("Max day: %s, average power %s kW", maximumDay, dailyAverages_kW[maximumDay]);
            // Maximum growth is when daily average delivery would be equal to contracted delivery capacity.
            possibleGrowthFactor_fr = connectionMetaData.getContractedDeliveryCapacity_kW() / dailyAverages_kW[maximumDay];
            if (possibleGrowthFactor_fr < 1.0) {
                // traceln("Already overutilising contracted delivery capacity over one day!! Probably an
                // infeasible results...Growth factor: %s", possibleGrowthFactor_fr);
                requiredBatteryCapacity_kWh = 0.0;
            } else {
                // traceln("possibleGrowth: %s ", possibleGrowthFactor_fr);
                double[] dayProfile_kW = Arrays.copyOfRange(
                        totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY).getTimeSeries_kW(),
                        roundToInt(24.0 / this.timeParameters.getTimeStep_h() * maximumDay),
                        roundToInt(24.0 / this.timeParameters.getTimeStep_h() * (maximumDay + 1))
                );
                double[] dayProfileScaled_kW = LUXMath.multiplyArray(dayProfile_kW, possibleGrowthFactor_fr);
                double[] stateOfCharge_kWh = new double[roundToInt(24 / this.timeParameters.getTimeStep_h()) + 1];
                double minimumStateOfCharge_kWh = 0.0;
                double maximumStateOfCharge_kWh = 0.0;
                for (int i = 0; i < roundToInt(24 / this.timeParameters.getTimeStep_h()); i++) {
                    stateOfCharge_kWh[i + 1] = stateOfCharge_kWh[i]
                            + (dayProfileScaled_kW[i] - possibleGrowthFactor_fr * dailyAverages_kW[maximumDay]) * this.timeParameters.getTimeStep_h();
                    minimumStateOfCharge_kWh = min(minimumStateOfCharge_kWh, stateOfCharge_kWh[i + 1]);
                    maximumStateOfCharge_kWh = max(maximumStateOfCharge_kWh, stateOfCharge_kWh[i + 1]);
                }
                requiredBatteryCapacity_kWh = maximumStateOfCharge_kWh - minimumStateOfCharge_kWh;
                // traceln("Battery size to allow growth: %s kWh", requiredBatteryCapacity_kWh);
            }
        } else {
            traceln("Gridconnection contracted delivery capacity unknown!");
            possibleGrowthFactor_fr = null;
            requiredBatteryCapacity_kWh = 0.0;
        }

        return new Pair(possibleGrowthFactor_fr, requiredBatteryCapacity_kWh);
    }

    public double getTotalConsumption_kWh(OL_EnergyCarriers energyCarrier) {
        if (this.activeConsumptionEnergyCarriers.contains(energyCarrier)) {
            return dailyAverageConsumptionAccumulators_kW.get(energyCarrier).getIntegral_kWh();
        } else {
            return 0;
        }
    }

    public double getTotalProduction_kWh(OL_EnergyCarriers energyCarrier) {
        if (this.activeProductionEnergyCarriers.contains(energyCarrier)) {
            return dailyAverageProductionAccumulators_kW.get(energyCarrier).getIntegral_kWh();
        } else {
            return 0;
        }
    }

    public double getTotalConsumption_MWh(OL_EnergyCarriers energyCarrier) {
        return getTotalConsumption_kWh(energyCarrier) / 1000.0;
    }

    public double getTotalProduction_MWh(OL_EnergyCarriers energyCarrier) {
        return getTotalProduction_kWh(energyCarrier) / 1000.0;
    }

    public double getTotalElectricityConsumed_MWh() {
        return dailyAverageConsumptionAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY).getIntegral_MWh();
    }

    public double getTotalElectricityProduced_MWh() {
        return dailyAverageProductionAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY).getIntegral_MWh();
    }

    public double getTotalElectricitySelfConsumed_MWh() {
        return max(0, getTotalElectricityConsumed_MWh() - getTotalImport_MWh(OL_EnergyCarriers.ELECTRICITY));
    }

    public double getTotalEnergyConsumed_MWh() {
        return dailyAverageFinalEnergyConsumptionAccumulator_kW.getIntegral_MWh();
    }

    public double getTotalEnergyProduced_MWh() {
        return dailyAverageEnergyProductionAccumulator_kW.getIntegral_MWh();
    }

    public double getTotalEnergyCurtailed_MWh() {
        return totalEnergyCurtailedAccumulator_kW.getIntegral_MWh();
    }

    public double getTotalEnergyImport_MWh() {
        return this.totalBalanceAccumulators_kW.totalIntegralPositive_MWh();
    }

    public double getTotalEnergyExport_MWh() {
        return -this.totalBalanceAccumulators_kW.totalIntegralNegative_MWh();
    }

    public double getTotalExport_kWh(OL_EnergyCarriers energyCarrier) {
        if (this.activeEnergyCarriers.contains(energyCarrier)) {
            return -this.totalBalanceAccumulators_kW.get(energyCarrier).getIntegralNegative_kWh();
        } else {
            return 0;
        }
    }

    public double getTotalImport_kWh(OL_EnergyCarriers energyCarrier) {
        if (this.activeEnergyCarriers.contains(energyCarrier)) {
            return this.totalBalanceAccumulators_kW.get(energyCarrier).getIntegralPositive_kWh();
        } else {
            return 0;
        }
    }

    public double getTotalExport_MWh(OL_EnergyCarriers energyCarrier) {
        return getTotalExport_kWh(energyCarrier) / 1000.0;
    }

    public double getTotalImport_MWh(OL_EnergyCarriers energyCarrier) {
        return getTotalImport_kWh(energyCarrier) / 1000.0;
    }

    public double getTotalEnergySelfConsumed_MWh() {
        return max(0, getTotalEnergyConsumed_MWh() - getTotalEnergyImport_MWh());
    }

    public double getTotalPrimaryEnergyProductionHeatpumps_MWh() {
        return totalPrimaryEnergyProductionHeatpumpsAccumulator_kW.getIntegral_MWh();
    }

    public double getTotalDistrictHeatingConsumption_MWh() {
        if (assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.districtHeatDelivery_kW)) {
            return assetFlowsAccumulators_kW.get(OL_AssetFlowCategories.districtHeatDelivery_kW).getIntegral_MWh();
        } else {
            return 0.0;
        }
    }

    public double getAccumulatedAssetFlow_kWh(OL_AssetFlowCategories assetFlowCategory) {
        if (assetsMetaData.activeAssetFlows.contains(assetFlowCategory)) {
            return assetFlowsAccumulators_kW.get(assetFlowCategory).getIntegral_kWh();
        } else {
            return 0;
        }
    }

    public double getAccumulatedAssetFlow_MWh(OL_AssetFlowCategories assetFlowCategory) {
        return getAccumulatedAssetFlow_kWh(assetFlowCategory) / 1000.0;
    }

    public double getTotalBatteryCycles() {
        if (assetsMetaData.activeAssetsStorageCapacityMap_kWh.get(OL_EnergyAssetType.STORAGE_ELECTRIC) != null
            && assetsMetaData.activeAssetsStorageCapacityMap_kWh.get(OL_EnergyAssetType.STORAGE_ELECTRIC) > 0) {
            return assetFlowsAccumulators_kW
                .get(OL_AssetFlowCategories.batteriesChargingPower_kW)
                .getIntegral_kWh() / assetsMetaData.activeAssetsStorageCapacityMap_kWh.get(OL_EnergyAssetType.STORAGE_ELECTRIC);
        } else {
            return 0.0;
        }
    }

    public double getSummerWeekElectricityProduced_MWh() {
        return summerWeekProductionAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY).getIntegral_MWh();
    }

    public double getSummerWeekElectricitySelfConsumed_MWh() {
        return max(0, getSummerWeekElectricityConsumed_MWh() - getSummerWeekImport_MWh(OL_EnergyCarriers.ELECTRICITY));
    }

    public double getSummerWeekEnergyConsumed_MWh() {
        return summerWeekFinalEnergyConsumptionAccumulator_kW.getIntegral_MWh();
    }

    public double getSummerWeekEnergyProduced_MWh() {
        return summerWeekEnergyProductionAccumulator_kW.getIntegral_MWh();
    }

    public double getSummerWeekEnergyCurtailed_MWh() {
        return summerWeekEnergyCurtailedAccumulator_kW.getIntegral_MWh();
    }

    public double getSummerWeekEnergyImport_MWh() {
        return this.summerWeekBalanceAccumulators_kW.totalIntegralPositive_MWh();
    }

    public double getSummerWeekEnergyExport_MWh() {
        return -this.summerWeekBalanceAccumulators_kW.totalIntegralNegative_MWh();
    }

    public double getSummerWeekExport_MWh(OL_EnergyCarriers energyCarrier) {
        if (!this.activeEnergyCarriers.contains(energyCarrier)) {
            throw new RuntimeException("RapidRunData class does not contain energycarrier: " + energyCarrier);
        }
        return -this.summerWeekBalanceAccumulators_kW.get(energyCarrier).getIntegralNegative_MWh();
    }

    public double getSummerWeekImport_MWh(OL_EnergyCarriers energyCarrier) {
        if (!this.activeEnergyCarriers.contains(energyCarrier)) {
            throw new RuntimeException("RapidRunData class does not contain energycarrier: " + energyCarrier);
        }
        return this.summerWeekBalanceAccumulators_kW.get(energyCarrier).getIntegralPositive_MWh();
    }

    public double getSummerWeekEnergySelfConsumed_MWh() {
        return max(0, getSummerWeekEnergyConsumed_MWh() - getSummerWeekEnergyImport_MWh());
    }

    public double getSummerWeekPrimaryEnergyProductionHeatpumps_MWh() {
        return summerWeekPrimaryEnergyProductionHeatpumpsAccumulator_kW.getIntegral_MWh();
    }

    public double getSummerWeekBatteryCycles() {
        if (assetsMetaData.activeAssetsStorageCapacityMap_kWh.get(OL_EnergyAssetType.STORAGE_ELECTRIC) != null &&
                assetsMetaData.activeAssetsStorageCapacityMap_kWh.get(OL_EnergyAssetType.STORAGE_ELECTRIC) > 0) {
            return assetFlowsSummerWeekAccumulators_kW.get(OL_AssetFlowCategories.batteriesChargingPower_kW)
                    .getIntegral_kWh() / assetsMetaData.activeAssetsStorageCapacityMap_kWh.get(OL_EnergyAssetType.STORAGE_ELECTRIC);
        } else {
            return 0.0;
        }
    }

    public double getWinterWeekElectricityProduced_MWh() {
        return winterWeekProductionAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY).getIntegral_MWh();
    }

    public double getWinterWeekElectricitySelfConsumed_MWh() {
        return max(0, getWinterWeekElectricityConsumed_MWh() - getWinterWeekImport_MWh(OL_EnergyCarriers.ELECTRICITY));
    }

    public double getWinterWeekEnergyConsumed_MWh() {
        return winterWeekFinalEnergyConsumptionAccumulator_kW.getIntegral_MWh();
    }

    public double getWinterWeekEnergyProduced_MWh() {
        return winterWeekEnergyProductionAccumulator_kW.getIntegral_MWh();
    }

    public double getWinterWeekEnergyCurtailed_MWh() {
        return winterWeekEnergyCurtailedAccumulator_kW.getIntegral_MWh();
    }

    public double getWinterWeekEnergyImport_MWh() {
        return this.winterWeekBalanceAccumulators_kW.totalIntegralPositive_MWh();
    }

    public double getWinterWeekEnergyExport_MWh() {
        return -this.winterWeekBalanceAccumulators_kW.totalIntegralNegative_MWh();
    }

    public double getWinterWeekExport_MWh(OL_EnergyCarriers energyCarrier) {
        if (!this.activeEnergyCarriers.contains(energyCarrier)) {
            throw new RuntimeException("RapidRunData class does not contain energycarrier: " + energyCarrier);
        }
        return -this.winterWeekBalanceAccumulators_kW.get(energyCarrier).getIntegralNegative_MWh();
    }

    public double getWinterWeekImport_MWh(OL_EnergyCarriers energyCarrier) {
        if (!this.activeEnergyCarriers.contains(energyCarrier)) {
            throw new RuntimeException("RapidRunData class does not contain energycarrier: " + energyCarrier);
        }
        return this.winterWeekBalanceAccumulators_kW.get(energyCarrier).getIntegralPositive_MWh();
    }

    public double getWinterWeekEnergySelfConsumed_MWh() {
        return max(0, getWinterWeekEnergyConsumed_MWh() - getWinterWeekEnergyImport_MWh());
    }

    public double getWinterWeekPrimaryEnergyProductionHeatpumps_MWh() {
        return winterWeekPrimaryEnergyProductionHeatpumpsAccumulator_kW.getIntegral_MWh();
    }

    public double getWinterWeekBatteryCycles() {
        if (assetsMetaData.activeAssetsStorageCapacityMap_kWh.get(OL_EnergyAssetType.STORAGE_ELECTRIC) != null &&
                assetsMetaData.activeAssetsStorageCapacityMap_kWh.get(OL_EnergyAssetType.STORAGE_ELECTRIC) > 0) {
            return assetFlowsWinterWeekAccumulators_kW.get(OL_AssetFlowCategories.batteriesChargingPower_kW)
                    .getIntegral_kWh() / assetsMetaData.activeAssetsStorageCapacityMap_kWh.get(OL_EnergyAssetType.STORAGE_ELECTRIC);
        } else {
            return 0.0;
        }
    }

    public double getDaytimeElectricityProduced_MWh() {
        return daytimeElectricityProductionAccumulator_kW.getIntegral_MWh();
    }

    public double getDaytimeElectricitySelfConsumed_MWh() {
        return max(0, getDaytimeElectricityConsumed_MWh() - getDaytimeImport_MWh(OL_EnergyCarriers.ELECTRICITY));
    }

    public double getDaytimeEnergyConsumed_MWh() {
        return daytimeFinalEnergyConsumptionAccumulator_kW.getIntegral_MWh();
    }

    public double getDaytimeEnergyProduced_MWh() {
        return daytimeEnergyProductionAccumulator_kW.getIntegral_MWh();
    }

    public double getDaytimeEnergyExport_MWh() {
        return daytimeExportsAccumulators_kW.totalIntegral_MWh();
    }

    public double getDaytimeEnergyImport_MWh() {
        return daytimeImportsAccumulators_kW.totalIntegral_MWh();
    }

    public double getDaytimeEnergySelfConsumed_MWh() {
        return max(0, getDaytimeEnergyProduced_MWh() - getDaytimeEnergyExport_MWh());
    }

    public double getDaytimeExport_MWh(OL_EnergyCarriers energyCarrier) {
        if (!this.activeEnergyCarriers.contains(energyCarrier)) {
            throw new RuntimeException("RapidRunData class does not contain energycarrier: " + energyCarrier);
        }
        return this.daytimeExportsAccumulators_kW.get(energyCarrier).getIntegral_MWh();
    }

    public double getDaytimeImport_MWh(OL_EnergyCarriers energyCarrier) {
        if (!this.activeEnergyCarriers.contains(energyCarrier)) {
            throw new RuntimeException("RapidRunData class does not contain energycarrier: " + energyCarrier);
        }
        return this.daytimeImportsAccumulators_kW.get(energyCarrier).getIntegral_MWh();
    }

    public double getDaytimePrimaryEnergyProductionHeatpumps_MWh() {
        return this.daytimePrimaryEnergyProductionHeatpumpsAccumulator_kW.getIntegral_MWh();
    }

    public double getNighttimeElectricityProduced_MWh() {
        return getTotalElectricityProduced_MWh() - getDaytimeElectricityProduced_MWh();
    }

    public double getNighttimeElectricitySelfConsumed_MWh() {
        return max(0, getNighttimeElectricityConsumed_MWh() - getNighttimeImport_MWh(OL_EnergyCarriers.ELECTRICITY));
    }

    public double getNighttimeEnergyConsumed_MWh() {
        return getTotalEnergyConsumed_MWh() - getDaytimeEnergyConsumed_MWh();
    }

    public double getNighttimeEnergyProduced_MWh() {
        return getTotalEnergyProduced_MWh() - getDaytimeEnergyProduced_MWh();
    }

    public double getNighttimeEnergyExport_MWh() {
        return getTotalEnergyExport_MWh() - getDaytimeEnergyExport_MWh();
    }

    public double getNighttimeEnergyImport_MWh() {
        return getTotalEnergyImport_MWh() - getDaytimeEnergyImport_MWh();
    }

    public double getNighttimeEnergySelfConsumed_MWh() {
        return max(0, getNighttimeEnergyProduced_MWh() - getNighttimeEnergyExport_MWh());
    }

    public double getNighttimeExport_MWh(OL_EnergyCarriers energyCarrier) {
        if (!this.activeEnergyCarriers.contains(energyCarrier)) {
            throw new RuntimeException("RapidRunData class does not contain energycarrier: " + energyCarrier);
        }
        return -this.totalBalanceAccumulators_kW.get(energyCarrier).getIntegralNegative_MWh() - this.getDaytimeExport_MWh(energyCarrier);
    }

    public double getNighttimeImport_MWh(OL_EnergyCarriers energyCarrier) {
        if (!this.activeEnergyCarriers.contains(energyCarrier)) {
            throw new RuntimeException("RapidRunData class does not contain energycarrier: " + energyCarrier);
        }
        return this.totalBalanceAccumulators_kW.get(energyCarrier).getIntegralPositive_MWh() - this.getDaytimeImport_MWh(energyCarrier);
    }

    public double getNighttimePrimaryEnergyProductionHeatpumps_MWh() {
        return this.getTotalPrimaryEnergyProductionHeatpumps_MWh() - this.getDaytimePrimaryEnergyProductionHeatpumps_MWh();
    }

    public double getWeekdayElectricityProduced_MWh() {
        return getTotalElectricityProduced_MWh() - getWeekendElectricityProduced_MWh();
    }

    public double getWeekdayElectricitySelfConsumed_MWh() {
        return max(0, getWeekdayElectricityConsumed_MWh() - getWeekdayImport_MWh(OL_EnergyCarriers.ELECTRICITY));
    }

    public double getWeekdayEnergyConsumed_MWh() {
        return getTotalEnergyConsumed_MWh() - getWeekendEnergyConsumed_MWh();
    }

    public double getWeekdayEnergyProduced_MWh() {
        return getTotalEnergyProduced_MWh() - getWeekendEnergyProduced_MWh();
    }

    public double getWeekdayEnergyExport_MWh() {
        return getTotalEnergyExport_MWh() - getWeekendEnergyExport_MWh();
    }

    public double getWeekdayEnergyImport_MWh() {
        return getTotalEnergyImport_MWh() - getWeekendEnergyImport_MWh();
    }

    public double getWeekdayEnergySelfConsumed_MWh() {
        return max(0, getWeekdayEnergyProduced_MWh() - getWeekdayEnergyExport_MWh());
    }

    public double getWeekdayExport_MWh(OL_EnergyCarriers energyCarrier) {
        if (!this.activeEnergyCarriers.contains(energyCarrier)) {
            throw new RuntimeException("RapidRunData class does not contain energycarrier: " + energyCarrier);
        }
        return -this.totalBalanceAccumulators_kW.get(energyCarrier).getIntegralNegative_MWh() - this.getWeekendExport_MWh(energyCarrier);
    }

    public double getWeekdayImport_MWh(OL_EnergyCarriers energyCarrier) {
        if (!this.activeEnergyCarriers.contains(energyCarrier)) {
            throw new RuntimeException("RapidRunData class does not contain energycarrier: " + energyCarrier);
        }
        return this.totalBalanceAccumulators_kW.get(energyCarrier).getIntegralPositive_MWh() - this.getWeekendImport_MWh(energyCarrier);
    }

    public double getWeekdayPrimaryEnergyProductionHeatpumps_MWh() {
        return this.getTotalPrimaryEnergyProductionHeatpumps_MWh() - this.getWeekendPrimaryEnergyProductionHeatpumps_MWh();
    }

    public double getWeekendElectricityProduced_MWh() {
        return weekendElectricityProductionAccumulator_kW.getIntegral_MWh();
    }

    public double getWeekendElectricitySelfConsumed_MWh() {
        return max(0, getWeekendElectricityConsumed_MWh() - getWeekendImport_MWh(OL_EnergyCarriers.ELECTRICITY));
    }

    public double getWeekendEnergyConsumed_MWh() {
        return weekendFinalEnergyConsumptionAccumulator_kW.getIntegral_MWh();
    }

    public double getWeekendEnergyProduced_MWh() {
        return weekendEnergyProductionAccumulator_kW.getIntegral_MWh();
    }

    public double getWeekendEnergyExport_MWh() {
        return weekendExportsAccumulators_kW.totalIntegral_MWh();
    }

    public double getWeekendEnergyImport_MWh() {
        return weekendImportsAccumulators_kW.totalIntegral_MWh();
    }

    public double getWeekendEnergySelfConsumed_MWh() {
        return max(0, getWeekendEnergyProduced_MWh() - getWeekendEnergyExport_MWh());
    }

    public double getWeekendExport_MWh(OL_EnergyCarriers energyCarrier) {
        if (!this.activeEnergyCarriers.contains(energyCarrier)) {
            throw new RuntimeException("RapidRunData class does not contain energycarrier: " + energyCarrier);
        }
        return this.weekendExportsAccumulators_kW.get(energyCarrier).getIntegral_MWh();
    }

    public double getWeekendImport_MWh(OL_EnergyCarriers energyCarrier) {
        if (!this.activeEnergyCarriers.contains(energyCarrier)) {
            throw new RuntimeException("RapidRunData class does not contain energycarrier: " + energyCarrier);
        }
        return this.weekendImportsAccumulators_kW.get(energyCarrier).getIntegral_MWh();
    }

    public double getWeekendPrimaryEnergyProductionHeatpumps_MWh() {
        return this.weekendPrimaryEnergyProductionHeatpumpsAccumulator_kW.getIntegral_MWh();
    }

    public String toString() {
        StringBuilder stringBuilder = new StringBuilder();

        stringBuilder.append("Active Energy Carriers: ");
        stringBuilder.append(this.activeEnergyCarriers);
        stringBuilder.append(System.lineSeparator());
        stringBuilder.append("Consumption Carriers: ");
        stringBuilder.append(this.activeConsumptionEnergyCarriers);
        stringBuilder.append(System.lineSeparator());
        stringBuilder.append("Production Carriers: ");
        stringBuilder.append(this.activeProductionEnergyCarriers);
        stringBuilder.append(System.lineSeparator());
        stringBuilder.append("Asset Flow Caterogies: ");
        stringBuilder.append(this.assetsMetaData.activeAssetFlows);

        return stringBuilder.toString();
    }

    // Summerweek Getters
    public double getSummerWeekElectricityConsumed_MWh() {
        return summerWeekConsumptionAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY).getIntegral_MWh();
    }

    // Winterweek Getters
    public double getWinterWeekElectricityConsumed_MWh() {
        return winterWeekConsumptionAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY).getIntegral_MWh();
    }

    // Daytime getters
    public double getDaytimeElectricityConsumed_MWh() {
        return daytimeElectricityConsumptionAccumulator_kW.getIntegral_MWh();
    }

    // Nighttime Getters
    public double getNighttimeElectricityConsumed_MWh() {
        return getTotalElectricityConsumed_MWh() - getDaytimeElectricityConsumed_MWh();
    }

    // Weekday Getters
    public double getWeekdayElectricityConsumed_MWh() {
        return getTotalElectricityConsumed_MWh() - getWeekendElectricityConsumed_MWh();
    }

    // Weekend Getters
    public double getWeekendElectricityConsumed_MWh() {
        return weekendElectricityConsumptionAccumulator_kW.getIntegral_MWh();
    }
}
