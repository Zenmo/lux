package energy.lux.engine.actors;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static energy.lux.engine.optionlists.OL_DeliveryContractType.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import tools.jackson.databind.JsonNode;
import energy.lux.engine.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.dataclasses.contracts.*;
import energy.lux.engine.datastructures.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.aggregatormanagements.I_AggregatorAssetManagement;
import energy.lux.engine.managementclasses.aggregatormanagements.aggregatorenergymanagements.*;
import energy.lux.engine.optionlists.*;
import java.util.*;

public class EnergyCoop extends Actor implements I_EnergyData {
    public EnergyModel energyModel;
    public ZLink connections = new ZLink();
    public double v_energyPassedThrough_kWh = 0;
    public double v_electricityVolume_kWh = 0;
    public double v_heatVolume_kWh = 0;
    public double v_methaneVolume_kWh = 0;
    public double v_electricitySurplus_kW = 0;
    public double v_hydrogenVolume_kWh = 0;
    public double v_balanceMembers_eur = 0;
    public double v_balanceMethane_eur = 0;
    public double v_balanceHeat_eur = 0;
    public double v_balanceHydrogen_eur = 0;
    public OL_DeliveryContractType v_electricityContractType = OL_DeliveryContractType.ELECTRICITY_VARIABLE;
    public OL_DeliveryContractType v_heatContractType = HEAT_FIXED;
    public OL_DeliveryContractType v_methaneContractType = METHANE_FIXED;
    public OL_DeliveryContractType v_hydrogenContractType = HYDROGEN_FIXED;
    public double v_petroleumFuelVolume_kWh = 0;
    public double v_balancePetroleumFuel_eur = 0;
    public String v_contractEnergyCoop;
    public Double v_allowedCapacity_kW;
    public String v_contractEnergySupplier;
    public String v_contractGridOperator;
    public boolean v_enable_nfATO_b = false;
    public J_ActorData j_ActorData;
    public J_DeliveryContract v_contractDelivery;
    public J_TransportContract v_contractTransport;
    public J_TaxContract v_contractTax;
    public J_ConnectionContract v_contractConnection;
    public double v_balanceElectricityDelivery_eur = 0;
    public double v_balanceElectricityTransport_eur = 0;
    public double v_balanceElectricityTax_eur = 0;
    public double v_electricityVariablePrice_eurpkWh;
    public TreeMap<Double, Double> v_priceBandsDelivery;
    public double v_currentNodalPrice_eurpkWh = 0;
    public TreeMap<Double, Double> v_priceBandsTransport;
    public TreeMap<Double, Double> v_priceBandsTax;
    public double v_methanePrice_eurpkWh;
    public double v_hydrogenPrice_eurpkWh;
    public double v_heatPrice_eurpkWh;
    public double v_balanceElectricity_eur = 0;
    public double v_totalBalanceCoop_eur = 0;
    public double v_electricitySurplusLowPassed_kW = 0;
    public double v_lowPassFactor_fr;
    public double v_assetDepreciation_eur = 0;
    public double v_currentEnergyCurtailed_kW;
    public double v_currentOwnElectricityProduction_kW;
    public ZeroAccumulator acc_totalOwnElectricityProduction_kW;
    public double v_currentCustomerFeedIn_kW;
    public ZeroAccumulator acc_totalCustomerFeedIn_kW;
    public J_FlowsMap fm_currentConsumptionFlows_kW = new J_FlowsMap();
    public J_FlowsMap fm_currentProductionFlows_kW = new J_FlowsMap();
    public J_FlowsMap fm_currentBalanceFlows_kW = new J_FlowsMap();
    public double v_currentPrimaryEnergyProduction_kW;
    public double v_currentFinalEnergyConsumption_kW;
    public double v_currentPrimaryEnergyProductionHeatpumps_kW;
    public ZeroAccumulator acc_totalCustomerDelivery_kW;
    public double v_currentCustomerDelivery_kW;
    public double v_totalCustomerFeedIn_MWh;
    public double v_totalCustomerDelivery_MWh;
    public double v_totalOwnElectricityProduction_MWh;
    public double v_cumulativeIndividualSelfconsumptionElectricity_fr;
    public double v_cumulativeIndividualSelfconsumptionEnergy_fr;
    public double v_cumulativeIndividualSelfSufficiencyElectricity_fr;
    public double v_cumulativeIndividualSelfSufficiencyEnergy_fr;
    public double v_cumulativeIndividualSelfconsumptionElectricity_MWh;
    public double v_cumulativeIndividualSelfconsumptionEnergy_MWh;
    public double v_cumulativeIndividualPeakFeedin_kW;
    public double v_cumulativeIndividualPeakDelivery_kW;
    public J_RapidRunData v_previousRunData = null;
    public J_RapidRunData v_rapidRunData;
    public J_LiveData v_liveData;
    public J_AssetsMetaData v_liveAssetsMetaData = new J_AssetsMetaData(this);
    public J_ConnectionMetaData v_liveConnectionMetaData = new J_ConnectionMetaData(this);
    public J_ValueMap fm_currentAssetFlows_kW = new J_ValueMap(OL_AssetFlowCategories.class);
    public double v_batteryStoredEnergy_kWh;
    public J_RapidRunData v_originalRapidRunData;
    public double v_cumulativeIndividualPeakFeedinOriginal_kW;
    public double v_cumulativeIndividualPeakDeliveryOriginal_kW;
    public J_FlowsMap fm_consumptionForHeating_kW = new J_FlowsMap();
    public J_FlowsMap fm_heatFromEnergyCarrier_kW = new J_FlowsMap();
    public I_AggregatorEnergyManagement p_aggregatorEnergyManagement;
    @JsonIgnore public tools.jackson.databind.node.ArrayNode p_actorContractList;
    public double p_connectionCapacity_kW;
    public String p_gridNodeUnderResponsibility;
    public String p_actorID;
    public String p_actorType;
    public String p_parentActorID;
    public Actor p_electricitySupplier;
    public Actor p_CoopParent;
    public Actor p_gridOperator;
    public Actor p_methaneSupplier;
    public Actor p_hydrogenSupplier;
    public Actor p_heatSupplier;
    public double p_yearlyOperationalCosts_eur;
    public boolean p_applyKostprijsPlus;
    public ArrayList<J_Contract> c_actorContracts = new ArrayList<>();
    public ArrayList<Actor> c_coopMembers = new ArrayList<>();
    public ArrayList<Actor> c_coopCustomers = new ArrayList<>();
    public ArrayList<GridConnection> c_memberGridConnections = new ArrayList<>();
    public ArrayList<GridConnection> c_customerGridConnections = new ArrayList<>();

    public EnergyCoop() {}

    public EnergyCoop(String uid) {
        super(uid);
    }

    public J_RapidRunData getRapidRunData() {
        return v_rapidRunData;
    }

    public J_LiveData getLiveData() {
        return v_liveData;
    }

    public J_RapidRunData getPreviousRapidRunData() {
        return v_previousRunData;
    }

    @Override
    public void onCreate() {
        super.onCreate();

        v_liveData = new J_LiveData();
        v_liveData.activeEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        v_liveData.activeProductionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        v_liveData.activeConsumptionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        v_liveData.connectionMetaData = v_liveConnectionMetaData;
        v_liveData.assetsMetaData = v_liveAssetsMetaData;
        energyModel.c_actors.add(this);
    }

    public void f_resetStates() {
        v_electricitySurplusLowPassed_kW = 0;
        v_totalOwnElectricityProduction_MWh = 0;
        v_totalCustomerFeedIn_MWh = 0;
        v_totalCustomerDelivery_MWh = 0;

        acc_totalOwnElectricityProduction_kW.reset();
        acc_totalCustomerDelivery_kW.reset();
        acc_totalCustomerFeedIn_kW.reset();

        v_rapidRunData.resetAccumulators(
                v_liveData.activeEnergyCarriers,
                v_liveData.activeConsumptionEnergyCarriers,
                // f_initializeAccumulators();
                v_liveData.activeProductionEnergyCarriers
        );

        if (p_aggregatorEnergyManagement != null) {
            p_aggregatorEnergyManagement.storeStatesAndReset();
        }
    }

    public void resetStatesAfterRapidRun() {
        if (p_aggregatorEnergyManagement != null) {
            p_aggregatorEnergyManagement.restoreStates();
        }
    }

    public void f_calculateKPIs() {
        // Cumulative KPIs of each grid connection individually
        f_getCumulativeIndividualGCValues();
        // Costumer delivery and feedin
        v_totalCustomerFeedIn_MWh = acc_totalCustomerFeedIn_kW.getIntegral_kWh() / 1000;
        v_totalCustomerDelivery_MWh = acc_totalCustomerDelivery_kW.getIntegral_kWh() / 1000;
        v_totalOwnElectricityProduction_MWh = acc_totalOwnElectricityProduction_kW.getIntegral_kWh() / 1000;
    }

    public double f_getGroupContractDeliveryCapacity_kW(J_RapidRunData rapidRunData, J_TimeParameters timeParameters) {
        return f_getGroupContractDeliveryCapacity_kW(rapidRunData.getLoadDurationCurves(), timeParameters);
    }

    public static double f_getGroupContractDeliveryCapacity_kW(J_LoadDurationCurves loadDurationCurves, J_TimeParameters timeParameters) {
        DataSet data_netbelastingDuurkromme_kW = loadDurationCurves.ds_loadDurationCurveTotal_kW;
        int arraySize = data_netbelastingDuurkromme_kW.size();
        if (arraySize < 8760 / timeParameters.getTimeStep_h()) {
            traceln("GroupContractDeliveryCapacity is zero because simulation is less than a full year long!");
            return 0.0;
        } else {
            return max(0, data_netbelastingDuurkromme_kW.getY(roundToInt(0.25 * 35 / timeParameters.getTimeStep_h())));
        }
    }

    public double f_getGroupContractFeedinCapacity_kW(J_RapidRunData rapidRunData, J_TimeParameters timeParameters) {
        DataSet data_netbelastingDuurkromme_kW = rapidRunData.getLoadDurationCurves().ds_loadDurationCurveTotal_kW;
        int arraySize = data_netbelastingDuurkromme_kW.size();
        if (arraySize < 8760 / timeParameters.getTimeStep_h()) {
            traceln("GroupContractDeliveryCapacity is zero because simulation is less than a full year long!");
            return 0.0;
        } else {
            return -min(
                    0,
                    data_netbelastingDuurkromme_kW.getY(
                            arraySize - roundToInt(0.25 * 35 / timeParameters.getTimeStep_h())
                    )
            );
        }
    }

    public ArrayList<GridConnection> f_getAllChildMemberGridConnections() {
        return new ArrayList(f_getAllChildMemberGridConnections_recursion(new LinkedHashSet<GridConnection>()));
    }

    /** The connections of this group, and of the groups inside it, that are switched on. */
    public ArrayList<GridConnection> f_getAllActiveChildMemberGridConnections() {
        return findAll(f_getAllChildMemberGridConnections(), gc -> gc.v_isActive);
    }

    public ArrayList<GridConnection> f_getAllChildCustomerGridConnections() {
        return new ArrayList(f_getAllChildCustomerGridConnections_recursion(new HashSet<GridConnection>()));
    }

