package energy.lux.engine.dataclasses;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.datastructures.*;
import energy.lux.engine.energyassets.EA;
import energy.lux.engine.optionlists.*;
import energy.lux.engine.utils.DataSetConstructor;
import java.util.EnumSet;
import com.fasterxml.jackson.annotation.JsonIdentityInfo;
import com.fasterxml.jackson.annotation.ObjectIdGenerators;

/**
 * LiveData
 */
@JsonIdentityInfo(generator = ObjectIdGenerators.UUIDGenerator.class, property = "@id")
public class LiveData {
    public EnumSet<OL_EnergyCarriers> activeEnergyCarriers;
    public EnumSet<OL_EnergyCarriers> activeConsumptionEnergyCarriers;
    public EnumSet<OL_EnergyCarriers> activeProductionEnergyCarriers;
    public AssetsMetaData assetsMetaData;
    public ConnectionMetaData connectionMetaData;
    public DataSetMap<OL_EnergyCarriers> liveDemandDataSetMap_kW = new DataSetMap(OL_EnergyCarriers.class);
    public DataSetMap<OL_EnergyCarriers> liveSupplyDataSetMap_kW = new DataSetMap(OL_EnergyCarriers.class);
    public DataSet totalDemand_kW = new DataSet(672);
    public DataSet totalSupply_kW = new DataSet(672);
    public DataSet liveElectricityBalance_kW = new DataSet(672);
    public DataSet gridCapacityDemand_kW = new DataSet(672);
    public DataSet gridCapacitySupply_kW = new DataSet(672);
    public DataSetMap<OL_AssetFlowCategories> liveAssetFlowsDataSetMap_kW = new DataSetMap(OL_AssetFlowCategories.class);
    public DataSet batteryStoredEnergyLiveWeek_MWh = new DataSet(672);
    public DataSet batteryStateOfCharge_fr = new DataSet(672);

    /**
     * Default constructor
     */
    public LiveData() {
    }

    public void addTimeStep(
            double AnyLogicTime_h,
            FlowsMap fm_currentBalanceFlows_kW,
            FlowsMap fm_currentConsumptionFlows_kW,
            FlowsMap fm_currentProductionFlows_kW,
            ValueMap<OL_AssetFlowCategories> assetFlowsMap,
            double v_currentPrimaryEnergyProduction_kW,
            double v_currentFinalEnergyConsumption_kW,
            double v_currentPrimaryEnergyProductionHeatpumps_kW,
            double v_currentEnergyCurtailed_kW,
            double currentStoredEnergyBatteries_kWh,
            double currentInstalledBatteryCapacity_kWh
    ) {
        // Energy carrier flows
        for (OL_EnergyCarriers EC : activeConsumptionEnergyCarriers) {
            this.liveDemandDataSetMap_kW.get(EC).add(AnyLogicTime_h, roundToDecimal(fm_currentConsumptionFlows_kW.get(EC), 3));
        }
        for (OL_EnergyCarriers EC : activeProductionEnergyCarriers) {
            this.liveSupplyDataSetMap_kW.get(EC).add(AnyLogicTime_h, roundToDecimal(fm_currentProductionFlows_kW.get(EC), 3));
        }
        // Electricity balance
        this.liveElectricityBalance_kW.add(
                AnyLogicTime_h,
                fm_currentBalanceFlows_kW.get(OL_EnergyCarriers.ELECTRICITY)
        );
        // Total demand and supply
        this.totalDemand_kW.add(AnyLogicTime_h, v_currentFinalEnergyConsumption_kW);
        this.totalSupply_kW.add(AnyLogicTime_h, v_currentPrimaryEnergyProduction_kW);
        // Live capacity datasets
        this.gridCapacityDemand_kW.add(AnyLogicTime_h, connectionMetaData.getContractedDeliveryCapacity_kW());
        this.gridCapacitySupply_kW.add(AnyLogicTime_h, -connectionMetaData.getContractedFeedinCapacity_kW());
        //// Gather specific electricity flows from corresponding energy assets
        for (OL_AssetFlowCategories AC : liveAssetFlowsDataSetMap_kW.keySet()) {
            liveAssetFlowsDataSetMap_kW.get(AC).add(AnyLogicTime_h, roundToDecimal(assetFlowsMap.get(AC), 3));
        }
        // Batteries
        this.batteryStoredEnergyLiveWeek_MWh.add(AnyLogicTime_h, currentStoredEnergyBatteries_kWh / 1000);
        if (currentInstalledBatteryCapacity_kWh > 0) {
            this.batteryStateOfCharge_fr.add(
                    AnyLogicTime_h,
                    roundToDecimal(
                            currentStoredEnergyBatteries_kWh / currentInstalledBatteryCapacity_kWh,
                            3
                    )
            );
        } else {
            this.batteryStateOfCharge_fr.add(AnyLogicTime_h, 0);
        }
    }

