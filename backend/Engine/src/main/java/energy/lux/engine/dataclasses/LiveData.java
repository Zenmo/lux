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
            double simulationTime_h,
            FlowsMap currentBalanceFlowsMap_kW,
            FlowsMap currentConsumptionFlowsMap_kW,
            FlowsMap currentProductionFlowsMap_kW,
            ValueMap<OL_AssetFlowCategories> assetFlowsMap,
            double currentPrimaryEnergyProduction_kW,
            double currentFinalEnergyConsumption_kW,
            double currentPrimaryEnergyProductionHeatpumps_kW,
            double currentEnergyCurtailed_kW,
            double currentStoredEnergyBatteries_kWh,
            double currentInstalledBatteryCapacity_kWh
    ) {
        // Energy carrier flows
        for (OL_EnergyCarriers energyCarrier : activeConsumptionEnergyCarriers) {
            this.liveDemandDataSetMap_kW.get(energyCarrier).add(simulationTime_h, roundToDecimal(currentConsumptionFlowsMap_kW.get(energyCarrier), 3));
        }
        for (OL_EnergyCarriers energyCarrier : activeProductionEnergyCarriers) {
            this.liveSupplyDataSetMap_kW.get(energyCarrier).add(simulationTime_h, roundToDecimal(currentProductionFlowsMap_kW.get(energyCarrier), 3));
        }
        // Electricity balance
        this.liveElectricityBalance_kW.add(
                simulationTime_h,
                currentBalanceFlowsMap_kW.get(OL_EnergyCarriers.ELECTRICITY)
        );
        // Total demand and supply
        this.totalDemand_kW.add(simulationTime_h, currentFinalEnergyConsumption_kW);
        this.totalSupply_kW.add(simulationTime_h, currentPrimaryEnergyProduction_kW);
        // Live capacity datasets
        this.gridCapacityDemand_kW.add(simulationTime_h, connectionMetaData.getContractedDeliveryCapacity_kW());
        this.gridCapacitySupply_kW.add(simulationTime_h, -connectionMetaData.getContractedFeedinCapacity_kW());
        //// Gather specific electricity flows from corresponding energy assets
        for (OL_AssetFlowCategories assetFlowCategory : liveAssetFlowsDataSetMap_kW.keySet()) {
            liveAssetFlowsDataSetMap_kW.get(assetFlowCategory).add(simulationTime_h, roundToDecimal(assetFlowsMap.get(assetFlowCategory), 3));
        }
        // Batteries
        this.batteryStoredEnergyLiveWeek_MWh.add(simulationTime_h, currentStoredEnergyBatteries_kWh / 1000);
        if (currentInstalledBatteryCapacity_kWh > 0) {
            this.batteryStateOfCharge_fr.add(
                    simulationTime_h,
                    roundToDecimal(
                            currentStoredEnergyBatteries_kWh / currentInstalledBatteryCapacity_kWh,
                            3
                    )
            );
        } else {
            this.batteryStateOfCharge_fr.add(simulationTime_h, 0);
        }
    }

    public void addEnergyCarriersAndAssetFlowCategoriesFromEA(
            EA ea,
            boolean isInitialized,
            TimeParameters timeParameters,
            TimeVariables timeVariables
    ) {
        for (OL_EnergyCarriers energyCarrier : ea.getActiveProductionEnergyCarriers()) {
            this.addProductionEnergyCarrier(energyCarrier, isInitialized, timeParameters, timeVariables);
        }

        for (OL_EnergyCarriers energyCarrier : ea.getActiveConsumptionEnergyCarriers()) {
            this.addConsumptionEnergyCarrier(energyCarrier, isInitialized, timeParameters, timeVariables);
        }

        if (ea.getAssetFlowCategory() != null) {
            this.addAssetFlowCategory(ea.getAssetFlowCategory(), isInitialized, timeParameters, timeVariables);
        }
    }

    public void addProductionEnergyCarrier(
            OL_EnergyCarriers energyCarrier,
            boolean isInitialized,
            TimeParameters timeParameters,
            TimeVariables timeVariables
    ) {
        if (!this.activeProductionEnergyCarriers.contains(energyCarrier)) {
            this.activeEnergyCarriers.add(energyCarrier);
            this.activeProductionEnergyCarriers.add(energyCarrier);
            if (isInitialized) {
                this.liveSupplyDataSetMap_kW.put(energyCarrier, DataSetConstructor.getNewLiveWeekDataSet(timeParameters, timeVariables));
            }
        }
    }

    public void addConsumptionEnergyCarrier(
            OL_EnergyCarriers energyCarrier,
            boolean isInitialized,
            TimeParameters timeParameters,
            TimeVariables timeVariables
    ) {
        if (!this.activeConsumptionEnergyCarriers.contains(energyCarrier)) {
            this.activeEnergyCarriers.add(energyCarrier);
            this.activeConsumptionEnergyCarriers.add(energyCarrier);
            if (isInitialized) {
                this.liveDemandDataSetMap_kW.put(energyCarrier, DataSetConstructor.getNewLiveWeekDataSet(timeParameters, timeVariables));
            }
        }
    }

    public void addAssetFlowCategory(
            OL_AssetFlowCategories assetFlowCategory,
            boolean isInitialized,
            TimeParameters timeParameters,
            TimeVariables timeVariables
    ) {
        if (!this.assetsMetaData.activeAssetFlows.contains(assetFlowCategory)) {
            this.assetsMetaData.activeAssetFlows.add(assetFlowCategory);
            if (isInitialized) {
                this.liveAssetFlowsDataSetMap_kW.put(
                        assetFlowCategory,
                        DataSetConstructor.getNewLiveWeekDataSet(timeParameters, timeVariables)
                );
            }
            // There are currently three exceptional cases in OL_AssetFlowCategories.
            // Batteries and ATES systems have two asset flow categories per EA, EVs can have a second one.
            if (assetFlowCategory == OL_AssetFlowCategories.batteriesChargingPower_kW) {
                this.assetsMetaData.activeAssetFlows.add(OL_AssetFlowCategories.batteriesDischargingPower_kW);
                this.liveAssetFlowsDataSetMap_kW.put(
                        OL_AssetFlowCategories.batteriesDischargingPower_kW,
                        DataSetConstructor.getNewLiveWeekDataSet(timeParameters, timeVariables)
                );
            }
            if (assetFlowCategory == OL_AssetFlowCategories.heatIntoATES_kW) {
                this.assetsMetaData.activeAssetFlows.add(OL_AssetFlowCategories.heatOutOfATES_kW);
                this.liveAssetFlowsDataSetMap_kW.put(
                        OL_AssetFlowCategories.heatOutOfATES_kW,
                        DataSetConstructor.getNewLiveWeekDataSet(timeParameters, timeVariables)
                );
            }
            if (assetFlowCategory == OL_AssetFlowCategories.V2GPower_kW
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
        stringBuilder.append(System.lineSeparator());
        stringBuilder.append("Number of datapoints: ");
        stringBuilder.append(this.totalDemand_kW.size());

        return stringBuilder.toString();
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
        for (OL_EnergyCarriers energyCarrier : activeConsumptionEnergyCarriers) {
            if (liveDemandDataSetMap_kW.get(energyCarrier) != null) {
                liveDemandDataSetMap_kW.get(energyCarrier).reset();
            }
        }

        for (OL_EnergyCarriers energyCarrier : activeProductionEnergyCarriers) {
            if (liveSupplyDataSetMap_kW.get(energyCarrier) != null) {
                liveSupplyDataSetMap_kW.get(energyCarrier).reset();
            }
        }

        for (OL_AssetFlowCategories assetFlowCategory : assetsMetaData.activeAssetFlows) {
            // First add missing assetFlow datasets if there are any
            if (liveAssetFlowsDataSetMap_kW.get(assetFlowCategory) != null) {
                liveAssetFlowsDataSetMap_kW.get(assetFlowCategory).reset();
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