    private void f_collectGridConnectionLiveData() {
        // A coop that gets more members is filled again, instead of holding its week twice.
        v_liveData.resetLiveDatasets();
        List<GridConnection> gcList = findAll(f_getAllChildMemberGridConnections(), gc -> gc.v_isActive);

        if (gcList.isEmpty()) {
            f_recalculateSOCDataSet_live();
            return;
        }

        final int timeStepsInWeek = roundToInt(24 * 7 / energyModel.p_timeParameters.getTimeStep_h());
        // Counted with the step counter, which says how many steps have written a point. Between steps the time
        // variables describe the step that just ran, but after a year run the next one.
        final int liveWeekSize = min(energyModel.v_timeStepsElapsed, timeStepsInWeek);

        final double startTime_h = energyModel.v_timeStepsElapsed * energyModel.p_timeParameters.getTimeStep_h() - liveWeekSize * energyModel.p_timeParameters.getTimeStep_h();

        for (int i = 0; i < liveWeekSize; i++) {
            // Variables for each timestep
            J_FlowsMap fm_demand_kW = new J_FlowsMap();
            J_FlowsMap fm_supply_kW = new J_FlowsMap();
            J_ValueMap<OL_AssetFlowCategories> fm_currentAssetFlows_kW = new J_ValueMap(OL_AssetFlowCategories.class);

            double electricityDemandCapacityLiveWeek_kW = 0;
            double electricitySupplyCapacityLiveWeek_kW = 0;
            double netLoadLiveWeek_kW = 0;
            double batteryStoredEnergyLiveWeek_MWh = 0;
            double totalDemandLiveWeek_kW = 0;
            double totalSupplyLiveWeek_kW = 0;
            // For each timestep sum across all active child GridConnections
            for (GridConnection gc : gcList) {
                for (OL_EnergyCarriers EC_consumption : gc.v_liveData.activeConsumptionEnergyCarriers) {
                    fm_demand_kW.addFlow(EC_consumption, f_getLiveWeekValue(gc.v_liveData.dsm_liveDemand_kW.get(EC_consumption), i, liveWeekSize));
                }
                for (OL_EnergyCarriers EC_production : gc.v_liveData.activeProductionEnergyCarriers) {
                    fm_supply_kW.addFlow(EC_production, f_getLiveWeekValue(gc.v_liveData.dsm_liveSupply_kW.get(EC_production), i, liveWeekSize));
                }
                for (OL_AssetFlowCategories AC : gc.v_liveAssetsMetaData.activeAssetFlows) {
                    fm_currentAssetFlows_kW.addFlow(AC, f_getLiveWeekValue(gc.v_liveData.dsm_liveAssetFlows_kW.get(AC), i, liveWeekSize));
                }

                electricityDemandCapacityLiveWeek_kW += f_getLiveWeekValue(gc.v_liveData.data_gridCapacityDemand_kW, i, liveWeekSize);
                electricitySupplyCapacityLiveWeek_kW += f_getLiveWeekValue(gc.v_liveData.data_gridCapacitySupply_kW, i, liveWeekSize);
                netLoadLiveWeek_kW += f_getLiveWeekValue(gc.v_liveData.data_liveElectricityBalance_kW, i, liveWeekSize);
                batteryStoredEnergyLiveWeek_MWh += f_getLiveWeekValue(gc.v_liveData.data_batteryStoredEnergyLiveWeek_MWh, i, liveWeekSize);
                totalDemandLiveWeek_kW += f_getLiveWeekValue(gc.v_liveData.data_totalDemand_kW, i, liveWeekSize);
                totalSupplyLiveWeek_kW += f_getLiveWeekValue(gc.v_liveData.data_totalSupply_kW, i, liveWeekSize);
            }
            // Write aggregated timestep results into the EnergyCooperative's own live datasets
            double timeAxisValue = startTime_h + i * energyModel.p_timeParameters.getTimeStep_h();

            for (OL_EnergyCarriers EC_consumption : v_liveData.activeConsumptionEnergyCarriers) {
                v_liveData.dsm_liveDemand_kW
                    .get(EC_consumption)
                    .add(timeAxisValue, roundToDecimal(fm_demand_kW.get(EC_consumption), 3));
            }
            for (OL_EnergyCarriers EC_production : v_liveData.activeProductionEnergyCarriers) {
                v_liveData.dsm_liveSupply_kW.get(EC_production).add(
                        timeAxisValue,
                        roundToDecimal(fm_supply_kW.get(EC_production), 3)
                );
            }
            for (OL_AssetFlowCategories AC : fm_currentAssetFlows_kW.keySet()) {
                v_liveData.dsm_liveAssetFlows_kW.get(AC).add(
                        timeAxisValue,
                        roundToDecimal(fm_currentAssetFlows_kW.get(AC), 3)
                );
            }

            v_liveData.data_gridCapacityDemand_kW.add(timeAxisValue, electricityDemandCapacityLiveWeek_kW);
            v_liveData.data_gridCapacitySupply_kW.add(timeAxisValue, electricitySupplyCapacityLiveWeek_kW);
            v_liveData.data_liveElectricityBalance_kW.add(timeAxisValue, netLoadLiveWeek_kW);
            v_liveData.data_batteryStoredEnergyLiveWeek_MWh.add(timeAxisValue, batteryStoredEnergyLiveWeek_MWh);
            v_liveData.data_totalDemand_kW.add(timeAxisValue, totalDemandLiveWeek_kW);
            v_liveData.data_totalSupply_kW.add(timeAxisValue, totalSupplyLiveWeek_kW);
        }

        // Depends on fully populated datasets above — must stay at the end
        f_recalculateSOCDataSet_live();
    }

    /**
     * A connection's value at moment i of the last liveWeekSize moments, counted back from its newest point: a
     * connection switched on later holds fewer points than one that ran from the start. 0 before its first point.
     */
    private static double f_getLiveWeekValue(DataSet dataSet, int i, int liveWeekSize) {
        int index = dataSet.size() - liveWeekSize + i;
        return index >= 0 ? dataSet.getY(index) : 0;
    }

    public void f_startAfterDeserialisation(J_TimeParameters timeParameters) {
        acc_totalOwnElectricityProduction_kW =
                new ZeroAccumulator(true, timeParameters.getTimeStep_h(), 8760, timeParameters.getTimeStep_h());
        acc_totalCustomerDelivery_kW =
                new ZeroAccumulator(true, timeParameters.getTimeStep_h(), 8760, timeParameters.getTimeStep_h());
        acc_totalCustomerFeedIn_kW =
                new ZeroAccumulator(true, timeParameters.getTimeStep_h(), 8760, timeParameters.getTimeStep_h());

        fm_currentProductionFlows_kW = new J_FlowsMap();
        fm_currentConsumptionFlows_kW = new J_FlowsMap();
        fm_currentBalanceFlows_kW = new J_FlowsMap();
        fm_currentAssetFlows_kW = new J_ValueMap(OL_AssetFlowCategories.class);
        fm_heatFromEnergyCarrier_kW = new J_FlowsMap();
        fm_consumptionForHeating_kW = new J_FlowsMap();

        v_liveData = new J_LiveData();
        v_liveData.activeEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        v_liveData.activeProductionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        v_liveData.activeConsumptionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);

        v_liveData.connectionMetaData = v_liveConnectionMetaData;
        v_liveData.assetsMetaData = v_liveAssetsMetaData;