    public void addEnergyCarriersAndAssetFlowCategoriesFromEA(
            EA j_ea,
            boolean isInitialized,
            TimeParameters timeParameters,
            TimeVariables timeVariables
    ) {
        for (OL_EnergyCarriers EC : j_ea.getActiveProductionEnergyCarriers()) {
            this.addProductionEnergyCarrier(EC, isInitialized, timeParameters, timeVariables);
        }

        for (OL_EnergyCarriers EC : j_ea.getActiveConsumptionEnergyCarriers()) {
            this.addConsumptionEnergyCarrier(EC, isInitialized, timeParameters, timeVariables);
        }

        if (j_ea.getAssetFlowCategory() != null) {
            this.addAssetFlowCategory(j_ea.getAssetFlowCategory(), isInitialized, timeParameters, timeVariables);
        }
    }

    public void addProductionEnergyCarrier(
            OL_EnergyCarriers EC,
            boolean isInitialized,
            TimeParameters timeParameters,
            TimeVariables timeVariables
    ) {
        if (!this.activeProductionEnergyCarriers.contains(EC)) {
            this.activeEnergyCarriers.add(EC);
            this.activeProductionEnergyCarriers.add(EC);
            if (isInitialized) {
                this.liveSupplyDataSetMap_kW.put(EC, DataSetConstructor.getNewLiveWeekDataSet(timeParameters, timeVariables));
            }
        }
    }

    public void addConsumptionEnergyCarrier(
            OL_EnergyCarriers EC,
            boolean isInitialized,
            TimeParameters timeParameters,
            TimeVariables timeVariables
    ) {
        if (!this.activeConsumptionEnergyCarriers.contains(EC)) {
            this.activeEnergyCarriers.add(EC);
            this.activeConsumptionEnergyCarriers.add(EC);
            if (isInitialized) {
                this.liveDemandDataSetMap_kW.put(EC, DataSetConstructor.getNewLiveWeekDataSet(timeParameters, timeVariables));
            }
        }
    }

    public void addAssetFlowCategory(
            OL_AssetFlowCategories AFC,
            boolean isInitialized,
            TimeParameters timeParameters,
            TimeVariables timeVariables
    ) {
        if (!this.assetsMetaData.activeAssetFlows.contains(AFC)) {
            this.assetsMetaData.activeAssetFlows.add(AFC);
            if (isInitialized) {
                this.liveAssetFlowsDataSetMap_kW.put(
                        AFC,
                        DataSetConstructor.getNewLiveWeekDataSet(timeParameters, timeVariables)
                );
            }
            // There are currently three exceptional cases in OL_AssetFlowCategories.
            // Batteries and ATES systems have two AFC per EA, EVs can have a second AFC.
            if (AFC == OL_AssetFlowCategories.batteriesChargingPower_kW) {
                this.assetsMetaData.activeAssetFlows.add(OL_AssetFlowCategories.batteriesDischargingPower_kW);
                this.liveAssetFlowsDataSetMap_kW.put(
                        OL_AssetFlowCategories.batteriesDischargingPower_kW,
                        DataSetConstructor.getNewLiveWeekDataSet(timeParameters, timeVariables)
                );
            }
            if (AFC == OL_AssetFlowCategories.heatIntoATES_kW) {
                this.assetsMetaData.activeAssetFlows.add(OL_AssetFlowCategories.heatOutOfATES_kW);
                this.liveAssetFlowsDataSetMap_kW.put(
                        OL_AssetFlowCategories.heatOutOfATES_kW,
                        DataSetConstructor.getNewLiveWeekDataSet(timeParameters, timeVariables)
                );
            }
            if (AFC == OL_AssetFlowCategories.V2GPower_kW
                    && !this.assetsMetaData.activeAssetFlows.contains(OL_AssetFlowCategories.evChargingPower_kW)) {
                // also add evCharging!
                this.assetsMetaData.activeAssetFlows.add(OL_AssetFlowCategories.evChargingPower_kW);
                this.liveAssetFlowsDataSetMap_kW.put(
                        OL_AssetFlowCategories.evChargingPower_kW,
                        DataSetConstructor.getNewLiveWeekDataSet(timeParameters, timeVariables)
                );
            }
        }
    }