        v_liveData.dsm_liveDemand_kW.createEmptyDataSets(
                v_liveData.activeConsumptionEnergyCarriers,
                roundToInt(168 / timeParameters.getTimeStep_h())
        );
        v_liveData.dsm_liveSupply_kW.createEmptyDataSets(
                v_liveData.activeProductionEnergyCarriers,
                roundToInt(168 / timeParameters.getTimeStep_h())
        );
        v_liveData.dsm_liveAssetFlows_kW.createEmptyDataSets(
                v_liveData.assetsMetaData.activeAssetFlows,
                roundToInt(168 / timeParameters.getTimeStep_h())
        );
    }

    public ArrayList<GridConnection> f_getMemberGridConnectionsCollectionPointer() {
        // This should NOT be a copy, it should be a pointer!!
        return this.c_memberGridConnections;
    }

    public void f_addMemberGCs(List<GridConnection> gcList, J_TimeParameters timeParameters) {
        f_initializeCustomCoop(gcList, timeParameters);
        // Adding this coop to the list of coops in the GC
        gcList.forEach(gc -> gc.c_parentCoops.add(this));
    }

    public void f_removeMemberGCs(List<GridConnection> gcList, J_TimeParameters timeParameters) {
        c_memberGridConnections.removeAll(gcList);
        List<GridConnection> newMemberGridConnectionsList = new ArrayList<GridConnection>(c_memberGridConnections);
        c_memberGridConnections.clear();
        // Remove this coop from the list of coops in the GC
        gcList.forEach(gc -> gc.c_parentCoops.remove(this));

        f_initializeCustomCoop(newMemberGridConnectionsList, timeParameters);
    }

    public void f_setAggregatorEnergyManagement(I_AggregatorEnergyManagement aggregatorEnergyManagement) {
        this.p_aggregatorEnergyManagement = aggregatorEnergyManagement;
    }

    public I_AggregatorEnergyManagement f_getAggregatorEnergyManagement() {
        return this.p_aggregatorEnergyManagement;
    }

    public void f_setExternalAggregatorAssetManagement(I_AggregatorAssetManagement externalAggregatorAssetManagement) {
        if (this.p_aggregatorEnergyManagement == null) {
            this.p_aggregatorEnergyManagement = new J_AggregatorEnergyManagementDefault(
                    this,
                    energyModel.p_timeParameters
            );
        }
        this.p_aggregatorEnergyManagement.setExternalAggregatorAssetManagement(externalAggregatorAssetManagement);
    }

    public <T extends I_AggregatorAssetManagement> T f_getExternalAggregatorAssetManagement(
            Class<T> aggregatorAssetManagementInterfaceType
    ) {
        if (this.p_aggregatorEnergyManagement != null) {
            return this.p_aggregatorEnergyManagement.getExternalAggregatorAssetManagement(
                    aggregatorAssetManagementInterfaceType
            );
        } else {
            return null;
        }
    }

    public void f_removeExternalAggregatorAssetManagement(
            Class<? extends I_AggregatorAssetManagement> aggregatorAssetManagementInterfaceType
    ) {
        if (this.p_aggregatorEnergyManagement != null) {
            this.p_aggregatorEnergyManagement.removeExternalAggregatorAssetManagement(
                    aggregatorAssetManagementInterfaceType
            );
        }
    }

    // ---- AdditionalClassCode ----
    public OL_ResultScope getScope() {
        return OL_ResultScope.ENERGYCOOP;
    }

    // ---- Functions ----
    void f_connectToChild(Actor ConnectingChildActor, OL_EnergyCarriers EnergyCarrier) {
        /*switch( EnergyCarrier ) {
    		case ELECTRICITY:
    			subConnectionsElectricity.connectTo(ConnectingChildNode);
    		break;
    		case METHANE:
    			subConnectionsMethane.connectTo(ConnectingChildNode);
    		break;
    		case HYDROGEN:
    			subConnectionsHydrogen.connectTo(ConnectingChildNode);
    		break;
    		case HEAT:
    			subConnectionsHeat.connectTo(ConnectingChildNode);
    		break;
    		default:

    		break;
    }*/
        if (ConnectingChildActor.p_actorGroup != null) {
            if (ConnectingChildActor.p_actorGroup.contains("production")
                    || ConnectingChildActor.p_actorGroup.contains("Production")
                    || ConnectingChildActor.p_actorGroup.contains("member")) {
                // Count owned production-sites as 'behind the meter'
                c_coopMembers.add(ConnectingChildActor);
                c_memberGridConnections.addAll(((ConnectionOwner) ConnectingChildActor).c_ownedGridConnections);
                (((ConnectionOwner) ConnectingChildActor).c_ownedGridConnections).forEach(gc -> gc.c_parentCoops.add(
                        this
                ));
                // traceln("Adding: %s", ((ConnectionOwner)ConnectingChildActor).c_ownedGridConnections);
            } else {
                c_coopCustomers.add(ConnectingChildActor);
                c_customerGridConnections.addAll(((ConnectionOwner) ConnectingChildActor).c_ownedGridConnections);
            }
        } else {
            c_coopCustomers.add(ConnectingChildActor);
            c_customerGridConnections.addAll(((ConnectionOwner) ConnectingChildActor).c_ownedGridConnections);
            // traceln("Adding: %s", ((ConnectionOwner)ConnectingChildActor).c_ownedGridConnections);
        }
        /*
    if ( v_contractGridOperator.equals("NODALPRICING")) {
    //	traceln("Enabling nodal pricing for Coop memmber!");
    	if (ConnectingChildNode instanceof ConnectionOwner) {
    		//((ConnectionOwner)ConnectingChildNode).v_contractGridOperator = v_contractGridOperator;
    		((ConnectionOwner)ConnectingChildNode).v_congestionTariff_b = true;
    	}
    }
    if ( v_contractEnergySupplier.equals("VARIABLE")) {
    	if (ConnectingChildNode instanceof ConnectionOwner) {
    		((ConnectionOwner)ConnectingChildNode).v_electricityContractType = OL_DeliveryContractType.ELECTRICITY_VARIABLE;
    		//((ConnectionOwner)ConnectingChildNode).v_contractEnergySupplier= v_contractEnergySupplier;
    		//((ConnectionOwner)ConnectingChildNode).v_updatePriceBands_b = true;
    	}
    }
    */
    }

    void f_connectToParentActor() {
        Actor mySupplier = null;
        mySupplier = findFirst(energyModel.pop_energySuppliers, p -> p.p_actorID.equals(
                v_contractDelivery.contractScope
        ));
        if (mySupplier != null) {
            ((EnergySupplier) mySupplier).f_connectToChild(this);
        } else {
            mySupplier = findFirst(energyModel.pop_energyCoops, p -> p.p_actorID.equals(
                    v_contractDelivery.contractScope
            ));
            if (mySupplier != null) {
                ((EnergyCoop) mySupplier).f_connectToChild(this, OL_EnergyCarriers.ELECTRICITY);
            }
        }

        if (mySupplier != null) {
            p_electricitySupplier = mySupplier;
        } else {
            p_electricitySupplier = energyModel.pop_energySuppliers.get(
                    // this is a harcoded fix to make the buurtmodel run for 21-3-2023
                    0
            );
            traceln(
                    "Connection owner %s --> f_connectToParentActor --> no parent actor %s found, this should not be happening",
                    this,
                    v_contractDelivery.contractScope
            );
        }

        Actor myGridoperator = null;
        // Connect to grid operator (can be a Coop!)
        myGridoperator = findFirst(energyModel.pop_gridOperators, p -> p.p_actorID.equals(
                v_contractTransport.contractScope
        ));
        if (myGridoperator == null) {
            myGridoperator = findFirst(energyModel.pop_energyCoops, p -> p.p_actorID.equals(
                    v_contractTransport.contractScope
            ));
        }

        if (myGridoperator != null) {
            p_gridOperator = myGridoperator;
        } else {
            // p_gridOperator = main.pop_gridOperators.get( 0 ) ; // this is a harcoded fix to make the
            // buurtmodel run for 21-3-2023
            traceln(
                    "Connection owner --> f_connectToParentActor --> no parent actor found, this should not be happening"
            );
        }
    }

    public void f_calculateEnergyBalance(J_TimeVariables timeVariables, boolean isRapidRun) {
        // Only electricity production from 'members' as opposed to 'customers'.
        v_currentOwnElectricityProduction_kW = 0;
        // Feedin from customers (self-consumption behind-the-meter is not counted for customers)
        v_currentCustomerFeedIn_kW = 0;
        // Delivery to customers (self-consumption behind-the-meter is not counted for customers)
        v_currentCustomerDelivery_kW = 0;

        fm_currentProductionFlows_kW.clear();
        fm_currentConsumptionFlows_kW.clear();
        fm_currentBalanceFlows_kW.clear();
        fm_currentAssetFlows_kW.clear();
        fm_heatFromEnergyCarrier_kW.clear();
        fm_consumptionForHeating_kW.clear();
        v_currentPrimaryEnergyProduction_kW = 0;
        v_currentFinalEnergyConsumption_kW = 0;
        v_currentEnergyCurtailed_kW = 0;
        v_batteryStoredEnergy_kWh = 0;
        v_currentPrimaryEnergyProductionHeatpumps_kW = 0;

        for (GridConnection gc : c_memberGridConnections) {
            // Can't do this in parallel due to different threads writing to
            // the same values!
            if (gc.v_isActive) {
                fm_currentBalanceFlows_kW.addFlows(gc.fm_currentBalanceFlows_kW);
                fm_currentProductionFlows_kW.addFlows(gc.fm_currentProductionFlows_kW);
                fm_currentConsumptionFlows_kW.addFlows(gc.fm_currentConsumptionFlows_kW);
                fm_heatFromEnergyCarrier_kW.addFlows(gc.fm_heatFromEnergyCarrier_kW);
                fm_consumptionForHeating_kW.addFlows(gc.fm_consumptionForHeating_kW);
                fm_currentAssetFlows_kW.addFlows(gc.fm_currentAssetFlows_kW);
                v_currentFinalEnergyConsumption_kW += gc.v_currentFinalEnergyConsumption_kW;
                v_currentPrimaryEnergyProduction_kW += gc.v_currentPrimaryEnergyProduction_kW;
                v_currentEnergyCurtailed_kW += gc.v_currentEnergyCurtailed_kW;
                v_batteryStoredEnergy_kWh += gc.v_batteryStoredEnergy_kWh;
                v_currentPrimaryEnergyProductionHeatpumps_kW += gc.v_currentPrimaryEnergyProductionHeatpumps_kW;
                v_currentOwnElectricityProduction_kW += gc.fm_currentProductionFlows_kW.get(
                        OL_EnergyCarriers.ELECTRICITY
                );
            }
        }
        // gather electricity flows
        for (Agent a : c_coopMembers) {
            // Take 'behind the meter' production and consumption!
            if (a instanceof EnergyCoop) {
                EnergyCoop EC = (EnergyCoop) a;

                fm_currentBalanceFlows_kW.addFlows(EC.fm_currentBalanceFlows_kW);
                fm_currentProductionFlows_kW.addFlows(EC.fm_currentProductionFlows_kW);
                fm_currentConsumptionFlows_kW.addFlows(EC.fm_currentConsumptionFlows_kW);
                fm_heatFromEnergyCarrier_kW.addFlows(EC.fm_heatFromEnergyCarrier_kW);
                fm_consumptionForHeating_kW.addFlows(EC.fm_consumptionForHeating_kW);
                fm_currentAssetFlows_kW.addFlows(EC.fm_currentAssetFlows_kW);
                v_currentPrimaryEnergyProduction_kW += EC.v_currentPrimaryEnergyProduction_kW;
                v_currentFinalEnergyConsumption_kW += EC.v_currentFinalEnergyConsumption_kW;
                v_currentEnergyCurtailed_kW += EC.v_currentEnergyCurtailed_kW;
                v_batteryStoredEnergy_kWh += EC.v_batteryStoredEnergy_kWh;
                v_currentPrimaryEnergyProductionHeatpumps_kW += EC.v_currentPrimaryEnergyProductionHeatpumps_kW;
                v_currentOwnElectricityProduction_kW += EC.fm_currentProductionFlows_kW.get(
                        OL_EnergyCarriers.ELECTRICITY
                );
            }
        }

        for (GridConnection GC : c_customerGridConnections) {
            // Don't look at 'behind the meter' production/consumption, but
            // use 'nett flow' as measure of consumption/production
            if (GC.v_isActive) {
                for (OL_EnergyCarriers energyCarrier : v_liveData.activeEnergyCarriers) {
                    double nettConsumption_kW = GC.fm_currentBalanceFlows_kW.get(energyCarrier);
                    fm_currentProductionFlows_kW.addFlow(energyCarrier, max(0, -nettConsumption_kW));
                    fm_currentConsumptionFlows_kW.addFlow(energyCarrier, max(0, nettConsumption_kW));
                    fm_currentBalanceFlows_kW.addFlow(energyCarrier, nettConsumption_kW);

                    if (energyCarrier == OL_EnergyCarriers.ELECTRICITY) {
                        v_currentCustomerFeedIn_kW += max(0, -nettConsumption_kW);
                        v_currentCustomerDelivery_kW += max(0, nettConsumption_kW);
                    }
                }
            }
        }

        for (Agent a : c_coopCustomers) {
            // Don't look at 'behind the meter' production/consumption, but use 'nett
            // flow' as measure of consumption/production
            if (a instanceof EnergyCoop) {
                EnergyCoop EC = (EnergyCoop) a;

                fm_currentBalanceFlows_kW.addFlows(EC.fm_currentBalanceFlows_kW);
                fm_currentProductionFlows_kW.addFlows(EC.fm_currentProductionFlows_kW);
                fm_currentConsumptionFlows_kW.addFlows(EC.fm_currentConsumptionFlows_kW);
                fm_currentAssetFlows_kW.addFlows(EC.fm_currentAssetFlows_kW);
                v_currentCustomerFeedIn_kW += EC.v_currentCustomerFeedIn_kW;
                v_currentCustomerDelivery_kW += EC.v_currentCustomerDelivery_kW;
            }
        }

        v_electricitySurplus_kW = -fm_currentBalanceFlows_kW.get(OL_EnergyCarriers.ELECTRICITY);
        // Coop update data classes
        if (isRapidRun) {
            f_rapidRunDataLogging(timeVariables);
        } else {
            f_updateLiveDataSets(timeVariables);
        }
    }

    double f_getVariableEnergyPrice() {
        double energyPrice_eurpkWh = v_electricityVariablePrice_eurpkWh + v_contractDelivery.deliveryPrice_eurpkWh;

        if (v_contractTransport.transportContractType == OL_TransportContractType.NODALPRICING) {
            energyPrice_eurpkWh += v_currentNodalPrice_eurpkWh;
        }
        // traceln("Coop received energy price of: " + energyPrice_eurpkWh + " eur/kWh");
        return energyPrice_eurpkWh;
    }

    void f_setContractValues() {
        if (p_actorContractList != null) {
            // traceln("Contract list connectionOwner " + p_actorID + ": " +
            // p_actorContractList.toString());
        } else {
            traceln("No contract data for connectionOwner " + p_actorID);
        }

        double methaneDeliveryPrice_eurpkWh = 0.0;
        double methaneDeliveryTax_eurpkWh = 0.0;
        double methaneVAT_pct = 0.0;
        double hydrogenDeliveryPrice_eurpkWh = 0.0;
        double hydrogenDeliveryTax_eurpkWh = 0.0;
        double hydrogenVAT_pct = 0.0;
        double heatDeliveryPrice_eurpkWh = 0.0;
        double heatDeliveryTax_eurpkWh = 0.0;
        double heatVAT_pct = 0.0;

        for (JsonNode contractJson : p_actorContractList) {
            // traceln("Contract hashmap l: " + l);
            OL_ContractType contractService = OL_ContractType.valueOf(contractJson
                .required("contractType")
                .textValue());
            String contractScope = contractJson.required("contractScope").textValue();
            OL_EnergyCarriers energyCarrier =
                    OL_EnergyCarriers.valueOf(contractJson.required("energyCarrier").textValue());
            double annualFee_eur = contractJson.required("annualFee_eur").doubleValue();
            Actor mySupplier = null;
            if (energyCarrier.equals(OL_EnergyCarriers.ELECTRICITY)) {
                switch (contractService) {
                    case DELIVERY:
                        // String contractScope = (String)l.get( "contract_scope" );
                        OL_DeliveryContractType deliveryContractType =
                                OL_DeliveryContractType.valueOf(contractJson.get("deliveryContractType").textValue());
                        double deliveryPrice_eurpkWh = contractJson.required("deliveryPrice_eurpkWh").doubleValue();
                        double feedinPrice_eurpkWh = contractJson.required("feedinPrice_eurpkWh").doubleValue();
                        v_contractDelivery = new J_DeliveryContract(
                                contractScope,
                                deliveryContractType,
                                OL_EnergyCarriers.ELECTRICITY,
                                deliveryPrice_eurpkWh,
                                feedinPrice_eurpkWh,
                                annualFee_eur
                        );
                        // traceln("Delivery contract: " + v_contractDelivery);
                        c_actorContracts.add(v_contractDelivery);
                        break;
                    case TRANSPORT:
                        OL_TransportContractType transportContractType =
                                OL_TransportContractType.valueOf(contractJson.get("transportContractType").textValue());
                        double bandwidthTreshold_kW = contractJson.path("bandwidthTreshold_kW").doubleValue();
                        double bandwidthTariff_eurpkWh = contractJson.path("bandwidthTariff_eurpkWh").doubleValue();
                        v_contractTransport = new J_TransportContract(
                                contractScope,
                                transportContractType,
                                energyCarrier,
                                bandwidthTreshold_kW,
                                bandwidthTariff_eurpkWh,
                                annualFee_eur
                        );
                        c_actorContracts.add(v_contractTransport);
                        break;
                    case CONNECTION:
                        OL_ConnectionContractType connectionContractType =
                                OL_ConnectionContractType.valueOf(contractJson
                            .required("connectionContractType")
                            .textValue()
                        );
                        // traceln("Initializing connection contract with ConnectionContractType: " +
                        // connectionContractType);
                        double nfATOstart_h = contractJson.path("nfATO_starttime_h").doubleValue();
                        double nfATOend_h = contractJson.path("nfATO_endtime_h").doubleValue();
                        double nfATOcapacity_kW = contractJson.path("nfATO_capacity_kW").doubleValue();
                        v_contractConnection = new J_ConnectionContract(
                                contractScope,
                                connectionContractType,
                                energyCarrier,
                                nfATOstart_h,
                                nfATOend_h,
                                nfATOcapacity_kW,
                                annualFee_eur
                        );
                        c_actorContracts.add(v_contractConnection);
                        break;
                    case TAX:
                        double taxDelivery_eurpkWh = contractJson.required("taxDelivery_eurpkWh").doubleValue();
                        double taxFeedin_eurpkWh = contractJson.required("taxFeedin_eurpkWh").doubleValue();
                        double proportionalTax_pct = contractJson.required("proportionalTax_pct").doubleValue();
                        v_contractTax = new J_TaxContract(
                                contractScope,
                                OL_EnergyCarriers.ELECTRICITY,
                                taxDelivery_eurpkWh,
                                taxFeedin_eurpkWh,
                                proportionalTax_pct,
                                annualFee_eur
                        );
                        c_actorContracts.add(v_contractTax);
                        break;
                    default:
                        break;
                }
                // } else if (energyCarrier.equals(OL_EnergyCarriers.METHANE)){
            } else {
                switch (contractService) {
                    case DELIVERY:
                        OL_DeliveryContractType deliveryContractType =
                                OL_DeliveryContractType.valueOf(contractJson
                            .required("deliveryContractType")
                            .textValue()
                        );
                        double deliveryPrice_eurpkWh = contractJson.required("deliveryPrice_eurpkWh").doubleValue();
                        double feedinPrice_eurpkWh = contractJson.required("feedinPrice_eurpkWh").doubleValue();
                        J_DeliveryContract contractDelivery = new J_DeliveryContract(
                                contractScope,
                                deliveryContractType,
                                energyCarrier,
                                deliveryPrice_eurpkWh,
                                feedinPrice_eurpkWh,
                                annualFee_eur
                        );
                        // traceln("Delivery contract: " + v_contractDelivery);
                        c_actorContracts.add(contractDelivery);
                        // String contractScope = (String)l.get( "contractScope" );
                        mySupplier = findFirst(energyModel.pop_energySuppliers, p -> p.p_actorID.equals(contractScope));
                        if (mySupplier != null) {
                            ((EnergySupplier) mySupplier).f_connectToChild(this);
                        } else {
                            mySupplier = findFirst(energyModel.pop_energyCoops, p -> p.p_actorID.equals(contractScope));
                            if (mySupplier != null) {
                                ((EnergyCoop) mySupplier).f_connectToChild(this, energyCarrier);
                                // p_CoopParent = (EnergyCoop)mySupplier;
                            }
                        }
                        // traceln("Methane supplier: " + contractScope + " for actor " + p_actorID );
                        if (mySupplier != null) {
                            // energySupplier.connectTo(mySupplier);
                            if (energyCarrier == OL_EnergyCarriers.METHANE) {
                                p_methaneSupplier = mySupplier;
                                methaneDeliveryPrice_eurpkWh = deliveryPrice_eurpkWh;
                            } else if (energyCarrier == OL_EnergyCarriers.HYDROGEN) {
                                p_hydrogenSupplier = mySupplier;
                                hydrogenDeliveryPrice_eurpkWh = deliveryPrice_eurpkWh;
                            } else if (energyCarrier == OL_EnergyCarriers.HEAT) {
                                p_heatSupplier = mySupplier;
                                heatDeliveryPrice_eurpkWh = deliveryPrice_eurpkWh;
                            }
                            // traceln("MethaneSupplier " + mySupplier);
                            // energySupplier.f_connectToChild(this);
                        } else {
                            traceln(
                                    "Connection owner --> f_connectToParentActor --> "
                                    + energyCarrier
                                    + " supplier not found, this should not be happening"
                            );
                        }
                        break;
                    case TAX:
                        double DeliveryTax_eurpkWh = contractJson.required("taxDelivery_eurpkWh").doubleValue();
                        double taxFeedin_eurpkWh = contractJson.required("taxFeedin_eurpkWh").doubleValue();
                        double VAT_pct = contractJson.required("proportionalTax_pct").doubleValue();
                        J_TaxContract contractTax = new J_TaxContract(
                                contractScope,
                                energyCarrier,
                                DeliveryTax_eurpkWh,
                                taxFeedin_eurpkWh,
                                VAT_pct,
                                annualFee_eur
                        );
                        c_actorContracts.add(contractTax);
                        if (energyCarrier == OL_EnergyCarriers.METHANE) {
                            methaneDeliveryTax_eurpkWh = DeliveryTax_eurpkWh;
                            methaneVAT_pct = VAT_pct;
                        } else if (energyCarrier == OL_EnergyCarriers.HYDROGEN) {
                            hydrogenDeliveryTax_eurpkWh = DeliveryTax_eurpkWh;
                            hydrogenVAT_pct = VAT_pct;
                        } else if (energyCarrier == OL_EnergyCarriers.HEAT) {
                            heatVAT_pct = VAT_pct;
                        }
                        break;
                    case CONNECTION:
                        OL_ConnectionContractType connectionContractType =
                                OL_ConnectionContractType.valueOf(contractJson
                            .required("connectionContractType")
                            .textValue()
                        );
                        J_ConnectionContract contractConnection =
                                new J_ConnectionContract(
                                        contractScope,
                                        connectionContractType,
                                        energyCarrier,
                                        0.0,
                                        0.0,
                                        0.0,
                                        annualFee_eur
                        );
                        c_actorContracts.add(contractConnection);
                        break;
                    case TRANSPORT:
                        OL_TransportContractType transportContractType =
                                OL_TransportContractType.valueOf(contractJson
                            .required("transportContractType")
                            .textValue()
                        );
                        double bandwidthTreshold_kW = contractJson.path("bandwidthTreshold_kW").doubleValue();
                        double bandwidthTariff_eurpkWh = contractJson.path("bandwidthTariff_eurpkWh").doubleValue();
                        J_TransportContract contractTransport = new J_TransportContract(
                                contractScope,
                                transportContractType,
                                energyCarrier,
                                bandwidthTreshold_kW,
                                bandwidthTariff_eurpkWh,
                                annualFee_eur
                        );
                        c_actorContracts.add(contractTransport);
                        break;
                    default:
                        traceln("Unrecognized contract type!");
                        break;
                }
            }
        }
        // Calculate nett gas and hydrogen price
        v_methanePrice_eurpkWh = (methaneDeliveryPrice_eurpkWh + methaneDeliveryTax_eurpkWh) * (1 + methaneVAT_pct);
        v_hydrogenPrice_eurpkWh = (hydrogenDeliveryPrice_eurpkWh + hydrogenDeliveryTax_eurpkWh) * (1
                + hydrogenVAT_pct);
        v_heatPrice_eurpkWh = (heatDeliveryPrice_eurpkWh + heatDeliveryTax_eurpkWh) * (1 + heatVAT_pct);
        /*} else if (energyCarrier.equals(OL_EnergyCarriers.HYDROGEN)){
    	switch( contractService ) {
    		case DELIVERY:
    			OL_DeliveryContractType deliveryContractType = OL_DeliveryContractType.valueOf((String)l.get("deliveryContractType"));
    			double deliveryPrice_eurpkWh = (double)l.get("deliveryPrice_eurpkWh");
    			double feedinPrice_eurpkWh = (double)l.get("feedinPrice_eurpkWh");
    			v_contractDelivery = new J_DeliveryContract(contractScope, deliveryContractType, OL_EnergyCarriers.HYDROGEN, deliveryPrice_eurpkWh, feedinPrice_eurpkWh);
    			//traceln("Delivery contract: " + v_contractDelivery);
    			c_actorContracts.add(v_contractDelivery);
    			mySupplier = findFirst(main.pop_energySuppliers, p->p.p_actorID.equals(contractScope)) ;
    			if (mySupplier != null) {
    				((EnergySupplier)mySupplier).f_connectToChild(this);
    			} else {
    				mySupplier = findFirst(main.pop_energyCoops, p->p.p_actorID.equals(contractScope)) ;
    				if (mySupplier != null) {
    					((EnergyCoop)mySupplier).f_connectToChild(this,OL_EnergyCarriers.HYDROGEN);
    					//p_CoopParent = (EnergyCoop)mySupplier;
    				}
    			}
    			if (mySupplier != null) {
    				//energySupplier.connectTo(mySupplier);
    				p_hydrogenSupplier = mySupplier;
    				//energySupplier.f_connectToChild(this);
    			} else {
    				traceln("Connection owner --> f_connectToParentActor --> hydrogen supplier not found, this should not be happening");
    			}
    		break;
    		case TAX:
    			hydrogenDeliveryTax_eurpkWh = (double)l.get("taxDelivery_eurpkWh");
    			//double taxFeedin_eurpkWh = (double)l.get("taxFeedin_eurpkWh");
    			hydrogenVAT_pct = (double)l.get("proportionalTax_pct");
    			v_contractTax = new J_TaxContract(contractScope, OL_EnergyCarriers.HYDROGEN, hydrogenDeliveryTax_eurpkWh, 0, hydrogenVAT_pct);
    			c_actorContracts.add(v_contractTax);
    		break;
    		default:

    		break;
    	}
    } else if (energyCarrier.equals(OL_EnergyCarriers.HEAT)){
    	switch( contractService ) {
    		case DELIVERY:
    			heatDeliveryPrice_eurpkWh = (double)l.get("deliveryPrice_eurpkWh");
    			mySupplier = findFirst(main.pop_energySuppliers, p->p.p_actorID.equals(contractScope)) ;
    			if (mySupplier != null) {
    				((EnergySupplier)mySupplier).f_connectToChild(this);
    			} else {
    				mySupplier = findFirst(main.pop_energyCoops, p->p.p_actorID.equals(contractScope)) ;
    				if (mySupplier != null) {
    					((EnergyCoop)mySupplier).f_connectToChild(this,OL_EnergyCarriers.HYDROGEN);
    					//p_CoopParent = (EnergyCoop)mySupplier;
    				}
    			}
    			if (mySupplier != null) {
    				//energySupplier.connectTo(mySupplier);
    				p_hydrogenSupplier = mySupplier;
    				//energySupplier.f_connectToChild(this);
    			} else {
    				traceln("Connection owner --> f_connectToParentActor --> heat supplier not found, this should not be happening");
    			}
    		break;
    		case TAX:
    			hydrogenDeliveryTax_eurpkWh = (double)l.get("taxDelivery_eurpkWh");
    			//double taxFeedin_eurpkWh = (double)l.get("taxFeedin_eurpkWh");
    			hydrogenVAT_pct = (double)l.get("proportionalTax_pct");
    		break;
    		default:

    		break;
    	}
    }*/
    }

    public void f_initialize(J_TimeParameters timeParameters) {
        double cumulativeContractedDeliveryCapacity_kW = 0;
        double cumulativeContractedFeedinCapacity_kW = 0;
        boolean cumulativeContractedDeliveryCapacityKnown = true;
        boolean cumulativeContractedFeedinCapacityKnown = true;

        v_liveData.activeEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        v_liveData.activeProductionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        v_liveData.activeConsumptionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        v_liveData.assetsMetaData.activeAssetFlows.clear();
        v_liveConnectionMetaData.setCapacities_kW(0, 0, 0);
        // Get energy carriers and capacities boolean
        for (GridConnection GC : c_memberGridConnections) {
            if (GC.v_isActive) {
                cumulativeContractedDeliveryCapacity_kW += GC.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW();
                cumulativeContractedFeedinCapacity_kW += GC.v_liveConnectionMetaData.getContractedFeedinCapacity_kW();
                v_liveData.activeEnergyCarriers.addAll(GC.v_liveData.activeEnergyCarriers);
                v_liveData.activeProductionEnergyCarriers.addAll(GC.v_liveData.activeProductionEnergyCarriers);
                v_liveData.activeConsumptionEnergyCarriers.addAll(GC.v_liveData.activeConsumptionEnergyCarriers);
                v_liveData.assetsMetaData.activeAssetFlows.addAll(GC.v_liveData.assetsMetaData.activeAssetFlows);

                if (!GC.v_liveConnectionMetaData.getContractedDeliveryCapacityKnown()) {
                    cumulativeContractedDeliveryCapacityKnown = false;
                }

                if (!GC.v_liveConnectionMetaData.getContractedFeedinCapacityKnown()) {
                    cumulativeContractedFeedinCapacityKnown = false;
                }
            }
        }
        // For coops this value does not make sense, but is mandatory for the model currently so just
        // get the max of the 2 contracted.
        double physicalCapacity_kW = max(cumulativeContractedDeliveryCapacity_kW, cumulativeContractedFeedinCapacity_kW);
        // Set connection values
        v_liveConnectionMetaData.setCapacities_kW(
                cumulativeContractedDeliveryCapacity_kW,
                cumulativeContractedFeedinCapacity_kW,
                physicalCapacity_kW
        );
        v_liveConnectionMetaData.setCapacitiesKnown(
                cumulativeContractedDeliveryCapacityKnown,
                cumulativeContractedFeedinCapacityKnown,
                false
        );
        // Installed PV, wind and battery totals of the active members, like the capacities above
        f_getTotalInstalledCapacityOfAssets_live();

        acc_totalOwnElectricityProduction_kW =
                new ZeroAccumulator(true, timeParameters.getTimeStep_h(), 8760, timeParameters.getTimeStep_h());
        acc_totalCustomerDelivery_kW =
                new ZeroAccumulator(true, timeParameters.getTimeStep_h(), 8760, timeParameters.getTimeStep_h());
        acc_totalCustomerFeedIn_kW =
                new ZeroAccumulator(true, timeParameters.getTimeStep_h(), 8760, timeParameters.getTimeStep_h());
        // ========== LIVE WEEK DATASETS ==========//
        v_liveData.dsm_liveDemand_kW.createEmptyDataSets(
                v_liveData.activeConsumptionEnergyCarriers,
                roundToInt(168 / timeParameters.getTimeStep_h())
        );
        v_liveData.dsm_liveSupply_kW.createEmptyDataSets(
                v_liveData.activeProductionEnergyCarriers,
                roundToInt(168 / timeParameters.getTimeStep_h())
        );
        v_liveData.dsm_liveAssetFlows_kW.createEmptyDataSets(
                v_liveData.assetsMetaData.activeAssetFlows,
                roundToInt(168 / timeParameters.getTimeStep_h())
        );
        // 0.2
        v_lowPassFactor_fr = min(1, 0.8 * 1.2 * timeParameters.getTimeStep_h());
    }

    public void f_updateIncentives() {
        v_electricitySurplusLowPassed_kW += v_lowPassFactor_fr * (v_electricitySurplus_kW - v_electricitySurplusLowPassed_kW);
        /* if (v_contractDelivery.deliveryContractType==OL_DeliveryContractType.ELECTRICITY_VARIABLE) {
    	if (p_electricitySupplier instanceof EnergySupplier) {
    		v_electricityVariablePrice_eurpkWh = ((EnergySupplier)p_electricitySupplier).f_getVariableEnergyPrice();
    	} else if (p_electricitySupplier instanceof EnergyCoop) {
    		v_electricityVariablePrice_eurpkWh = ((EnergyCoop)p_electricitySupplier).f_getVariableEnergyPrice();
    	}
    }

    f_setElectricityPriceBands(); */
        // temporarily disabled!!
    }

    void f_updateLiveDataSets(J_TimeVariables timeVariables) {
        v_liveData.addTimeStep(
                timeVariables.getAnyLogicTime_h(),
                fm_currentBalanceFlows_kW,
                fm_currentConsumptionFlows_kW,
                fm_currentProductionFlows_kW,
                fm_currentAssetFlows_kW,
                v_currentPrimaryEnergyProduction_kW,
                v_currentFinalEnergyConsumption_kW,
                v_currentPrimaryEnergyProductionHeatpumps_kW,
                v_currentEnergyCurtailed_kW,
                v_batteryStoredEnergy_kWh / 1000
        );
    }

    private void f_collectGridConnectionRapidRunData() {
        // Make collective profiles, electricity per timestep, other energy carriers per day!
        for (GridConnection gc : c_memberGridConnections) {
            if (gc.v_isActive) {
                // Totals
                v_rapidRunData.am_totalBalanceAccumulators_kW.add(gc.v_rapidRunData.am_totalBalanceAccumulators_kW);
                v_rapidRunData.am_totalHeatFromEnergyCarrier_kW.add(gc.v_rapidRunData.am_totalHeatFromEnergyCarrier_kW);
                v_rapidRunData.am_totalConsumptionForHeating_kW.add(gc.v_rapidRunData.am_totalConsumptionForHeating_kW);
                v_rapidRunData.am_dailyAverageConsumptionAccumulators_kW.add(
                        gc.v_rapidRunData.am_dailyAverageConsumptionAccumulators_kW
                );
                v_rapidRunData.am_dailyAverageProductionAccumulators_kW.add(
                        gc.v_rapidRunData.am_dailyAverageProductionAccumulators_kW
                );
                v_rapidRunData.acc_dailyAverageEnergyProduction_kW.add(
                        gc.v_rapidRunData.acc_dailyAverageEnergyProduction_kW
                );
                v_rapidRunData.acc_dailyAverageFinalEnergyConsumption_kW.add(
                        gc.v_rapidRunData.acc_dailyAverageFinalEnergyConsumption_kW
                );
                v_rapidRunData.acc_totalEnergyCurtailed_kW.add(gc.v_rapidRunData.acc_totalEnergyCurtailed_kW);
                v_rapidRunData.acc_totalPrimaryEnergyProductionHeatpumps_kW.add(
                        gc.v_rapidRunData.acc_totalPrimaryEnergyProductionHeatpumps_kW
                );
                v_rapidRunData.am_assetFlowsAccumulators_kW.add(gc.v_rapidRunData.am_assetFlowsAccumulators_kW);
                // Daytime
                v_rapidRunData.acc_daytimeElectricityConsumption_kW.add(
                        gc.v_rapidRunData.acc_daytimeElectricityConsumption_kW
                );
                v_rapidRunData.acc_daytimeElectricityProduction_kW.add(
                        gc.v_rapidRunData.acc_daytimeElectricityProduction_kW
                );
                v_rapidRunData.acc_daytimeEnergyProduction_kW.add(gc.v_rapidRunData.acc_daytimeEnergyProduction_kW);
                v_rapidRunData.acc_daytimeFinalEnergyConsumption_kW.add(
                        gc.v_rapidRunData.acc_daytimeFinalEnergyConsumption_kW
                );
                v_rapidRunData.am_daytimeImports_kW.add(gc.v_rapidRunData.am_daytimeImports_kW);
                v_rapidRunData.am_daytimeExports_kW.add(gc.v_rapidRunData.am_daytimeExports_kW);
                v_rapidRunData.am_daytimeHeatFromEnergyCarrier_kW.add(
                        gc.v_rapidRunData.am_daytimeHeatFromEnergyCarrier_kW
                );
                v_rapidRunData.am_daytimeConsumptionForHeating_kW.add(
                        gc.v_rapidRunData.am_daytimeConsumptionForHeating_kW
                );
                v_rapidRunData.acc_daytimePrimaryEnergyProductionHeatpumps_kW.add(
                        gc.v_rapidRunData.acc_daytimePrimaryEnergyProductionHeatpumps_kW
                );
                v_rapidRunData.am_assetFlowsDaytime_kW.add(gc.v_rapidRunData.am_assetFlowsDaytime_kW);
                // Weekend
                v_rapidRunData.acc_weekendElectricityConsumption_kW.add(
                        gc.v_rapidRunData.acc_weekendElectricityConsumption_kW
                );
                v_rapidRunData.acc_weekendElectricityProduction_kW.add(
                        gc.v_rapidRunData.acc_weekendElectricityProduction_kW
                );
                v_rapidRunData.acc_weekendEnergyProduction_kW.add(gc.v_rapidRunData.acc_weekendEnergyProduction_kW);
                v_rapidRunData.acc_weekendFinalEnergyConsumption_kW.add(
                        gc.v_rapidRunData.acc_weekendFinalEnergyConsumption_kW
                );
                v_rapidRunData.am_weekendImports_kW.add(gc.v_rapidRunData.am_weekendImports_kW);
                v_rapidRunData.am_weekendExports_kW.add(gc.v_rapidRunData.am_weekendExports_kW);
                v_rapidRunData.am_weekendHeatFromEnergyCarrier_kW.add(
                        gc.v_rapidRunData.am_weekendHeatFromEnergyCarrier_kW
                );
                v_rapidRunData.am_weekendConsumptionForHeating_kW.add(
                        gc.v_rapidRunData.am_weekendConsumptionForHeating_kW
                );
                v_rapidRunData.acc_weekendPrimaryEnergyProductionHeatpumps_kW.add(
                        gc.v_rapidRunData.acc_weekendPrimaryEnergyProductionHeatpumps_kW
                );
                v_rapidRunData.am_assetFlowsWeekend_kW.add(gc.v_rapidRunData.am_assetFlowsWeekend_kW);
                // Summerweek
                v_rapidRunData.am_summerWeekBalanceAccumulators_kW.add(
                        gc.v_rapidRunData.am_summerWeekBalanceAccumulators_kW
                );
                v_rapidRunData.am_summerWeekConsumptionAccumulators_kW.add(
                        gc.v_rapidRunData.am_summerWeekConsumptionAccumulators_kW
                );
                v_rapidRunData.am_summerWeekProductionAccumulators_kW.add(
                        gc.v_rapidRunData.am_summerWeekProductionAccumulators_kW
                );
                v_rapidRunData.am_summerWeekHeatFromEnergyCarrier_kW.add(
                        gc.v_rapidRunData.am_summerWeekHeatFromEnergyCarrier_kW
                );
                v_rapidRunData.am_summerWeekConsumptionForHeating_kW.add(
                        gc.v_rapidRunData.am_summerWeekConsumptionForHeating_kW
                );
                v_rapidRunData.acc_summerWeekEnergyProduction_kW.add(
                        gc.v_rapidRunData.acc_summerWeekEnergyProduction_kW
                );
                v_rapidRunData.acc_summerWeekFinalEnergyConsumption_kW.add(
                        gc.v_rapidRunData.acc_summerWeekFinalEnergyConsumption_kW
                );
                v_rapidRunData.acc_summerWeekEnergyCurtailed_kW.add(gc.v_rapidRunData.acc_summerWeekEnergyCurtailed_kW);
                v_rapidRunData.acc_summerWeekPrimaryEnergyProductionHeatpumps_kW.add(
                        gc.v_rapidRunData.acc_summerWeekPrimaryEnergyProductionHeatpumps_kW
                );
                v_rapidRunData.am_assetFlowsSummerWeek_kW.add(gc.v_rapidRunData.am_assetFlowsSummerWeek_kW);
                // Winterweek
                v_rapidRunData.am_winterWeekBalanceAccumulators_kW.add(
                        gc.v_rapidRunData.am_winterWeekBalanceAccumulators_kW
                );
                v_rapidRunData.am_winterWeekConsumptionAccumulators_kW.add(
                        gc.v_rapidRunData.am_winterWeekConsumptionAccumulators_kW
                );
                v_rapidRunData.am_winterWeekProductionAccumulators_kW.add(
                        gc.v_rapidRunData.am_winterWeekProductionAccumulators_kW
                );
                v_rapidRunData.am_winterWeekHeatFromEnergyCarrier_kW.add(
                        gc.v_rapidRunData.am_winterWeekHeatFromEnergyCarrier_kW
                );
                v_rapidRunData.am_winterWeekConsumptionForHeating_kW.add(
                        gc.v_rapidRunData.am_winterWeekConsumptionForHeating_kW
                );
                v_rapidRunData.acc_winterWeekEnergyProduction_kW.add(
                        gc.v_rapidRunData.acc_winterWeekEnergyProduction_kW
                );
                v_rapidRunData.acc_winterWeekFinalEnergyConsumption_kW.add(
                        gc.v_rapidRunData.acc_winterWeekFinalEnergyConsumption_kW
                );
                v_rapidRunData.acc_winterWeekEnergyCurtailed_kW.add(gc.v_rapidRunData.acc_winterWeekEnergyCurtailed_kW);
                v_rapidRunData.acc_winterWeekPrimaryEnergyProductionHeatpumps_kW.add(
                        gc.v_rapidRunData.acc_winterWeekPrimaryEnergyProductionHeatpumps_kW
                );
                v_rapidRunData.am_assetFlowsWinterWeek_kW.add(gc.v_rapidRunData.am_assetFlowsWinterWeek_kW);
            }
        }
        // This is only true because we have no customers and only members of the Coop for this
        // implementation
        acc_totalOwnElectricityProduction_kW = v_rapidRunData.am_dailyAverageProductionAccumulators_kW.get(
                OL_EnergyCarriers.ELECTRICITY
        );
        // acc_summerWeekOwnElectricityProduction_kW =
        // am_summerWeekProductionAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY);
        // acc_winterWeekOwnElectricityProduction_kW =
        // am_winterWeekProductionAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY);
        // Calculate cumulative asset capacities
        f_getTotalInstalledCapacityOfAssets_rapidRun();
    }

    public void f_initializeCustomCoop(List<GridConnection> gcList, J_TimeParameters timeParameters) {
        c_memberGridConnections.addAll(gcList);
        // Basic initialization
        f_initialize(timeParameters);
        // Collect live datasets
        f_collectGridConnectionLiveData();

        boolean allGCHaveRapidRun = true;
        boolean allGCHaveOriginalRapidRun = true;
        for (GridConnection GC : c_memberGridConnections) {
            if (GC.v_rapidRunData == null && GC.v_isActive) {
                allGCHaveRapidRun = false;
            }
            if (GC.v_originalRapidRunData == null && GC.v_isActive) {
                allGCHaveOriginalRapidRun = false;
            }
            if (!allGCHaveRapidRun && !allGCHaveOriginalRapidRun) {
                break;
            }
        }

        if (allGCHaveRapidRun) {
            // Create rapid run data class used to store combined values of the members
            f_createAndInitializeRapidRunDataClass(timeParameters);
            // Collect current totals
            f_collectGridConnectionRapidRunData();
            // Calculate KPIs
            f_calculateKPIs();
        }

        if (allGCHaveOriginalRapidRun) {
            // Create rapid run data class used to store combined values of the members
            f_createAndInitializeOriginalRapidRunDataClass(timeParameters);
            // Collect current totals
            f_collectGridConnectionOriginalRapidRunData();
            // Calculate orignial KPIs
            f_getOriginalCumulativeIndividualGCValues();
        }
    }

    void f_getCumulativeIndividualGCValues() {
        // Self consumption and sufficiency
        v_cumulativeIndividualSelfconsumptionElectricity_MWh = 0;
        v_cumulativeIndividualSelfconsumptionElectricity_fr = 0;
        v_cumulativeIndividualSelfSufficiencyElectricity_fr = 0;

        v_cumulativeIndividualSelfconsumptionEnergy_MWh = 0;
        v_cumulativeIndividualSelfconsumptionEnergy_fr = 0;
        v_cumulativeIndividualSelfSufficiencyEnergy_fr = 0;
        // Max peaks
        v_cumulativeIndividualPeakDelivery_kW = 0;
        v_cumulativeIndividualPeakFeedin_kW = 0;

        v_cumulativeIndividualPeakDeliveryOriginal_kW = 0;
        v_cumulativeIndividualPeakFeedinOriginal_kW = 0;
        // Loop over membered grid connections
        for (GridConnection GC : c_memberGridConnections) {
            if (GC.v_isActive) {
                // Add self consumption of gc individually
                v_cumulativeIndividualSelfconsumptionElectricity_MWh += GC.v_rapidRunData.getTotalElectricitySelfConsumed_MWh();
                v_cumulativeIndividualSelfconsumptionEnergy_MWh += GC.v_rapidRunData.getTotalEnergySelfConsumed_MWh();
                // Add all peaks for member grid connections
                v_cumulativeIndividualPeakDelivery_kW += GC.v_rapidRunData.getPeakDelivery_kW();
                v_cumulativeIndividualPeakFeedin_kW += GC.v_rapidRunData.getPeakFeedin_kW();

                if (v_originalRapidRunData != null && GC.v_originalRapidRunData != null) {
                    v_cumulativeIndividualPeakDeliveryOriginal_kW += GC.v_originalRapidRunData.getPeakDelivery_kW();
                    v_cumulativeIndividualPeakFeedinOriginal_kW += GC.v_originalRapidRunData.getPeakFeedin_kW();
                }
            }
        }
        // Add all max peaks of GC
        // Do this also for the 'child' coops
        for (Agent a : c_coopMembers) {
            // Take 'behind the meter' production and consumption!
            if (a instanceof EnergyCoop) {
                EnergyCoop EC = (EnergyCoop) a;
                EC.f_getCumulativeIndividualGCValues();
                v_cumulativeIndividualSelfconsumptionElectricity_MWh += EC.v_cumulativeIndividualSelfconsumptionElectricity_MWh;
                v_cumulativeIndividualPeakDelivery_kW += EC.v_cumulativeIndividualPeakDelivery_kW;
                v_cumulativeIndividualPeakFeedin_kW += EC.v_cumulativeIndividualPeakFeedin_kW;

                if (v_originalRapidRunData != null && EC.v_originalRapidRunData != null) {
                    v_cumulativeIndividualPeakDeliveryOriginal_kW += EC.v_cumulativeIndividualPeakDeliveryOriginal_kW;
                    v_cumulativeIndividualPeakFeedinOriginal_kW += EC.v_cumulativeIndividualPeakFeedinOriginal_kW;
                }
            }
        }

        v_cumulativeIndividualSelfconsumptionElectricity_fr = v_rapidRunData.getTotalElectricityProduced_MWh() > 0
                ? v_cumulativeIndividualSelfconsumptionElectricity_MWh / v_rapidRunData.getTotalElectricityProduced_MWh()
                : 0;
        v_cumulativeIndividualSelfSufficiencyElectricity_fr = v_rapidRunData.getTotalElectricityConsumed_MWh() > 0
                ? v_cumulativeIndividualSelfconsumptionElectricity_MWh / v_rapidRunData.getTotalElectricityConsumed_MWh()
                : 0;

        v_cumulativeIndividualSelfconsumptionEnergy_fr = v_rapidRunData.getTotalEnergyProduced_MWh() > 0
                ? v_cumulativeIndividualSelfconsumptionEnergy_MWh / v_rapidRunData.getTotalEnergyProduced_MWh()
                : 0;
        v_cumulativeIndividualSelfSufficiencyEnergy_fr = v_rapidRunData.getTotalEnergyConsumed_MWh() > 0
                ? v_cumulativeIndividualSelfconsumptionEnergy_MWh / v_rapidRunData.getTotalEnergyConsumed_MWh()
                : 0;
    }

    void f_getTotalInstalledCapacityOfAssets_rapidRun() {
        // Collect rapid run asset totals
        v_rapidRunData.assetsMetaData.totalInstalledWindPower_kW = 0.0;
        v_rapidRunData.assetsMetaData.totalInstalledPVPower_kW = 0.0;
        v_rapidRunData.assetsMetaData.totalInstalledBatteryStorageCapacity_MWh = 0.0;
        // Add all battery storage capacities of gc
        for (GridConnection GC : c_memberGridConnections) {
            if (GC.v_isActive) {
                v_rapidRunData.assetsMetaData.totalInstalledWindPower_kW += GC.v_rapidRunData.assetsMetaData.totalInstalledWindPower_kW;
                v_rapidRunData.assetsMetaData.totalInstalledPVPower_kW += GC.v_rapidRunData.assetsMetaData.totalInstalledPVPower_kW;
                v_rapidRunData.assetsMetaData.totalInstalledBatteryStorageCapacity_MWh += GC.v_rapidRunData.assetsMetaData.totalInstalledBatteryStorageCapacity_MWh;
            }
        }
        // Do this also for the 'child' coops
        for (Agent a : c_coopMembers) {
            // Take 'behind the meter' production and consumption!
            if (a instanceof EnergyCoop) {
                EnergyCoop EC = (EnergyCoop) a;
                EC.f_getTotalInstalledCapacityOfAssets_rapidRun();
                v_rapidRunData.assetsMetaData.totalInstalledWindPower_kW += EC.v_rapidRunData.assetsMetaData.totalInstalledWindPower_kW;
                v_rapidRunData.assetsMetaData.totalInstalledPVPower_kW += EC.v_rapidRunData.assetsMetaData.totalInstalledPVPower_kW;
                v_rapidRunData.assetsMetaData.totalInstalledBatteryStorageCapacity_MWh += EC.v_rapidRunData.assetsMetaData.totalInstalledBatteryStorageCapacity_MWh;
            }
        }
    }

    HashSet<GridConnection> f_getAllChildMemberGridConnections_recursion(
            HashSet<GridConnection> allMemberGridConnections
    ) {
        // Add to collection
        allMemberGridConnections.addAll(this.c_memberGridConnections);
        // Recursive loop (repeat this function till bottom)
        List<Actor> childCoops = findAll(c_coopMembers, coopMember -> coopMember instanceof EnergyCoop);

        if (childCoops.size() == 0) {
            return allMemberGridConnections;
        } else {
            for (Agent childCoop : childCoops) {
                ((EnergyCoop) childCoop).f_getAllChildMemberGridConnections_recursion(allMemberGridConnections);
            }
            return allMemberGridConnections;
        }
    }

    HashSet<GridConnection> f_getAllChildCustomerGridConnections_recursion(
            HashSet<GridConnection> allCustomerGridConnections
    ) {
        // Add to collection
        allCustomerGridConnections.addAll(this.c_customerGridConnections);
        // Recursive loop (repeat this function till bottom)
        List<Actor> childCoops = findAll(c_coopCustomers, coopCustomer -> coopCustomer instanceof EnergyCoop);
        if (childCoops.size() == 0) {
            return allCustomerGridConnections;
        } else {
            for (Agent childCoop : childCoops) {
                ((EnergyCoop) childCoop).f_getAllChildCustomerGridConnections_recursion(allCustomerGridConnections);
            }
            return allCustomerGridConnections;
        }
    }

    void f_rapidRunDataLogging(J_TimeVariables timeVariables) {
        // EnergyCoop specific
        acc_totalOwnElectricityProduction_kW.addStep(v_currentOwnElectricityProduction_kW);
        acc_totalCustomerDelivery_kW.addStep(v_currentCustomerDelivery_kW);
        acc_totalCustomerFeedIn_kW.addStep(v_currentCustomerFeedIn_kW);
        // Run rapid data logging
        v_rapidRunData.addTimeStep(
                fm_currentBalanceFlows_kW,
                fm_currentConsumptionFlows_kW,
                fm_currentProductionFlows_kW,
                fm_heatFromEnergyCarrier_kW,
                fm_consumptionForHeating_kW,
                fm_currentAssetFlows_kW,
                v_currentPrimaryEnergyProduction_kW,
                v_currentFinalEnergyConsumption_kW,
                v_currentPrimaryEnergyProductionHeatpumps_kW,
                v_currentEnergyCurtailed_kW,
                v_batteryStoredEnergy_kWh / 1000,
                timeVariables
        );
    }

    void f_getTotalInstalledCapacityOfAssets_live() {
        // Collect live asset totals
        v_liveAssetsMetaData.totalInstalledWindPower_kW = 0.0;
        v_liveAssetsMetaData.totalInstalledPVPower_kW = 0.0;
        v_liveAssetsMetaData.totalInstalledBatteryStorageCapacity_MWh = 0.0;
        // Add all battery storage capacities of gc
        for (GridConnection GC : c_memberGridConnections) {
            if (GC.v_isActive) {
                v_liveAssetsMetaData.totalInstalledWindPower_kW += GC.v_liveAssetsMetaData.totalInstalledWindPower_kW;
                v_liveAssetsMetaData.totalInstalledPVPower_kW += GC.v_liveAssetsMetaData.totalInstalledPVPower_kW;
                v_liveAssetsMetaData.totalInstalledBatteryStorageCapacity_MWh += GC.v_liveAssetsMetaData.totalInstalledBatteryStorageCapacity_MWh;
            }
        }
        // Do this also for the 'child' coops
        for (Agent a : c_coopMembers) {
            // Take 'behind the meter' production and consumption!
            if (a instanceof EnergyCoop) {
                EnergyCoop EC = (EnergyCoop) a;
                EC.f_getTotalInstalledCapacityOfAssets_live();
                v_liveAssetsMetaData.totalInstalledWindPower_kW += EC.v_liveAssetsMetaData.totalInstalledWindPower_kW;
                v_liveAssetsMetaData.totalInstalledPVPower_kW += EC.v_liveAssetsMetaData.totalInstalledPVPower_kW;
                v_liveAssetsMetaData.totalInstalledBatteryStorageCapacity_MWh += EC.v_liveAssetsMetaData.totalInstalledBatteryStorageCapacity_MWh;
            }
        }
    }

    void f_recalculateSOCDataSet_live() {
        double totalInstalledBatteryStorageCapacity_MWh = v_liveAssetsMetaData.totalInstalledBatteryStorageCapacity_MWh;

        double currentSOC = 0;
        int liveWeekSize = v_liveData.data_batteryStoredEnergyLiveWeek_MWh.size();

        for (int i = 0; i < liveWeekSize; i++) {
            if (totalInstalledBatteryStorageCapacity_MWh > 0) {
                currentSOC = v_liveData.data_batteryStoredEnergyLiveWeek_MWh.getY(i) / totalInstalledBatteryStorageCapacity_MWh;
            } else {
                currentSOC = 0;
            }
            v_liveData.data_batterySOC_fr.add(
                    v_liveData.data_batteryStoredEnergyLiveWeek_MWh.getX(i),
                    roundToDecimal(currentSOC, 3)
            );
        }
    }

    void f_createAndInitializeRapidRunDataClass(J_TimeParameters timeParameters) {
        // Create rapid run data class used to collect rapid run data of other gc
        v_rapidRunData = new J_RapidRunData(timeParameters, true);
        v_rapidRunData.assetsMetaData = new J_AssetsMetaData(this);

        EnumSet<OL_EnergyCarriers> activeEnergyCarriers_rapidRun = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        EnumSet<OL_EnergyCarriers> activeConsumptionEnergyCarriers_rapidRun = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        EnumSet<OL_EnergyCarriers> activeProductionEnergyCarriers_rapidRun = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        EnumSet<OL_AssetFlowCategories> activeAssetFlows_rapidRun = EnumSet.noneOf(OL_AssetFlowCategories.class);
        Map<OL_EnergyAssetType, Double> map_numberOfActiveAssets_rapidRun = new HashMap<>();
        Map<OL_EnergyAssetType, Double> map_activeAssetsCapacity_kW_rapidRun = new HashMap<>();
        Map<OL_EnergyAssetType, Double> map_activeAssetsStorageCapacity_kWh_rapidRun = new HashMap<>();
        // Need to do this, for if the sliders have changed, otherwise potential errors/missing data
        boolean storeTotalAssetFlows = true;
        for (GridConnection GC : c_memberGridConnections) {
            if (GC.v_isActive) {
                activeEnergyCarriers_rapidRun.addAll(GC.v_rapidRunData.activeEnergyCarriers);
                activeConsumptionEnergyCarriers_rapidRun.addAll(GC.v_rapidRunData.activeConsumptionEnergyCarriers);
                activeProductionEnergyCarriers_rapidRun.addAll(GC.v_rapidRunData.activeProductionEnergyCarriers);
                activeAssetFlows_rapidRun.addAll(GC.v_rapidRunData.assetsMetaData.activeAssetFlows);
                GC.v_rapidRunData.assetsMetaData
                    .getNumberOfActiveAssetsMap()
                    .forEach((key, value) -> map_numberOfActiveAssets_rapidRun.merge(key, value, Double::sum));
                GC.v_rapidRunData.assetsMetaData
                    .getActiveAssetsCapacityMap()
                    .forEach((key, value) -> map_activeAssetsCapacity_kW_rapidRun.merge(key, value, Double::sum));
                GC.v_rapidRunData.assetsMetaData
                    .getActiveAssetsStorageCapacityMap()
                    .forEach((key, value) -> map_activeAssetsStorageCapacity_kWh_rapidRun.merge(key, value, Double::sum));

                if (GC.v_rapidRunData.getStoreTotalAssetFlows() == false) {
                    storeTotalAssetFlows = false;
                }
            }
        }
        // Adjust StoreTotalAssetFlows accordingly to the member data
        v_rapidRunData.setStoreTotalAssetFlows(storeTotalAssetFlows);
        // For now assumed to stay the same even after slider change: can't see rapid run graphs anyway
        // after slider change
        v_rapidRunData.connectionMetaData = v_liveConnectionMetaData.getClone();
        // Initialize the rapid run data
        v_rapidRunData.initializeAccumulators(
                activeEnergyCarriers_rapidRun,
                activeConsumptionEnergyCarriers_rapidRun,
                activeProductionEnergyCarriers_rapidRun,
                activeAssetFlows_rapidRun
        );
        // Initialize the asset maps
        v_rapidRunData.assetsMetaData.setActiveAssetsInfoMaps(
                map_numberOfActiveAssets_rapidRun,
                map_activeAssetsCapacity_kW_rapidRun,
                map_activeAssetsStorageCapacity_kWh_rapidRun
        );
    }

    public void f_operateAggregatorEnergyManagement(J_TimeVariables timeVariables) {
        if (p_aggregatorEnergyManagement != null) {
            p_aggregatorEnergyManagement.operateAggregatorEnergyManagement(timeVariables);
        }
    }

    private void f_collectGridConnectionOriginalRapidRunData() {
        // Make collective profiles, electricity per timestep, other energy carriers per day!
        for (GridConnection gc : c_memberGridConnections) {
            if (gc.v_isActive) {
                // Totals
                v_originalRapidRunData.am_totalBalanceAccumulators_kW.add(
                        gc.v_originalRapidRunData.am_totalBalanceAccumulators_kW
                );
                v_originalRapidRunData.am_totalHeatFromEnergyCarrier_kW.add(
                        gc.v_originalRapidRunData.am_totalHeatFromEnergyCarrier_kW
                );
                v_originalRapidRunData.am_totalConsumptionForHeating_kW.add(
                        gc.v_originalRapidRunData.am_totalConsumptionForHeating_kW
                );
                v_originalRapidRunData.am_dailyAverageConsumptionAccumulators_kW.add(
                        gc.v_originalRapidRunData.am_dailyAverageConsumptionAccumulators_kW
                );
                v_originalRapidRunData.am_dailyAverageProductionAccumulators_kW.add(
                        gc.v_originalRapidRunData.am_dailyAverageProductionAccumulators_kW
                );
                v_originalRapidRunData.acc_dailyAverageEnergyProduction_kW.add(
                        gc.v_originalRapidRunData.acc_dailyAverageEnergyProduction_kW
                );
                v_originalRapidRunData.acc_dailyAverageFinalEnergyConsumption_kW.add(
                        gc.v_originalRapidRunData.acc_dailyAverageFinalEnergyConsumption_kW
                );
                v_originalRapidRunData.acc_totalEnergyCurtailed_kW.add(
                        gc.v_originalRapidRunData.acc_totalEnergyCurtailed_kW
                );
                v_originalRapidRunData.acc_totalPrimaryEnergyProductionHeatpumps_kW.add(
                        gc.v_originalRapidRunData.acc_totalPrimaryEnergyProductionHeatpumps_kW
                );
                v_originalRapidRunData.am_assetFlowsAccumulators_kW.add(
                        gc.v_originalRapidRunData.am_assetFlowsAccumulators_kW
                );
                // Daytime
                v_originalRapidRunData.acc_daytimeElectricityConsumption_kW.add(
                        gc.v_originalRapidRunData.acc_daytimeElectricityConsumption_kW
                );
                v_originalRapidRunData.acc_daytimeElectricityProduction_kW.add(
                        gc.v_originalRapidRunData.acc_daytimeElectricityProduction_kW
                );
                v_originalRapidRunData.acc_daytimeEnergyProduction_kW.add(
                        gc.v_originalRapidRunData.acc_daytimeEnergyProduction_kW
                );
                v_originalRapidRunData.acc_daytimeFinalEnergyConsumption_kW.add(
                        gc.v_originalRapidRunData.acc_daytimeFinalEnergyConsumption_kW
                );
                v_originalRapidRunData.am_daytimeImports_kW.add(gc.v_originalRapidRunData.am_daytimeImports_kW);
                v_originalRapidRunData.am_daytimeExports_kW.add(gc.v_originalRapidRunData.am_daytimeExports_kW);
                v_originalRapidRunData.am_daytimeHeatFromEnergyCarrier_kW.add(
                        gc.v_originalRapidRunData.am_daytimeHeatFromEnergyCarrier_kW
                );
                v_originalRapidRunData.am_daytimeConsumptionForHeating_kW.add(
                        gc.v_originalRapidRunData.am_daytimeConsumptionForHeating_kW
                );
                v_originalRapidRunData.acc_daytimePrimaryEnergyProductionHeatpumps_kW.add(
                        gc.v_originalRapidRunData.acc_daytimePrimaryEnergyProductionHeatpumps_kW
                );
                v_originalRapidRunData.am_assetFlowsDaytime_kW.add(gc.v_originalRapidRunData.am_assetFlowsDaytime_kW);
                // Weekend
                v_originalRapidRunData.acc_weekendElectricityConsumption_kW.add(
                        gc.v_originalRapidRunData.acc_weekendElectricityConsumption_kW
                );
                v_originalRapidRunData.acc_weekendElectricityProduction_kW.add(
                        gc.v_originalRapidRunData.acc_weekendElectricityProduction_kW
                );
                v_originalRapidRunData.acc_weekendEnergyProduction_kW.add(
                        gc.v_originalRapidRunData.acc_weekendEnergyProduction_kW
                );
                v_originalRapidRunData.acc_weekendFinalEnergyConsumption_kW.add(
                        gc.v_originalRapidRunData.acc_weekendFinalEnergyConsumption_kW
                );
                v_originalRapidRunData.am_weekendImports_kW.add(gc.v_originalRapidRunData.am_weekendImports_kW);
                v_originalRapidRunData.am_weekendExports_kW.add(gc.v_originalRapidRunData.am_weekendExports_kW);
                v_originalRapidRunData.am_weekendHeatFromEnergyCarrier_kW.add(
                        gc.v_originalRapidRunData.am_weekendHeatFromEnergyCarrier_kW
                );
                v_originalRapidRunData.am_weekendConsumptionForHeating_kW.add(
                        gc.v_originalRapidRunData.am_weekendConsumptionForHeating_kW
                );
                v_originalRapidRunData.acc_weekendPrimaryEnergyProductionHeatpumps_kW.add(
                        gc.v_originalRapidRunData.acc_weekendPrimaryEnergyProductionHeatpumps_kW
                );
                v_originalRapidRunData.am_assetFlowsWeekend_kW.add(gc.v_originalRapidRunData.am_assetFlowsWeekend_kW);
                // Summerweek
                v_originalRapidRunData.am_summerWeekBalanceAccumulators_kW.add(
                        gc.v_originalRapidRunData.am_summerWeekBalanceAccumulators_kW
                );
                v_originalRapidRunData.am_summerWeekConsumptionAccumulators_kW.add(
                        gc.v_originalRapidRunData.am_summerWeekConsumptionAccumulators_kW
                );
                v_originalRapidRunData.am_summerWeekProductionAccumulators_kW.add(
                        gc.v_originalRapidRunData.am_summerWeekProductionAccumulators_kW
                );
                v_originalRapidRunData.am_summerWeekHeatFromEnergyCarrier_kW.add(
                        gc.v_originalRapidRunData.am_summerWeekHeatFromEnergyCarrier_kW
                );
                v_originalRapidRunData.am_summerWeekConsumptionForHeating_kW.add(
                        gc.v_originalRapidRunData.am_summerWeekConsumptionForHeating_kW
                );
                v_originalRapidRunData.acc_summerWeekEnergyProduction_kW.add(
                        gc.v_originalRapidRunData.acc_summerWeekEnergyProduction_kW
                );
                v_originalRapidRunData.acc_summerWeekFinalEnergyConsumption_kW.add(
                        gc.v_originalRapidRunData.acc_summerWeekFinalEnergyConsumption_kW
                );
                v_originalRapidRunData.acc_summerWeekEnergyCurtailed_kW.add(
                        gc.v_originalRapidRunData.acc_summerWeekEnergyCurtailed_kW
                );
                v_originalRapidRunData.acc_summerWeekPrimaryEnergyProductionHeatpumps_kW.add(
                        gc.v_originalRapidRunData.acc_summerWeekPrimaryEnergyProductionHeatpumps_kW
                );
                v_originalRapidRunData.am_assetFlowsSummerWeek_kW.add(
                        gc.v_originalRapidRunData.am_assetFlowsSummerWeek_kW
                );
                // Winterweek
                v_originalRapidRunData.am_winterWeekBalanceAccumulators_kW.add(
                        gc.v_originalRapidRunData.am_winterWeekBalanceAccumulators_kW
                );
                v_originalRapidRunData.am_winterWeekConsumptionAccumulators_kW.add(
                        gc.v_originalRapidRunData.am_winterWeekConsumptionAccumulators_kW
                );
                v_originalRapidRunData.am_winterWeekProductionAccumulators_kW.add(
                        gc.v_originalRapidRunData.am_winterWeekProductionAccumulators_kW
                );
                v_originalRapidRunData.am_winterWeekHeatFromEnergyCarrier_kW.add(
                        gc.v_originalRapidRunData.am_winterWeekHeatFromEnergyCarrier_kW
                );
                v_originalRapidRunData.am_winterWeekConsumptionForHeating_kW.add(
                        gc.v_originalRapidRunData.am_winterWeekConsumptionForHeating_kW
                );
                v_originalRapidRunData.acc_winterWeekEnergyProduction_kW.add(
                        gc.v_originalRapidRunData.acc_winterWeekEnergyProduction_kW
                );
                v_originalRapidRunData.acc_winterWeekFinalEnergyConsumption_kW.add(
                        gc.v_originalRapidRunData.acc_winterWeekFinalEnergyConsumption_kW
                );
                v_originalRapidRunData.acc_winterWeekEnergyCurtailed_kW.add(
                        gc.v_originalRapidRunData.acc_winterWeekEnergyCurtailed_kW
                );
                v_originalRapidRunData.acc_winterWeekPrimaryEnergyProductionHeatpumps_kW.add(
                        gc.v_originalRapidRunData.acc_winterWeekPrimaryEnergyProductionHeatpumps_kW
                );
                v_originalRapidRunData.am_assetFlowsWinterWeek_kW.add(
                        gc.v_originalRapidRunData.am_assetFlowsWinterWeek_kW
                );
            }
        }
        // Calculate cumulative asset capacities
        f_getTotalInstalledCapacityOfAssets_originalRapidRun();
    }

    void f_getTotalInstalledCapacityOfAssets_originalRapidRun() {
        // Collect rapid run asset totals
        v_originalRapidRunData.assetsMetaData.totalInstalledWindPower_kW = 0.0;
        v_originalRapidRunData.assetsMetaData.totalInstalledPVPower_kW = 0.0;
        v_originalRapidRunData.assetsMetaData.totalInstalledBatteryStorageCapacity_MWh = 0.0;
        // Add all battery storage capacities of gc
        for (GridConnection GC : c_memberGridConnections) {
            if (GC.v_isActive) {
                v_originalRapidRunData.assetsMetaData.totalInstalledWindPower_kW += GC.v_originalRapidRunData.assetsMetaData.totalInstalledWindPower_kW;
                v_originalRapidRunData.assetsMetaData.totalInstalledPVPower_kW += GC.v_originalRapidRunData.assetsMetaData.totalInstalledPVPower_kW;
                v_originalRapidRunData.assetsMetaData.totalInstalledBatteryStorageCapacity_MWh += GC.v_originalRapidRunData.assetsMetaData.totalInstalledBatteryStorageCapacity_MWh;
            }
        }
        // Do this also for the 'child' coops
        for (Agent a : c_coopMembers) {
            // Take 'behind the meter' production and consumption!
            if (a instanceof EnergyCoop) {
                EnergyCoop EC = (EnergyCoop) a;
                EC.f_getTotalInstalledCapacityOfAssets_rapidRun();
                v_originalRapidRunData.assetsMetaData.totalInstalledWindPower_kW += EC.v_originalRapidRunData.assetsMetaData.totalInstalledWindPower_kW;
                v_originalRapidRunData.assetsMetaData.totalInstalledPVPower_kW += EC.v_originalRapidRunData.assetsMetaData.totalInstalledPVPower_kW;
                v_originalRapidRunData.assetsMetaData.totalInstalledBatteryStorageCapacity_MWh += EC.v_originalRapidRunData.assetsMetaData.totalInstalledBatteryStorageCapacity_MWh;
            }
        }
    }

    void f_createAndInitializeOriginalRapidRunDataClass(J_TimeParameters timeParameters) {
        // Create rapid run data class used to collect rapid run data of other gc
        v_originalRapidRunData = new J_RapidRunData(timeParameters, true);
        v_originalRapidRunData.assetsMetaData = new J_AssetsMetaData(this);

        EnumSet<OL_EnergyCarriers> activeEnergyCarriers_rapidRun = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        EnumSet<OL_EnergyCarriers> activeConsumptionEnergyCarriers_rapidRun = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        EnumSet<OL_EnergyCarriers> activeProductionEnergyCarriers_rapidRun = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        EnumSet<OL_AssetFlowCategories> activeAssetFlows_rapidRun = EnumSet.noneOf(OL_AssetFlowCategories.class);
        Map<OL_EnergyAssetType, Double> map_numberOfActiveAssets_rapidRun = new HashMap<>();
        Map<OL_EnergyAssetType, Double> map_activeAssetsCapacity_kW_rapidRun = new HashMap<>();
        Map<OL_EnergyAssetType, Double> map_activeAssetsStorageCapacity_kWh_rapidRun = new HashMap<>();
        // Need to do this, for if the sliders have changed, otherwise potential errors/missing data
        // ????
        boolean storeTotalAssetFlows = true;
        for (GridConnection GC : c_memberGridConnections) {
            if (GC.v_isActive) {
                activeEnergyCarriers_rapidRun.addAll(GC.v_originalRapidRunData.activeEnergyCarriers);
                activeConsumptionEnergyCarriers_rapidRun.addAll(
                        GC.v_originalRapidRunData.activeConsumptionEnergyCarriers
                );
                activeProductionEnergyCarriers_rapidRun.addAll(GC.v_originalRapidRunData.activeProductionEnergyCarriers);
                activeAssetFlows_rapidRun.addAll(GC.v_originalRapidRunData.assetsMetaData.activeAssetFlows);
                GC.v_originalRapidRunData.assetsMetaData
                    .getNumberOfActiveAssetsMap()
                    .forEach((key, value) -> map_numberOfActiveAssets_rapidRun.merge(key, value, Double::sum));
                GC.v_originalRapidRunData.assetsMetaData
                    .getActiveAssetsCapacityMap()
                    .forEach((key, value) -> map_activeAssetsCapacity_kW_rapidRun.merge(key, value, Double::sum));
                GC.v_originalRapidRunData.assetsMetaData
                    .getActiveAssetsStorageCapacityMap()
                    .forEach((key, value) -> map_activeAssetsStorageCapacity_kWh_rapidRun.merge(key, value, Double::sum));

                if (GC.v_rapidRunData.getStoreTotalAssetFlows() == false) {
                    storeTotalAssetFlows = false;
                }
            }
        }
        // Adjust StoreTotalAssetFlows accordingly to the member data
        v_originalRapidRunData.setStoreTotalAssetFlows(storeTotalAssetFlows);
        // For now assumed to stay the same even after slider change: can't see rapid run graphs anyway
        // after slider change
        v_originalRapidRunData.connectionMetaData = v_liveConnectionMetaData.getClone();
        // Initialize the rapid run data
        v_originalRapidRunData.initializeAccumulators(
                activeEnergyCarriers_rapidRun,
                activeConsumptionEnergyCarriers_rapidRun,
                activeProductionEnergyCarriers_rapidRun,
                activeAssetFlows_rapidRun
        );
        // Initialize the asset maps
        v_originalRapidRunData.assetsMetaData.setActiveAssetsInfoMaps(
                map_numberOfActiveAssets_rapidRun,
                map_activeAssetsCapacity_kW_rapidRun,
                map_activeAssetsStorageCapacity_kWh_rapidRun
        );
    }

    void f_getOriginalCumulativeIndividualGCValues() {
        v_cumulativeIndividualPeakDeliveryOriginal_kW = 0;
        v_cumulativeIndividualPeakFeedinOriginal_kW = 0;
        // Loop over membered grid connections
        for (GridConnection GC : c_memberGridConnections) {
            if (GC.v_isActive) {
                // Add all peaks for member grid connections
                v_cumulativeIndividualPeakDeliveryOriginal_kW += GC.v_originalRapidRunData.getPeakDelivery_kW();
                v_cumulativeIndividualPeakFeedinOriginal_kW += GC.v_originalRapidRunData.getPeakFeedin_kW();
            }
        }
        for (Agent a : c_coopMembers) {
            // Take 'behind the meter' production and consumption!
            if (a instanceof EnergyCoop) {
                EnergyCoop EC = (EnergyCoop) a;
                EC.f_getOriginalCumulativeIndividualGCValues();

                if (v_originalRapidRunData != null && EC.v_originalRapidRunData != null) {
                    v_cumulativeIndividualPeakDeliveryOriginal_kW += EC.v_cumulativeIndividualPeakDeliveryOriginal_kW;
                    v_cumulativeIndividualPeakFeedinOriginal_kW += EC.v_cumulativeIndividualPeakFeedinOriginal_kW;
                }
            }
        }
    }
}