    public String toString() {
        StringBuilder sb = new StringBuilder();

        sb.append("Active Energy Carriers: ");
        sb.append(this.activeEnergyCarriers);
        sb.append(System.lineSeparator());
        sb.append("Consumption Carriers: ");
        sb.append(this.activeConsumptionEnergyCarriers);
        sb.append(System.lineSeparator());
        sb.append("Production Carriers: ");
        sb.append(this.activeProductionEnergyCarriers);
        sb.append(System.lineSeparator());
        sb.append("Asset Flow Caterogies: ");
        sb.append(this.assetsMetaData.activeAssetFlows);
        sb.append(System.lineSeparator());
        sb.append("Number of datapoints: ");
        sb.append(this.totalDemand_kW.size());

        return sb.toString();
    }

    /*
   * Used at model initialization.
   */
    public void createNewLiveDataSets(TimeParameters timeParameters, TimeVariables timeVariables) {
        liveDemandDataSetMap_kW.createNewLiveDataSets(activeConsumptionEnergyCarriers, timeParameters, timeVariables);
        liveSupplyDataSetMap_kW.createNewLiveDataSets(activeProductionEnergyCarriers, timeParameters, timeVariables);
        liveAssetFlowsDataSetMap_kW.createNewLiveDataSets(assetsMetaData.activeAssetFlows, timeParameters, timeVariables);

        totalDemand_kW = DataSetConstructor.getNewLiveWeekDataSet(timeParameters, timeVariables);
        totalSupply_kW = DataSetConstructor.getNewLiveWeekDataSet(timeParameters, timeVariables);
        liveElectricityBalance_kW = DataSetConstructor.getNewLiveWeekDataSet(timeParameters, timeVariables);
        gridCapacityDemand_kW = DataSetConstructor.getNewLiveWeekDataSet(timeParameters, timeVariables);
        gridCapacitySupply_kW = DataSetConstructor.getNewLiveWeekDataSet(timeParameters, timeVariables);

        batteryStoredEnergyLiveWeek_MWh = DataSetConstructor.getNewLiveWeekDataSet(timeParameters, timeVariables);
        batteryStateOfCharge_fr = DataSetConstructor.getNewLiveWeekDataSet(timeParameters, timeVariables);
    }

    /*
   * Used by the 'looping' live simulation.
   */
    public void resetLiveDatasets() {
        for (OL_EnergyCarriers EC : activeConsumptionEnergyCarriers) {
            if (liveDemandDataSetMap_kW.get(EC) != null) {
                liveDemandDataSetMap_kW.get(EC).reset();
            }
        }

        for (OL_EnergyCarriers EC : activeProductionEnergyCarriers) {
            if (liveSupplyDataSetMap_kW.get(EC) != null) {
                liveSupplyDataSetMap_kW.get(EC).reset();
            }
        }

        for (OL_AssetFlowCategories AC : assetsMetaData.activeAssetFlows) {
            // First add missing assetFlow datasets if there are any
            if (liveAssetFlowsDataSetMap_kW.get(AC) != null) {
                liveAssetFlowsDataSetMap_kW.get(AC).reset();
            }
        }

        totalDemand_kW.reset();
        totalSupply_kW.reset();
        liveElectricityBalance_kW.reset();
        gridCapacityDemand_kW.reset();
        gridCapacitySupply_kW.reset();

        batteryStoredEnergyLiveWeek_MWh.reset();
        batteryStateOfCharge_fr.reset();
    }
}
