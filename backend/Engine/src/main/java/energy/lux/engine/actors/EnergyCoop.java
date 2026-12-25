package energy.lux.engine.actors;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static energy.lux.engine.optionlists.OL_DeliveryContractType.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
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
    public AgentLink connections = new AgentLink();
    public double energyPassedThrough_kWh = 0;
    public double electricityVolume_kWh = 0;
    public double heatVolume_kWh = 0;
    public double methaneVolume_kWh = 0;
    public double electricitySurplus_kW = 0;
    public double hydrogenVolume_kWh = 0;
    public double balanceMembers_eur = 0;
    public double balanceMethane_eur = 0;
    public double balanceHeat_eur = 0;
    public double balanceHydrogen_eur = 0;
    public OL_DeliveryContractType electricityContractType = OL_DeliveryContractType.ELECTRICITY_VARIABLE;
    public OL_DeliveryContractType heatContractType = HEAT_FIXED;
    public OL_DeliveryContractType methaneContractType = METHANE_FIXED;
    public OL_DeliveryContractType hydrogenContractType = HYDROGEN_FIXED;
    public double petroleumFuelVolume_kWh = 0;
    public double balancePetroleumFuel_eur = 0;
    public String contractEnergyCoop;
    public Double allowedCapacity_kW;
    public String contractEnergySupplier;
    public String contractGridOperator;
    public boolean enableNonFirmContract = false;
    public DeliveryContract contractDelivery;
    public TransportContract contractTransport;
    public TaxContract contractTax;
    public ConnectionContract contractConnection;
    public double balanceElectricityDelivery_eur = 0;
    public double balanceElectricityTransport_eur = 0;
    public double balanceElectricityTax_eur = 0;
    public double electricityVariablePrice_eurpkWh;
    public TreeMap<Double, Double> priceBandsDelivery;
    public double currentNodalPrice_eurpkWh = 0;
    public TreeMap<Double, Double> priceBandsTransport;
    public TreeMap<Double, Double> priceBandsTax;
    public double methanePrice_eurpkWh;
    public double hydrogenPrice_eurpkWh;
    public double heatPrice_eurpkWh;
    public double balanceElectricity_eur = 0;
    public double totalBalanceCoop_eur = 0;
    public double electricitySurplusLowPassed_kW = 0;
    public double lowPassFactor_fr;
    public double assetDepreciation_eur = 0;
    public double currentEnergyCurtailed_kW;
    public double currentOwnElectricityProduction_kW;
    public Accumulator totalOwnElectricityProductionAccumulator_kW;
    public double currentCustomerFeedIn_kW;
    public Accumulator totalCustomerFeedInAccumulator_kW;
    public FlowsMap currentConsumptionFlowsMap_kW = new FlowsMap();
    public FlowsMap currentProductionFlowsMap_kW = new FlowsMap();
    public FlowsMap currentBalanceFlowsMap_kW = new FlowsMap();
    public double currentPrimaryEnergyProduction_kW;
    public double currentFinalEnergyConsumption_kW;
    public double currentPrimaryEnergyProductionHeatpumps_kW;
    public Accumulator totalCustomerDeliveryAccumulator_kW;
    public double currentCustomerDelivery_kW;
    public double totalCustomerFeedIn_MWh;
    public double totalCustomerDelivery_MWh;
    public double totalOwnElectricityProduction_MWh;
    public double cumulativeIndividualSelfconsumptionElectricity_fr;
    public double cumulativeIndividualSelfconsumptionEnergy_fr;
    public double cumulativeIndividualSelfSufficiencyElectricity_fr;
    public double cumulativeIndividualSelfSufficiencyEnergy_fr;
    public double cumulativeIndividualSelfconsumptionElectricity_MWh;
    public double cumulativeIndividualSelfconsumptionEnergy_MWh;
    public double cumulativeIndividualPeakFeedin_kW;
    public double cumulativeIndividualPeakDelivery_kW;
    public RapidRunData previousRunData = null;
    public RapidRunData rapidRunData;
    public LiveData liveData;
    public AssetsMetaData liveAssetsMetaData = new AssetsMetaData(this);
    public ConnectionMetaData liveConnectionMetaData = new ConnectionMetaData(this);
    public ValueMap currentAssetFlowsMap_kW = new ValueMap(OL_AssetFlowCategories.class);
    public double batteryStoredEnergy_kWh;
    public RapidRunData originalRapidRunData;
    public double cumulativeIndividualPeakFeedinOriginal_kW;
    public double cumulativeIndividualPeakDeliveryOriginal_kW;
    public FlowsMap consumptionForHeatingFlowsMap_kW = new FlowsMap();
    public FlowsMap heatFromEnergyCarrierFlowsMap_kW = new FlowsMap();
    public I_AggregatorEnergyManagement aggregatorEnergyManagement;
    @JsonIgnore public tools.jackson.databind.node.ArrayNode actorContractList;
    public double connectionCapacity_kW;
    public String gridNodeUnderResponsibility;
    public String actorID;
    public String actorType;
    public String parentActorID;
    public Actor electricitySupplier;
    public Actor coopParent;
    public Actor gridOperator;
    public Actor methaneSupplier;
    public Actor hydrogenSupplier;
    public Actor heatSupplier;
    public double yearlyOperationalCosts_eur;
    public boolean applyKostprijsPlus;
    public ArrayList<Contract> actorContracts = new ArrayList<>();
    public ArrayList<Actor> coopMembers = new ArrayList<>();
    public ArrayList<Actor> coopCustomers = new ArrayList<>();
    public ArrayList<GridConnection> memberGridConnections = new ArrayList<>();
    public ArrayList<GridConnection> customerGridConnections = new ArrayList<>();

    public EnergyCoop() {}

    public EnergyCoop(String uid) {
        super(uid);
    }

    public RapidRunData getRapidRunData() {
        return rapidRunData;
    }

    public LiveData getLiveData() {
        return liveData;
    }

    public RapidRunData getPreviousRapidRunData() {
        return previousRunData;
    }

    @Override
    public void onCreate() {
        super.onCreate();

        liveData = new LiveData();
        liveData.activeEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        liveData.activeProductionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        liveData.activeConsumptionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        liveData.connectionMetaData = liveConnectionMetaData;
        liveData.assetsMetaData = liveAssetsMetaData;
        energyModel.actors.add(this);
    }

    public void resetStates() {
        electricitySurplusLowPassed_kW = 0;
        totalOwnElectricityProduction_MWh = 0;
        totalCustomerFeedIn_MWh = 0;
        totalCustomerDelivery_MWh = 0;

        totalOwnElectricityProductionAccumulator_kW.reset();
        totalCustomerDeliveryAccumulator_kW.reset();
        totalCustomerFeedInAccumulator_kW.reset();

        rapidRunData.resetAccumulators(
                liveData.activeEnergyCarriers,
                liveData.activeConsumptionEnergyCarriers,
                // initializeAccumulators();
                liveData.activeProductionEnergyCarriers
        );

        if (aggregatorEnergyManagement != null) {
            aggregatorEnergyManagement.storeStatesAndReset();
        }
    }

    public void resetStatesAfterRapidRun() {
        if (aggregatorEnergyManagement != null) {
            aggregatorEnergyManagement.restoreStates();
        }
    }

    public void calculateKeyPerformanceIndicators() {
        // Cumulative KPIs of each grid connection individually
        getCumulativeIndividualGCValues();
        // Costumer delivery and feedin
        totalCustomerFeedIn_MWh = totalCustomerFeedInAccumulator_kW.getIntegral_kWh() / 1000;
        totalCustomerDelivery_MWh = totalCustomerDeliveryAccumulator_kW.getIntegral_kWh() / 1000;
        totalOwnElectricityProduction_MWh = totalOwnElectricityProductionAccumulator_kW.getIntegral_kWh() / 1000;
    }

    public double getGroupContractDeliveryCapacity_kW(RapidRunData rapidRunData, TimeParameters timeParameters) {
        return getGroupContractDeliveryCapacity_kW(rapidRunData.getLoadDurationCurves(), timeParameters);
    }

    public static double getGroupContractDeliveryCapacity_kW(LoadDurationCurves loadDurationCurves, TimeParameters timeParameters) {
        DataSet netbelastingDuurkromme_kW = loadDurationCurves.loadDurationCurveTotal_kW;
        int arraySize = netbelastingDuurkromme_kW.size();
        if (arraySize < 8760 / timeParameters.getTimeStep_h()) {
            traceln("GroupContractDeliveryCapacity is zero because simulation is less than a full year long!");
            return 0.0;
        } else {
            return max(0, netbelastingDuurkromme_kW.getY(roundToInt(0.25 * 35 / timeParameters.getTimeStep_h())));
        }
    }

    public double getGroupContractFeedinCapacity_kW(RapidRunData rapidRunData, TimeParameters timeParameters) {
        DataSet netbelastingDuurkromme_kW = rapidRunData.getLoadDurationCurves().loadDurationCurveTotal_kW;
        int arraySize = netbelastingDuurkromme_kW.size();
        if (arraySize < 8760 / timeParameters.getTimeStep_h()) {
            traceln("GroupContractDeliveryCapacity is zero because simulation is less than a full year long!");
            return 0.0;
        } else {
            return -min(
                    0,
                    netbelastingDuurkromme_kW.getY(
                            arraySize - roundToInt(0.25 * 35 / timeParameters.getTimeStep_h())
                    )
            );
        }
    }

    public ArrayList<GridConnection> getAllChildMemberGridConnections() {
        return new ArrayList(getAllChildMemberGridConnectionsRecursion(new LinkedHashSet<GridConnection>()));
    }

    /** The connections of this group, and of the groups inside it, that are switched on. */
    public ArrayList<GridConnection> getAllActiveChildMemberGridConnections() {
        return findAll(getAllChildMemberGridConnections(), gc -> gc.isActive);
    }

    public ArrayList<GridConnection> getAllChildCustomerGridConnections() {
        return new ArrayList(getAllChildCustomerGridConnectionsRecursion(new HashSet<GridConnection>()));
    }

    private void collectGridConnectionLiveData() {
        // A coop that gets more members is filled again, instead of holding its week twice.
        liveData.resetLiveDatasets();
        List<GridConnection> gcList = findAll(getAllChildMemberGridConnections(), gc -> gc.isActive);

        if (gcList.isEmpty()) {
            recalculateStateOfChargeDataSetLive();
            return;
        }

        final int timeStepsInWeek = roundToInt(24 * 7 / energyModel.timeParameters.getTimeStep_h());
        // Counted with the step counter, which says how many steps have written a point. Between steps the time
        // variables describe the step that just ran, but after a year run the next one.
        final int liveWeekSize = min(energyModel.timeStepsElapsed, timeStepsInWeek);

        final double startTime_h = energyModel.timeStepsElapsed * energyModel.timeParameters.getTimeStep_h() - liveWeekSize * energyModel.timeParameters.getTimeStep_h();

        for (int i = 0; i < liveWeekSize; i++) {
            // Variables for each timestep
            FlowsMap demandFlowsMap_kW = new FlowsMap();
            FlowsMap supplyFlowsMap_kW = new FlowsMap();
            ValueMap<OL_AssetFlowCategories> currentAssetFlowsMap_kW = new ValueMap(OL_AssetFlowCategories.class);

            double electricityDemandCapacityLiveWeek_kW = 0;
            double electricitySupplyCapacityLiveWeek_kW = 0;
            double netLoadLiveWeek_kW = 0;
            double batteryStoredEnergyLiveWeek_MWh = 0;
            double totalDemandLiveWeek_kW = 0;
            double totalSupplyLiveWeek_kW = 0;
            // For each timestep sum across all active child GridConnections
            for (GridConnection gc : gcList) {
                for (OL_EnergyCarriers energyCarrierConsumption : gc.liveData.activeConsumptionEnergyCarriers) {
                    demandFlowsMap_kW.addFlow(energyCarrierConsumption, getLiveWeekValue(gc.liveData.liveDemandDataSetMap_kW.get(energyCarrierConsumption), i, liveWeekSize));
                }
                for (OL_EnergyCarriers energyCarrierProduction : gc.liveData.activeProductionEnergyCarriers) {
                    supplyFlowsMap_kW.addFlow(energyCarrierProduction, getLiveWeekValue(gc.liveData.liveSupplyDataSetMap_kW.get(energyCarrierProduction), i, liveWeekSize));
                }
                for (OL_AssetFlowCategories assetFlowCategory : gc.liveAssetsMetaData.activeAssetFlows) {
                    currentAssetFlowsMap_kW.addFlow(assetFlowCategory, getLiveWeekValue(gc.liveData.liveAssetFlowsDataSetMap_kW.get(assetFlowCategory), i, liveWeekSize));
                }

                electricityDemandCapacityLiveWeek_kW += getLiveWeekValue(gc.liveData.gridCapacityDemand_kW, i, liveWeekSize);
                electricitySupplyCapacityLiveWeek_kW += getLiveWeekValue(gc.liveData.gridCapacitySupply_kW, i, liveWeekSize);
                netLoadLiveWeek_kW += getLiveWeekValue(gc.liveData.liveElectricityBalance_kW, i, liveWeekSize);
                batteryStoredEnergyLiveWeek_MWh += getLiveWeekValue(gc.liveData.batteryStoredEnergyLiveWeek_MWh, i, liveWeekSize);
                totalDemandLiveWeek_kW += getLiveWeekValue(gc.liveData.totalDemand_kW, i, liveWeekSize);
                totalSupplyLiveWeek_kW += getLiveWeekValue(gc.liveData.totalSupply_kW, i, liveWeekSize);
            }
            // Write aggregated timestep results into the EnergyCooperative's own live datasets
            double timeAxisValue = startTime_h + i * energyModel.timeParameters.getTimeStep_h();

            for (OL_EnergyCarriers energyCarrierConsumption : liveData.activeConsumptionEnergyCarriers) {
                liveData.liveDemandDataSetMap_kW
                    .get(energyCarrierConsumption)
                    .add(timeAxisValue, roundToDecimal(demandFlowsMap_kW.get(energyCarrierConsumption), 3));
            }
            for (OL_EnergyCarriers energyCarrierProduction : liveData.activeProductionEnergyCarriers) {
                liveData.liveSupplyDataSetMap_kW.get(energyCarrierProduction).add(
                        timeAxisValue,
                        roundToDecimal(supplyFlowsMap_kW.get(energyCarrierProduction), 3)
                );
            }
            for (OL_AssetFlowCategories assetFlowCategory : currentAssetFlowsMap_kW.keySet()) {
                liveData.liveAssetFlowsDataSetMap_kW.get(assetFlowCategory).add(
                        timeAxisValue,
                        roundToDecimal(currentAssetFlowsMap_kW.get(assetFlowCategory), 3)
                );
            }

            liveData.gridCapacityDemand_kW.add(timeAxisValue, electricityDemandCapacityLiveWeek_kW);
            liveData.gridCapacitySupply_kW.add(timeAxisValue, electricitySupplyCapacityLiveWeek_kW);
            liveData.liveElectricityBalance_kW.add(timeAxisValue, netLoadLiveWeek_kW);
            liveData.batteryStoredEnergyLiveWeek_MWh.add(timeAxisValue, batteryStoredEnergyLiveWeek_MWh);
            liveData.totalDemand_kW.add(timeAxisValue, totalDemandLiveWeek_kW);
            liveData.totalSupply_kW.add(timeAxisValue, totalSupplyLiveWeek_kW);
        }

        // Depends on fully populated datasets above — must stay at the end
        recalculateStateOfChargeDataSetLive();
    }

    /**
     * A connection's value at moment i of the last liveWeekSize moments, counted back from its newest point: a
     * connection switched on later holds fewer points than one that ran from the start. 0 before its first point.
     */
    private static double getLiveWeekValue(DataSet dataSet, int i, int liveWeekSize) {
        int index = dataSet.size() - liveWeekSize + i;
        return index >= 0 ? dataSet.getY(index) : 0;
    }

    public void startAfterDeserialisation(TimeParameters timeParameters) {
        totalOwnElectricityProductionAccumulator_kW = new Accumulator(true, timeParameters.getTimeStep_h(), 8760);
        totalCustomerDeliveryAccumulator_kW = new Accumulator(true, timeParameters.getTimeStep_h(), 8760);
        totalCustomerFeedInAccumulator_kW = new Accumulator(true, timeParameters.getTimeStep_h(), 8760);

        currentProductionFlowsMap_kW = new FlowsMap();
        currentConsumptionFlowsMap_kW = new FlowsMap();
        currentBalanceFlowsMap_kW = new FlowsMap();
        currentAssetFlowsMap_kW = new ValueMap(OL_AssetFlowCategories.class);
        heatFromEnergyCarrierFlowsMap_kW = new FlowsMap();
        consumptionForHeatingFlowsMap_kW = new FlowsMap();

        liveData = new LiveData();
        liveData.activeEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        liveData.activeProductionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        liveData.activeConsumptionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);

        liveData.connectionMetaData = liveConnectionMetaData;
        liveData.assetsMetaData = liveAssetsMetaData;

        liveData.liveDemandDataSetMap_kW.createEmptyDataSets(
                liveData.activeConsumptionEnergyCarriers,
                roundToInt(168 / timeParameters.getTimeStep_h())
        );
        liveData.liveSupplyDataSetMap_kW.createEmptyDataSets(
                liveData.activeProductionEnergyCarriers,
                roundToInt(168 / timeParameters.getTimeStep_h())
        );
        liveData.liveAssetFlowsDataSetMap_kW.createEmptyDataSets(
                liveData.assetsMetaData.activeAssetFlows,
                roundToInt(168 / timeParameters.getTimeStep_h())
        );
    }

    public ArrayList<GridConnection> getMemberGridConnectionsCollectionPointer() {
        // This should NOT be a copy, it should be a pointer!!
        return this.memberGridConnections;
    }

    public void addMemberGCs(List<GridConnection> gcList, TimeParameters timeParameters) {
        initializeCustomCoop(gcList, timeParameters);
        // Adding this coop to the list of coops in the GC
        gcList.forEach(gc -> gc.parentCoops.add(this));
    }

    public void removeMemberGCs(List<GridConnection> gcList, TimeParameters timeParameters) {
        memberGridConnections.removeAll(gcList);
        List<GridConnection> newMemberGridConnectionsList = new ArrayList<GridConnection>(memberGridConnections);
        memberGridConnections.clear();
        // Remove this coop from the list of coops in the GC
        gcList.forEach(gc -> gc.parentCoops.remove(this));

        initializeCustomCoop(newMemberGridConnectionsList, timeParameters);
    }

    public void setAggregatorEnergyManagement(I_AggregatorEnergyManagement aggregatorEnergyManagement) {
        this.aggregatorEnergyManagement = aggregatorEnergyManagement;
    }

    public I_AggregatorEnergyManagement getAggregatorEnergyManagement() {
        return this.aggregatorEnergyManagement;
    }

    public void setExternalAggregatorAssetManagement(I_AggregatorAssetManagement externalAggregatorAssetManagement) {
        if (this.aggregatorEnergyManagement == null) {
            this.aggregatorEnergyManagement = new AggregatorEnergyManagementDefault(
                    this,
                    energyModel.timeParameters
            );
        }
        this.aggregatorEnergyManagement.setExternalAggregatorAssetManagement(externalAggregatorAssetManagement);
    }

    public <T extends I_AggregatorAssetManagement> T getExternalAggregatorAssetManagement(
            Class<T> aggregatorAssetManagementInterfaceType
    ) {
        if (this.aggregatorEnergyManagement != null) {
            return this.aggregatorEnergyManagement.getExternalAggregatorAssetManagement(
                    aggregatorAssetManagementInterfaceType
            );
        } else {
            return null;
        }
    }

    public void removeExternalAggregatorAssetManagement(
            Class<? extends I_AggregatorAssetManagement> aggregatorAssetManagementInterfaceType
    ) {
        if (this.aggregatorEnergyManagement != null) {
            this.aggregatorEnergyManagement.removeExternalAggregatorAssetManagement(
                    aggregatorAssetManagementInterfaceType
            );
        }
    }

    // ---- AdditionalClassCode ----
    public OL_ResultScope getScope() {
        return OL_ResultScope.ENERGYCOOP;
    }

    // ---- Functions ----
    void connectToChild(Actor connectingChildActor, OL_EnergyCarriers energyCarrier) {
        /*switch( energyCarrier ) {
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
        if (connectingChildActor.actorGroup != null) {
            if (connectingChildActor.actorGroup.contains("production")
                    || connectingChildActor.actorGroup.contains("Production")
                    || connectingChildActor.actorGroup.contains("member")) {
                // Count owned production-sites as 'behind the meter'
                coopMembers.add(connectingChildActor);
                memberGridConnections.addAll(((ConnectionOwner) connectingChildActor).ownedGridConnections);
                (((ConnectionOwner) connectingChildActor).ownedGridConnections).forEach(gc -> gc.parentCoops.add(
                        this
                ));
                // traceln("Adding: %s", ((ConnectionOwner)connectingChildActor).ownedGridConnections);
            } else {
                coopCustomers.add(connectingChildActor);
                customerGridConnections.addAll(((ConnectionOwner) connectingChildActor).ownedGridConnections);
            }
        } else {
            coopCustomers.add(connectingChildActor);
            customerGridConnections.addAll(((ConnectionOwner) connectingChildActor).ownedGridConnections);
            // traceln("Adding: %s", ((ConnectionOwner)connectingChildActor).ownedGridConnections);
        }
        /*
    if ( contractGridOperator.equals("NODALPRICING")) {
    //	traceln("Enabling nodal pricing for Coop memmber!");
    	if (ConnectingChildNode instanceof ConnectionOwner) {
    		//((ConnectionOwner)ConnectingChildNode).contractGridOperator = contractGridOperator;
    		((ConnectionOwner)ConnectingChildNode).congestionTariff_b = true;
    	}
    }
    if ( contractEnergySupplier.equals("VARIABLE")) {
    	if (ConnectingChildNode instanceof ConnectionOwner) {
    		((ConnectionOwner)ConnectingChildNode).electricityContractType = OL_DeliveryContractType.ELECTRICITY_VARIABLE;
    		//((ConnectionOwner)ConnectingChildNode).contractEnergySupplier= contractEnergySupplier;
    		//((ConnectionOwner)ConnectingChildNode).updatePriceBands_b = true;
    	}
    }
    */
    }

    public void calculateEnergyBalance(TimeVariables timeVariables, boolean isRapidRun) {
        // Only electricity production from 'members' as opposed to 'customers'.
        currentOwnElectricityProduction_kW = 0;
        // Feedin from customers (self-consumption behind-the-meter is not counted for customers)
        currentCustomerFeedIn_kW = 0;
        // Delivery to customers (self-consumption behind-the-meter is not counted for customers)
        currentCustomerDelivery_kW = 0;

        currentProductionFlowsMap_kW.clear();
        currentConsumptionFlowsMap_kW.clear();
        currentBalanceFlowsMap_kW.clear();
        currentAssetFlowsMap_kW.clear();
        heatFromEnergyCarrierFlowsMap_kW.clear();
        consumptionForHeatingFlowsMap_kW.clear();
        currentPrimaryEnergyProduction_kW = 0;
        currentFinalEnergyConsumption_kW = 0;
        currentEnergyCurtailed_kW = 0;
        batteryStoredEnergy_kWh = 0;
        currentPrimaryEnergyProductionHeatpumps_kW = 0;

        for (GridConnection gc : memberGridConnections) {
            // Can't do this in parallel due to different threads writing to
            // the same values!
            if (gc.isActive) {
                currentBalanceFlowsMap_kW.addFlows(gc.currentBalanceFlowsMap_kW);
                currentProductionFlowsMap_kW.addFlows(gc.currentProductionFlowsMap_kW);
                currentConsumptionFlowsMap_kW.addFlows(gc.currentConsumptionFlowsMap_kW);
                heatFromEnergyCarrierFlowsMap_kW.addFlows(gc.heatFromEnergyCarrierFlowsMap_kW);
                consumptionForHeatingFlowsMap_kW.addFlows(gc.consumptionForHeatingFlowsMap_kW);
                currentAssetFlowsMap_kW.addFlows(gc.currentAssetFlowsMap_kW);
                currentFinalEnergyConsumption_kW += gc.currentFinalEnergyConsumption_kW;
                currentPrimaryEnergyProduction_kW += gc.currentPrimaryEnergyProduction_kW;
                currentEnergyCurtailed_kW += gc.currentEnergyCurtailed_kW;
                batteryStoredEnergy_kWh += gc.batteryStoredEnergy_kWh;
                currentPrimaryEnergyProductionHeatpumps_kW += gc.currentPrimaryEnergyProductionHeatpumps_kW;
                currentOwnElectricityProduction_kW += gc.currentProductionFlowsMap_kW.get(
                        OL_EnergyCarriers.ELECTRICITY
                );
            }
        }
        // gather electricity flows
        for (Agent a : coopMembers) {
            // Take 'behind the meter' production and consumption!
            if (a instanceof EnergyCoop) {
                EnergyCoop energyCoop = (EnergyCoop) a;

                currentBalanceFlowsMap_kW.addFlows(energyCoop.currentBalanceFlowsMap_kW);
                currentProductionFlowsMap_kW.addFlows(energyCoop.currentProductionFlowsMap_kW);
                currentConsumptionFlowsMap_kW.addFlows(energyCoop.currentConsumptionFlowsMap_kW);
                heatFromEnergyCarrierFlowsMap_kW.addFlows(energyCoop.heatFromEnergyCarrierFlowsMap_kW);
                consumptionForHeatingFlowsMap_kW.addFlows(energyCoop.consumptionForHeatingFlowsMap_kW);
                currentAssetFlowsMap_kW.addFlows(energyCoop.currentAssetFlowsMap_kW);
                currentPrimaryEnergyProduction_kW += energyCoop.currentPrimaryEnergyProduction_kW;
                currentFinalEnergyConsumption_kW += energyCoop.currentFinalEnergyConsumption_kW;
                currentEnergyCurtailed_kW += energyCoop.currentEnergyCurtailed_kW;
                batteryStoredEnergy_kWh += energyCoop.batteryStoredEnergy_kWh;
                currentPrimaryEnergyProductionHeatpumps_kW += energyCoop.currentPrimaryEnergyProductionHeatpumps_kW;
                currentOwnElectricityProduction_kW += energyCoop.currentProductionFlowsMap_kW.get(
                        OL_EnergyCarriers.ELECTRICITY
                );
            }
        }

        for (GridConnection GC : customerGridConnections) {
            // Don't look at 'behind the meter' production/consumption, but
            // use 'nett flow' as measure of consumption/production
            if (GC.isActive) {
                for (OL_EnergyCarriers energyCarrier : liveData.activeEnergyCarriers) {
                    double nettConsumption_kW = GC.currentBalanceFlowsMap_kW.get(energyCarrier);
                    currentProductionFlowsMap_kW.addFlow(energyCarrier, max(0, -nettConsumption_kW));
                    currentConsumptionFlowsMap_kW.addFlow(energyCarrier, max(0, nettConsumption_kW));
                    currentBalanceFlowsMap_kW.addFlow(energyCarrier, nettConsumption_kW);

                    if (energyCarrier == OL_EnergyCarriers.ELECTRICITY) {
                        currentCustomerFeedIn_kW += max(0, -nettConsumption_kW);
                        currentCustomerDelivery_kW += max(0, nettConsumption_kW);
                    }
                }
            }
        }

        for (Agent a : coopCustomers) {
            // Don't look at 'behind the meter' production/consumption, but use 'nett
            // flow' as measure of consumption/production
            if (a instanceof EnergyCoop) {
                EnergyCoop energyCoop = (EnergyCoop) a;

                currentBalanceFlowsMap_kW.addFlows(energyCoop.currentBalanceFlowsMap_kW);
                currentProductionFlowsMap_kW.addFlows(energyCoop.currentProductionFlowsMap_kW);
                currentConsumptionFlowsMap_kW.addFlows(energyCoop.currentConsumptionFlowsMap_kW);
                currentAssetFlowsMap_kW.addFlows(energyCoop.currentAssetFlowsMap_kW);
                currentCustomerFeedIn_kW += energyCoop.currentCustomerFeedIn_kW;
                currentCustomerDelivery_kW += energyCoop.currentCustomerDelivery_kW;
            }
        }

        electricitySurplus_kW = -currentBalanceFlowsMap_kW.get(OL_EnergyCarriers.ELECTRICITY);
        // Coop update data classes
        if (isRapidRun) {
            rapidRunDataLogging(timeVariables);
        } else {
            updateLiveDataSets(timeVariables);
        }
    }

    double getVariableEnergyPrice() {
        double energyPrice_eurpkWh = electricityVariablePrice_eurpkWh + contractDelivery.deliveryPrice_eurpkWh;

        if (contractTransport.transportContractType == OL_TransportContractType.NODALPRICING) {
            energyPrice_eurpkWh += currentNodalPrice_eurpkWh;
        }
        // traceln("Coop received energy price of: " + energyPrice_eurpkWh + " eur/kWh");
        return energyPrice_eurpkWh;
    }

    public void initialize(TimeParameters timeParameters) {
        double cumulativeContractedDeliveryCapacity_kW = 0;
        double cumulativeContractedFeedinCapacity_kW = 0;
        boolean cumulativeContractedDeliveryCapacityKnown = true;
        boolean cumulativeContractedFeedinCapacityKnown = true;

        liveData.activeEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        liveData.activeProductionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        liveData.activeConsumptionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        liveData.assetsMetaData.activeAssetFlows.clear();
        liveConnectionMetaData.setCapacities_kW(0, 0, 0);
        // Get energy carriers and capacities boolean
        for (GridConnection GC : memberGridConnections) {
            if (GC.isActive) {
                cumulativeContractedDeliveryCapacity_kW += GC.liveConnectionMetaData.getContractedDeliveryCapacity_kW();
                cumulativeContractedFeedinCapacity_kW += GC.liveConnectionMetaData.getContractedFeedinCapacity_kW();
                liveData.activeEnergyCarriers.addAll(GC.liveData.activeEnergyCarriers);
                liveData.activeProductionEnergyCarriers.addAll(GC.liveData.activeProductionEnergyCarriers);
                liveData.activeConsumptionEnergyCarriers.addAll(GC.liveData.activeConsumptionEnergyCarriers);
                liveData.assetsMetaData.activeAssetFlows.addAll(GC.liveData.assetsMetaData.activeAssetFlows);

                if (!GC.liveConnectionMetaData.getContractedDeliveryCapacityKnown()) {
                    cumulativeContractedDeliveryCapacityKnown = false;
                }

                if (!GC.liveConnectionMetaData.getContractedFeedinCapacityKnown()) {
                    cumulativeContractedFeedinCapacityKnown = false;
                }
            }
        }
        // For coops this value does not make sense, but is mandatory for the model currently so just
        // get the max of the 2 contracted.
        double physicalCapacity_kW = max(cumulativeContractedDeliveryCapacity_kW, cumulativeContractedFeedinCapacity_kW);
        // Set connection values
        liveConnectionMetaData.setCapacities_kW(
                cumulativeContractedDeliveryCapacity_kW,
                cumulativeContractedFeedinCapacity_kW,
                physicalCapacity_kW
        );
        liveConnectionMetaData.setCapacitiesKnown(
                cumulativeContractedDeliveryCapacityKnown,
                cumulativeContractedFeedinCapacityKnown,
                false
        );

        totalOwnElectricityProductionAccumulator_kW = new Accumulator(true, timeParameters.getTimeStep_h(), 8760);
        totalCustomerDeliveryAccumulator_kW = new Accumulator(true, timeParameters.getTimeStep_h(), 8760);
        totalCustomerFeedInAccumulator_kW = new Accumulator(true, timeParameters.getTimeStep_h(), 8760);
        // ========== LIVE WEEK DATASETS ==========//
        liveData.liveDemandDataSetMap_kW.createEmptyDataSets(
                liveData.activeConsumptionEnergyCarriers,
                roundToInt(168 / timeParameters.getTimeStep_h())
        );
        liveData.liveSupplyDataSetMap_kW.createEmptyDataSets(
                liveData.activeProductionEnergyCarriers,
                roundToInt(168 / timeParameters.getTimeStep_h())
        );
        liveData.liveAssetFlowsDataSetMap_kW.createEmptyDataSets(
                liveData.assetsMetaData.activeAssetFlows,
                roundToInt(168 / timeParameters.getTimeStep_h())
        );
        // 0.2
        lowPassFactor_fr = min(1, 0.8 * 1.2 * timeParameters.getTimeStep_h());
    }

    public void updateIncentives() {
        electricitySurplusLowPassed_kW += lowPassFactor_fr * (electricitySurplus_kW - electricitySurplusLowPassed_kW);
    }

    void updateLiveDataSets(TimeVariables timeVariables) {
        liveData.addTimeStep(
                timeVariables.getSimulationTime_h(),
                currentBalanceFlowsMap_kW,
                currentConsumptionFlowsMap_kW,
                currentProductionFlowsMap_kW,
                currentAssetFlowsMap_kW,
                currentPrimaryEnergyProduction_kW,
                currentFinalEnergyConsumption_kW,
                currentPrimaryEnergyProductionHeatpumps_kW,
                currentEnergyCurtailed_kW,
                batteryStoredEnergy_kWh,
                getCurrentInstalledBatteryCapacity_kWh()
        );
    }

    private void collectGridConnectionRapidRunData() {
        // Make collective profiles, electricity per timestep, other energy carriers per day!
        for (GridConnection gc : memberGridConnections) {
            if (gc.isActive) {
                // Totals
                rapidRunData.totalBalanceAccumulators_kW.add(gc.rapidRunData.totalBalanceAccumulators_kW);
                rapidRunData.totalHeatFromEnergyCarrierAccumulators_kW.add(gc.rapidRunData.totalHeatFromEnergyCarrierAccumulators_kW);
                rapidRunData.totalConsumptionForHeatingAccumulators_kW.add(gc.rapidRunData.totalConsumptionForHeatingAccumulators_kW);
                rapidRunData.dailyAverageConsumptionAccumulators_kW.add(
                        gc.rapidRunData.dailyAverageConsumptionAccumulators_kW
                );
                rapidRunData.dailyAverageProductionAccumulators_kW.add(
                        gc.rapidRunData.dailyAverageProductionAccumulators_kW
                );
                rapidRunData.dailyAverageEnergyProductionAccumulator_kW.add(
                        gc.rapidRunData.dailyAverageEnergyProductionAccumulator_kW
                );
                rapidRunData.dailyAverageFinalEnergyConsumptionAccumulator_kW.add(
                        gc.rapidRunData.dailyAverageFinalEnergyConsumptionAccumulator_kW
                );
                rapidRunData.totalEnergyCurtailedAccumulator_kW.add(gc.rapidRunData.totalEnergyCurtailedAccumulator_kW);
                rapidRunData.totalPrimaryEnergyProductionHeatpumpsAccumulator_kW.add(
                        gc.rapidRunData.totalPrimaryEnergyProductionHeatpumpsAccumulator_kW
                );
                rapidRunData.assetFlowsAccumulators_kW.add(gc.rapidRunData.assetFlowsAccumulators_kW);
                // Daytime
                rapidRunData.daytimeElectricityConsumptionAccumulator_kW.add(
                        gc.rapidRunData.daytimeElectricityConsumptionAccumulator_kW
                );
                rapidRunData.daytimeElectricityProductionAccumulator_kW.add(
                        gc.rapidRunData.daytimeElectricityProductionAccumulator_kW
                );
                rapidRunData.daytimeEnergyProductionAccumulator_kW.add(gc.rapidRunData.daytimeEnergyProductionAccumulator_kW);
                rapidRunData.daytimeFinalEnergyConsumptionAccumulator_kW.add(
                        gc.rapidRunData.daytimeFinalEnergyConsumptionAccumulator_kW
                );
                rapidRunData.daytimeImportsAccumulators_kW.add(gc.rapidRunData.daytimeImportsAccumulators_kW);
                rapidRunData.daytimeExportsAccumulators_kW.add(gc.rapidRunData.daytimeExportsAccumulators_kW);
                rapidRunData.daytimeHeatFromEnergyCarrierAccumulators_kW.add(
                        gc.rapidRunData.daytimeHeatFromEnergyCarrierAccumulators_kW
                );
                rapidRunData.daytimeConsumptionForHeatingAccumulators_kW.add(
                        gc.rapidRunData.daytimeConsumptionForHeatingAccumulators_kW
                );
                rapidRunData.daytimePrimaryEnergyProductionHeatpumpsAccumulator_kW.add(
                        gc.rapidRunData.daytimePrimaryEnergyProductionHeatpumpsAccumulator_kW
                );
                rapidRunData.assetFlowsDaytimeAccumulators_kW.add(gc.rapidRunData.assetFlowsDaytimeAccumulators_kW);
                // Weekend
                rapidRunData.weekendElectricityConsumptionAccumulator_kW.add(
                        gc.rapidRunData.weekendElectricityConsumptionAccumulator_kW
                );
                rapidRunData.weekendElectricityProductionAccumulator_kW.add(
                        gc.rapidRunData.weekendElectricityProductionAccumulator_kW
                );
                rapidRunData.weekendEnergyProductionAccumulator_kW.add(gc.rapidRunData.weekendEnergyProductionAccumulator_kW);
                rapidRunData.weekendFinalEnergyConsumptionAccumulator_kW.add(
                        gc.rapidRunData.weekendFinalEnergyConsumptionAccumulator_kW
                );
                rapidRunData.weekendImportsAccumulators_kW.add(gc.rapidRunData.weekendImportsAccumulators_kW);
                rapidRunData.weekendExportsAccumulators_kW.add(gc.rapidRunData.weekendExportsAccumulators_kW);
                rapidRunData.weekendHeatFromEnergyCarrierAccumulators_kW.add(
                        gc.rapidRunData.weekendHeatFromEnergyCarrierAccumulators_kW
                );
                rapidRunData.weekendConsumptionForHeatingAccumulators_kW.add(
                        gc.rapidRunData.weekendConsumptionForHeatingAccumulators_kW
                );
                rapidRunData.weekendPrimaryEnergyProductionHeatpumpsAccumulator_kW.add(
                        gc.rapidRunData.weekendPrimaryEnergyProductionHeatpumpsAccumulator_kW
                );
                rapidRunData.assetFlowsWeekendAccumulators_kW.add(gc.rapidRunData.assetFlowsWeekendAccumulators_kW);
                // Summerweek
                rapidRunData.summerWeekBalanceAccumulators_kW.add(
                        gc.rapidRunData.summerWeekBalanceAccumulators_kW
                );
                rapidRunData.summerWeekConsumptionAccumulators_kW.add(
                        gc.rapidRunData.summerWeekConsumptionAccumulators_kW
                );
                rapidRunData.summerWeekProductionAccumulators_kW.add(
                        gc.rapidRunData.summerWeekProductionAccumulators_kW
                );
                rapidRunData.summerWeekHeatFromEnergyCarrierAccumulators_kW.add(
                        gc.rapidRunData.summerWeekHeatFromEnergyCarrierAccumulators_kW
                );
                rapidRunData.summerWeekConsumptionForHeatingAccumulators_kW.add(
                        gc.rapidRunData.summerWeekConsumptionForHeatingAccumulators_kW
                );
                rapidRunData.summerWeekEnergyProductionAccumulator_kW.add(
                        gc.rapidRunData.summerWeekEnergyProductionAccumulator_kW
                );
                rapidRunData.summerWeekFinalEnergyConsumptionAccumulator_kW.add(
                        gc.rapidRunData.summerWeekFinalEnergyConsumptionAccumulator_kW
                );
                rapidRunData.summerWeekEnergyCurtailedAccumulator_kW.add(gc.rapidRunData.summerWeekEnergyCurtailedAccumulator_kW);
                rapidRunData.summerWeekPrimaryEnergyProductionHeatpumpsAccumulator_kW.add(
                        gc.rapidRunData.summerWeekPrimaryEnergyProductionHeatpumpsAccumulator_kW
                );
                rapidRunData.assetFlowsSummerWeekAccumulators_kW.add(gc.rapidRunData.assetFlowsSummerWeekAccumulators_kW);
                // Winterweek
                rapidRunData.winterWeekBalanceAccumulators_kW.add(
                        gc.rapidRunData.winterWeekBalanceAccumulators_kW
                );
                rapidRunData.winterWeekConsumptionAccumulators_kW.add(
                        gc.rapidRunData.winterWeekConsumptionAccumulators_kW
                );
                rapidRunData.winterWeekProductionAccumulators_kW.add(
                        gc.rapidRunData.winterWeekProductionAccumulators_kW
                );
                rapidRunData.winterWeekHeatFromEnergyCarrierAccumulators_kW.add(
                        gc.rapidRunData.winterWeekHeatFromEnergyCarrierAccumulators_kW
                );
                rapidRunData.winterWeekConsumptionForHeatingAccumulators_kW.add(
                        gc.rapidRunData.winterWeekConsumptionForHeatingAccumulators_kW
                );
                rapidRunData.winterWeekEnergyProductionAccumulator_kW.add(
                        gc.rapidRunData.winterWeekEnergyProductionAccumulator_kW
                );
                rapidRunData.winterWeekFinalEnergyConsumptionAccumulator_kW.add(
                        gc.rapidRunData.winterWeekFinalEnergyConsumptionAccumulator_kW
                );
                rapidRunData.winterWeekEnergyCurtailedAccumulator_kW.add(gc.rapidRunData.winterWeekEnergyCurtailedAccumulator_kW);
                rapidRunData.winterWeekPrimaryEnergyProductionHeatpumpsAccumulator_kW.add(
                        gc.rapidRunData.winterWeekPrimaryEnergyProductionHeatpumpsAccumulator_kW
                );
                rapidRunData.assetFlowsWinterWeekAccumulators_kW.add(gc.rapidRunData.assetFlowsWinterWeekAccumulators_kW);
            }
        }
        // This is only true because we have no customers and only members of the Coop for this
        // implementation
        totalOwnElectricityProductionAccumulator_kW = rapidRunData.dailyAverageProductionAccumulators_kW.get(
                OL_EnergyCarriers.ELECTRICITY
        );
        // summerWeekOwnElectricityProductionAccumulator_kW =
        // summerWeekProductionAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY);
        // winterWeekOwnElectricityProductionAccumulator_kW =
        // winterWeekProductionAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY);
    }

    public void initializeCustomCoop(List<GridConnection> gcList, TimeParameters timeParameters) {
        memberGridConnections.addAll(gcList);
        // Basic initialization
        initialize(timeParameters);
        // Collect live datasets
        collectGridConnectionLiveData();

        boolean allGCHaveRapidRun = true;
        boolean allGCHaveOriginalRapidRun = true;
        for (GridConnection GC : memberGridConnections) {
            if (GC.rapidRunData == null && GC.isActive) {
                allGCHaveRapidRun = false;
            }
            if (GC.originalRapidRunData == null && GC.isActive) {
                allGCHaveOriginalRapidRun = false;
            }
            if (!allGCHaveRapidRun && !allGCHaveOriginalRapidRun) {
                break;
            }
        }

        if (allGCHaveRapidRun) {
            // Create rapid run data class used to store combined values of the members
            createAndInitializeRapidRunDataClass(timeParameters);
            // Collect current totals
            collectGridConnectionRapidRunData();
            // Calculate KPIs
            calculateKeyPerformanceIndicators();
        }

        if (allGCHaveOriginalRapidRun) {
            // Create rapid run data class used to store combined values of the members
            createAndInitializeOriginalRapidRunDataClass(timeParameters);
            // Collect current totals
            collectGridConnectionOriginalRapidRunData();
            // Calculate orignial KPIs
            getOriginalCumulativeIndividualGCValues();
        }
    }

    void getCumulativeIndividualGCValues() {
        // Self consumption and sufficiency
        cumulativeIndividualSelfconsumptionElectricity_MWh = 0;
        cumulativeIndividualSelfconsumptionElectricity_fr = 0;
        cumulativeIndividualSelfSufficiencyElectricity_fr = 0;

        cumulativeIndividualSelfconsumptionEnergy_MWh = 0;
        cumulativeIndividualSelfconsumptionEnergy_fr = 0;
        cumulativeIndividualSelfSufficiencyEnergy_fr = 0;
        // Max peaks
        cumulativeIndividualPeakDelivery_kW = 0;
        cumulativeIndividualPeakFeedin_kW = 0;

        cumulativeIndividualPeakDeliveryOriginal_kW = 0;
        cumulativeIndividualPeakFeedinOriginal_kW = 0;
        // Loop over membered grid connections
        for (GridConnection GC : memberGridConnections) {
            if (GC.isActive) {
                // Add self consumption of gc individually
                cumulativeIndividualSelfconsumptionElectricity_MWh += GC.rapidRunData.getTotalElectricitySelfConsumed_MWh();
                cumulativeIndividualSelfconsumptionEnergy_MWh += GC.rapidRunData.getTotalEnergySelfConsumed_MWh();
                // Add all peaks for member grid connections
                cumulativeIndividualPeakDelivery_kW += GC.rapidRunData.getPeakDelivery_kW();
                cumulativeIndividualPeakFeedin_kW += GC.rapidRunData.getPeakFeedin_kW();

                if (originalRapidRunData != null && GC.originalRapidRunData != null) {
                    cumulativeIndividualPeakDeliveryOriginal_kW += GC.originalRapidRunData.getPeakDelivery_kW();
                    cumulativeIndividualPeakFeedinOriginal_kW += GC.originalRapidRunData.getPeakFeedin_kW();
                }
            }
        }
        // Add all max peaks of GC
        // Do this also for the 'child' coops
        for (Agent a : coopMembers) {
            // Take 'behind the meter' production and consumption!
            if (a instanceof EnergyCoop) {
                EnergyCoop energyCoop = (EnergyCoop) a;
                energyCoop.getCumulativeIndividualGCValues();
                cumulativeIndividualSelfconsumptionElectricity_MWh += energyCoop.cumulativeIndividualSelfconsumptionElectricity_MWh;
                cumulativeIndividualPeakDelivery_kW += energyCoop.cumulativeIndividualPeakDelivery_kW;
                cumulativeIndividualPeakFeedin_kW += energyCoop.cumulativeIndividualPeakFeedin_kW;

                if (originalRapidRunData != null && energyCoop.originalRapidRunData != null) {
                    cumulativeIndividualPeakDeliveryOriginal_kW += energyCoop.cumulativeIndividualPeakDeliveryOriginal_kW;
                    cumulativeIndividualPeakFeedinOriginal_kW += energyCoop.cumulativeIndividualPeakFeedinOriginal_kW;
                }
            }
        }

        cumulativeIndividualSelfconsumptionElectricity_fr = rapidRunData.getTotalElectricityProduced_MWh() > 0
                ? cumulativeIndividualSelfconsumptionElectricity_MWh / rapidRunData.getTotalElectricityProduced_MWh()
                : 0;
        cumulativeIndividualSelfSufficiencyElectricity_fr = rapidRunData.getTotalElectricityConsumed_MWh() > 0
                ? cumulativeIndividualSelfconsumptionElectricity_MWh / rapidRunData.getTotalElectricityConsumed_MWh()
                : 0;

        cumulativeIndividualSelfconsumptionEnergy_fr = rapidRunData.getTotalEnergyProduced_MWh() > 0
                ? cumulativeIndividualSelfconsumptionEnergy_MWh / rapidRunData.getTotalEnergyProduced_MWh()
                : 0;
        cumulativeIndividualSelfSufficiencyEnergy_fr = rapidRunData.getTotalEnergyConsumed_MWh() > 0
                ? cumulativeIndividualSelfconsumptionEnergy_MWh / rapidRunData.getTotalEnergyConsumed_MWh()
                : 0;
    }

    HashSet<GridConnection> getAllChildMemberGridConnectionsRecursion(
            HashSet<GridConnection> allMemberGridConnections
    ) {
        // Add to collection
        allMemberGridConnections.addAll(this.memberGridConnections);
        // Recursive loop (repeat this function till bottom)
        List<Actor> childCoops = findAll(coopMembers, coopMember -> coopMember instanceof EnergyCoop);

        if (childCoops.size() == 0) {
            return allMemberGridConnections;
        } else {
            for (Agent childCoop : childCoops) {
                ((EnergyCoop) childCoop).getAllChildMemberGridConnectionsRecursion(allMemberGridConnections);
            }
            return allMemberGridConnections;
        }
    }

    HashSet<GridConnection> getAllChildCustomerGridConnectionsRecursion(
            HashSet<GridConnection> allCustomerGridConnections
    ) {
        // Add to collection
        allCustomerGridConnections.addAll(this.customerGridConnections);
        // Recursive loop (repeat this function till bottom)
        List<Actor> childCoops = findAll(coopCustomers, coopCustomer -> coopCustomer instanceof EnergyCoop);
        if (childCoops.size() == 0) {
            return allCustomerGridConnections;
        } else {
            for (Agent childCoop : childCoops) {
                ((EnergyCoop) childCoop).getAllChildCustomerGridConnectionsRecursion(allCustomerGridConnections);
            }
            return allCustomerGridConnections;
        }
    }

    void rapidRunDataLogging(TimeVariables timeVariables) {
        // EnergyCoop specific
        totalOwnElectricityProductionAccumulator_kW.addStep(currentOwnElectricityProduction_kW);
        totalCustomerDeliveryAccumulator_kW.addStep(currentCustomerDelivery_kW);
        totalCustomerFeedInAccumulator_kW.addStep(currentCustomerFeedIn_kW);
        // Run rapid data logging
        rapidRunData.addTimeStep(
                currentBalanceFlowsMap_kW,
                currentConsumptionFlowsMap_kW,
                currentProductionFlowsMap_kW,
                heatFromEnergyCarrierFlowsMap_kW,
                consumptionForHeatingFlowsMap_kW,
                currentAssetFlowsMap_kW,
                currentPrimaryEnergyProduction_kW,
                currentFinalEnergyConsumption_kW,
                currentPrimaryEnergyProductionHeatpumps_kW,
                currentEnergyCurtailed_kW,
                batteryStoredEnergy_kWh / 1000,
                timeVariables
        );
    }

    void recalculateStateOfChargeDataSetLive() {
        double totalInstalledBatteryStorageCapacity_MWh = getTotalInstalledBatteryStorageCapacity_MWh();

        double currentStateOfCharge = 0;
        int liveWeekSize = liveData.batteryStoredEnergyLiveWeek_MWh.size();

        for (int i = 0; i < liveWeekSize; i++) {
            if (totalInstalledBatteryStorageCapacity_MWh > 0) {
                currentStateOfCharge = liveData.batteryStoredEnergyLiveWeek_MWh.getY(i) / totalInstalledBatteryStorageCapacity_MWh;
            } else {
                currentStateOfCharge = 0;
            }
            liveData.batteryStateOfCharge_fr.add(
                    liveData.batteryStoredEnergyLiveWeek_MWh.getX(i),
                    roundToDecimal(currentStateOfCharge, 3)
            );
        }
    }

    double getTotalInstalledBatteryStorageCapacity_MWh() {
        double installedBatteryStorageCapacity_MWh = 0.0;
        for (GridConnection gc : memberGridConnections) {
            if (gc.batteryAsset != null) {
                installedBatteryStorageCapacity_MWh += gc.batteryAsset.getStorageCapacity_kWh() / 1000.0;
            }
        }
        for (Agent agent : coopMembers) {
            if (agent instanceof EnergyCoop coop) {
                installedBatteryStorageCapacity_MWh += coop.getTotalInstalledBatteryStorageCapacity_MWh();
            }
        }
        return installedBatteryStorageCapacity_MWh;
    }

    void createAndInitializeRapidRunDataClass(TimeParameters timeParameters) {
        // Create rapid run data class used to collect rapid run data of other gc
        rapidRunData = new RapidRunData(timeParameters, true);
        rapidRunData.assetsMetaData = new AssetsMetaData(this);

        EnumSet<OL_EnergyCarriers> activeEnergyCarriersRapidRun = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        EnumSet<OL_EnergyCarriers> activeConsumptionEnergyCarriersRapidRun = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        EnumSet<OL_EnergyCarriers> activeProductionEnergyCarriersRapidRun = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        EnumSet<OL_AssetFlowCategories> activeAssetFlowsRapidRun = EnumSet.noneOf(OL_AssetFlowCategories.class);
        Map<OL_EnergyAssetType, Double> numberOfActiveAssetsRapidRunMap = new HashMap<>();
        Map<OL_EnergyAssetType, Double> activeAssetsCapacityRapidRunMap_kW = new HashMap<>();
        Map<OL_EnergyAssetType, Double> activeAssetsStorageCapacityRapidRunMap_kWh = new HashMap<>();
        // Need to do this, for if the sliders have changed, otherwise potential errors/missing data
        boolean storeTotalAssetFlows = true;
        for (GridConnection GC : memberGridConnections) {
            if (GC.isActive) {
                activeEnergyCarriersRapidRun.addAll(GC.rapidRunData.activeEnergyCarriers);
                activeConsumptionEnergyCarriersRapidRun.addAll(GC.rapidRunData.activeConsumptionEnergyCarriers);
                activeProductionEnergyCarriersRapidRun.addAll(GC.rapidRunData.activeProductionEnergyCarriers);
                activeAssetFlowsRapidRun.addAll(GC.rapidRunData.assetsMetaData.activeAssetFlows);
                GC.rapidRunData.assetsMetaData
                    .getNumberOfActiveAssetsMap()
                    .forEach((key, value) -> numberOfActiveAssetsRapidRunMap.merge(key, value, Double::sum));
                GC.rapidRunData.assetsMetaData
                    .getActiveAssetsCapacityMap()
                    .forEach((key, value) -> activeAssetsCapacityRapidRunMap_kW.merge(key, value, Double::sum));
                GC.rapidRunData.assetsMetaData
                    .getActiveAssetsStorageCapacityMap()
                    .forEach((key, value) -> activeAssetsStorageCapacityRapidRunMap_kWh.merge(key, value, Double::sum));

                if (GC.rapidRunData.getStoreTotalAssetFlows() == false) {
                    storeTotalAssetFlows = false;
                }
            }
        }
        // Adjust StoreTotalAssetFlows accordingly to the member data
        rapidRunData.setStoreTotalAssetFlows(storeTotalAssetFlows);
        // For now assumed to stay the same even after slider change: can't see rapid run graphs anyway
        // after slider change
        rapidRunData.connectionMetaData = liveConnectionMetaData.getClone();
        // Initialize the rapid run data
        rapidRunData.initializeAccumulators(
                activeEnergyCarriersRapidRun,
                activeConsumptionEnergyCarriersRapidRun,
                activeProductionEnergyCarriersRapidRun,
                activeAssetFlowsRapidRun
        );
        // Initialize the asset maps
        rapidRunData.assetsMetaData.setActiveAssetsInformationMaps(
                numberOfActiveAssetsRapidRunMap,
                activeAssetsCapacityRapidRunMap_kW,
                activeAssetsStorageCapacityRapidRunMap_kWh
        );
    }

    public void operateAggregatorEnergyManagement(TimeVariables timeVariables) {
        if (aggregatorEnergyManagement != null) {
            aggregatorEnergyManagement.operateAggregatorEnergyManagement(timeVariables);
        }
    }

    private void collectGridConnectionOriginalRapidRunData() {
        // Make collective profiles, electricity per timestep, other energy carriers per day!
        for (GridConnection gc : memberGridConnections) {
            if (gc.isActive) {
                // Totals
                originalRapidRunData.totalBalanceAccumulators_kW.add(
                        gc.originalRapidRunData.totalBalanceAccumulators_kW
                );
                originalRapidRunData.totalHeatFromEnergyCarrierAccumulators_kW.add(
                        gc.originalRapidRunData.totalHeatFromEnergyCarrierAccumulators_kW
                );
                originalRapidRunData.totalConsumptionForHeatingAccumulators_kW.add(
                        gc.originalRapidRunData.totalConsumptionForHeatingAccumulators_kW
                );
                originalRapidRunData.dailyAverageConsumptionAccumulators_kW.add(
                        gc.originalRapidRunData.dailyAverageConsumptionAccumulators_kW
                );
                originalRapidRunData.dailyAverageProductionAccumulators_kW.add(
                        gc.originalRapidRunData.dailyAverageProductionAccumulators_kW
                );
                originalRapidRunData.dailyAverageEnergyProductionAccumulator_kW.add(
                        gc.originalRapidRunData.dailyAverageEnergyProductionAccumulator_kW
                );
                originalRapidRunData.dailyAverageFinalEnergyConsumptionAccumulator_kW.add(
                        gc.originalRapidRunData.dailyAverageFinalEnergyConsumptionAccumulator_kW
                );
                originalRapidRunData.totalEnergyCurtailedAccumulator_kW.add(
                        gc.originalRapidRunData.totalEnergyCurtailedAccumulator_kW
                );
                originalRapidRunData.totalPrimaryEnergyProductionHeatpumpsAccumulator_kW.add(
                        gc.originalRapidRunData.totalPrimaryEnergyProductionHeatpumpsAccumulator_kW
                );
                originalRapidRunData.assetFlowsAccumulators_kW.add(
                        gc.originalRapidRunData.assetFlowsAccumulators_kW
                );
                // Daytime
                originalRapidRunData.daytimeElectricityConsumptionAccumulator_kW.add(
                        gc.originalRapidRunData.daytimeElectricityConsumptionAccumulator_kW
                );
                originalRapidRunData.daytimeElectricityProductionAccumulator_kW.add(
                        gc.originalRapidRunData.daytimeElectricityProductionAccumulator_kW
                );
                originalRapidRunData.daytimeEnergyProductionAccumulator_kW.add(
                        gc.originalRapidRunData.daytimeEnergyProductionAccumulator_kW
                );
                originalRapidRunData.daytimeFinalEnergyConsumptionAccumulator_kW.add(
                        gc.originalRapidRunData.daytimeFinalEnergyConsumptionAccumulator_kW
                );
                originalRapidRunData.daytimeImportsAccumulators_kW.add(gc.originalRapidRunData.daytimeImportsAccumulators_kW);
                originalRapidRunData.daytimeExportsAccumulators_kW.add(gc.originalRapidRunData.daytimeExportsAccumulators_kW);
                originalRapidRunData.daytimeHeatFromEnergyCarrierAccumulators_kW.add(
                        gc.originalRapidRunData.daytimeHeatFromEnergyCarrierAccumulators_kW
                );
                originalRapidRunData.daytimeConsumptionForHeatingAccumulators_kW.add(
                        gc.originalRapidRunData.daytimeConsumptionForHeatingAccumulators_kW
                );
                originalRapidRunData.daytimePrimaryEnergyProductionHeatpumpsAccumulator_kW.add(
                        gc.originalRapidRunData.daytimePrimaryEnergyProductionHeatpumpsAccumulator_kW
                );
                originalRapidRunData.assetFlowsDaytimeAccumulators_kW.add(gc.originalRapidRunData.assetFlowsDaytimeAccumulators_kW);
                // Weekend
                originalRapidRunData.weekendElectricityConsumptionAccumulator_kW.add(
                        gc.originalRapidRunData.weekendElectricityConsumptionAccumulator_kW
                );
                originalRapidRunData.weekendElectricityProductionAccumulator_kW.add(
                        gc.originalRapidRunData.weekendElectricityProductionAccumulator_kW
                );
                originalRapidRunData.weekendEnergyProductionAccumulator_kW.add(
                        gc.originalRapidRunData.weekendEnergyProductionAccumulator_kW
                );
                originalRapidRunData.weekendFinalEnergyConsumptionAccumulator_kW.add(
                        gc.originalRapidRunData.weekendFinalEnergyConsumptionAccumulator_kW
                );
                originalRapidRunData.weekendImportsAccumulators_kW.add(gc.originalRapidRunData.weekendImportsAccumulators_kW);
                originalRapidRunData.weekendExportsAccumulators_kW.add(gc.originalRapidRunData.weekendExportsAccumulators_kW);
                originalRapidRunData.weekendHeatFromEnergyCarrierAccumulators_kW.add(
                        gc.originalRapidRunData.weekendHeatFromEnergyCarrierAccumulators_kW
                );
                originalRapidRunData.weekendConsumptionForHeatingAccumulators_kW.add(
                        gc.originalRapidRunData.weekendConsumptionForHeatingAccumulators_kW
                );
                originalRapidRunData.weekendPrimaryEnergyProductionHeatpumpsAccumulator_kW.add(
                        gc.originalRapidRunData.weekendPrimaryEnergyProductionHeatpumpsAccumulator_kW
                );
                originalRapidRunData.assetFlowsWeekendAccumulators_kW.add(gc.originalRapidRunData.assetFlowsWeekendAccumulators_kW);
                // Summerweek
                originalRapidRunData.summerWeekBalanceAccumulators_kW.add(
                        gc.originalRapidRunData.summerWeekBalanceAccumulators_kW
                );
                originalRapidRunData.summerWeekConsumptionAccumulators_kW.add(
                        gc.originalRapidRunData.summerWeekConsumptionAccumulators_kW
                );
                originalRapidRunData.summerWeekProductionAccumulators_kW.add(
                        gc.originalRapidRunData.summerWeekProductionAccumulators_kW
                );
                originalRapidRunData.summerWeekHeatFromEnergyCarrierAccumulators_kW.add(
                        gc.originalRapidRunData.summerWeekHeatFromEnergyCarrierAccumulators_kW
                );
                originalRapidRunData.summerWeekConsumptionForHeatingAccumulators_kW.add(
                        gc.originalRapidRunData.summerWeekConsumptionForHeatingAccumulators_kW
                );
                originalRapidRunData.summerWeekEnergyProductionAccumulator_kW.add(
                        gc.originalRapidRunData.summerWeekEnergyProductionAccumulator_kW
                );
                originalRapidRunData.summerWeekFinalEnergyConsumptionAccumulator_kW.add(
                        gc.originalRapidRunData.summerWeekFinalEnergyConsumptionAccumulator_kW
                );
                originalRapidRunData.summerWeekEnergyCurtailedAccumulator_kW.add(
                        gc.originalRapidRunData.summerWeekEnergyCurtailedAccumulator_kW
                );
                originalRapidRunData.summerWeekPrimaryEnergyProductionHeatpumpsAccumulator_kW.add(
                        gc.originalRapidRunData.summerWeekPrimaryEnergyProductionHeatpumpsAccumulator_kW
                );
                originalRapidRunData.assetFlowsSummerWeekAccumulators_kW.add(
                        gc.originalRapidRunData.assetFlowsSummerWeekAccumulators_kW
                );
                // Winterweek
                originalRapidRunData.winterWeekBalanceAccumulators_kW.add(
                        gc.originalRapidRunData.winterWeekBalanceAccumulators_kW
                );
                originalRapidRunData.winterWeekConsumptionAccumulators_kW.add(
                        gc.originalRapidRunData.winterWeekConsumptionAccumulators_kW
                );
                originalRapidRunData.winterWeekProductionAccumulators_kW.add(
                        gc.originalRapidRunData.winterWeekProductionAccumulators_kW
                );
                originalRapidRunData.winterWeekHeatFromEnergyCarrierAccumulators_kW.add(
                        gc.originalRapidRunData.winterWeekHeatFromEnergyCarrierAccumulators_kW
                );
                originalRapidRunData.winterWeekConsumptionForHeatingAccumulators_kW.add(
                        gc.originalRapidRunData.winterWeekConsumptionForHeatingAccumulators_kW
                );
                originalRapidRunData.winterWeekEnergyProductionAccumulator_kW.add(
                        gc.originalRapidRunData.winterWeekEnergyProductionAccumulator_kW
                );
                originalRapidRunData.winterWeekFinalEnergyConsumptionAccumulator_kW.add(
                        gc.originalRapidRunData.winterWeekFinalEnergyConsumptionAccumulator_kW
                );
                originalRapidRunData.winterWeekEnergyCurtailedAccumulator_kW.add(
                        gc.originalRapidRunData.winterWeekEnergyCurtailedAccumulator_kW
                );
                originalRapidRunData.winterWeekPrimaryEnergyProductionHeatpumpsAccumulator_kW.add(
                        gc.originalRapidRunData.winterWeekPrimaryEnergyProductionHeatpumpsAccumulator_kW
                );
                originalRapidRunData.assetFlowsWinterWeekAccumulators_kW.add(
                        gc.originalRapidRunData.assetFlowsWinterWeekAccumulators_kW
                );
            }
        }
    }

    void createAndInitializeOriginalRapidRunDataClass(TimeParameters timeParameters) {
        // Create rapid run data class used to collect rapid run data of other gc
        originalRapidRunData = new RapidRunData(timeParameters, true);
        originalRapidRunData.assetsMetaData = new AssetsMetaData(this);

        EnumSet<OL_EnergyCarriers> activeEnergyCarriersRapidRun = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        EnumSet<OL_EnergyCarriers> activeConsumptionEnergyCarriersRapidRun = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        EnumSet<OL_EnergyCarriers> activeProductionEnergyCarriersRapidRun = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        EnumSet<OL_AssetFlowCategories> activeAssetFlowsRapidRun = EnumSet.noneOf(OL_AssetFlowCategories.class);
        Map<OL_EnergyAssetType, Double> numberOfActiveAssetsRapidRunMap = new HashMap<>();
        Map<OL_EnergyAssetType, Double> activeAssetsCapacityRapidRunMap_kW = new HashMap<>();
        Map<OL_EnergyAssetType, Double> activeAssetsStorageCapacityRapidRunMap_kWh = new HashMap<>();
        // Need to do this, for if the sliders have changed, otherwise potential errors/missing data
        // ????
        boolean storeTotalAssetFlows = true;
        for (GridConnection GC : memberGridConnections) {
            if (GC.isActive) {
                activeEnergyCarriersRapidRun.addAll(GC.originalRapidRunData.activeEnergyCarriers);
                activeConsumptionEnergyCarriersRapidRun.addAll(
                        GC.originalRapidRunData.activeConsumptionEnergyCarriers
                );
                activeProductionEnergyCarriersRapidRun.addAll(GC.originalRapidRunData.activeProductionEnergyCarriers);
                activeAssetFlowsRapidRun.addAll(GC.originalRapidRunData.assetsMetaData.activeAssetFlows);
                GC.originalRapidRunData.assetsMetaData
                    .getNumberOfActiveAssetsMap()
                    .forEach((key, value) -> numberOfActiveAssetsRapidRunMap.merge(key, value, Double::sum));
                GC.originalRapidRunData.assetsMetaData
                    .getActiveAssetsCapacityMap()
                    .forEach((key, value) -> activeAssetsCapacityRapidRunMap_kW.merge(key, value, Double::sum));
                GC.originalRapidRunData.assetsMetaData
                    .getActiveAssetsStorageCapacityMap()
                    .forEach((key, value) -> activeAssetsStorageCapacityRapidRunMap_kWh.merge(key, value, Double::sum));

                if (GC.rapidRunData.getStoreTotalAssetFlows() == false) {
                    storeTotalAssetFlows = false;
                }
            }
        }
        // Adjust StoreTotalAssetFlows accordingly to the member data
        originalRapidRunData.setStoreTotalAssetFlows(storeTotalAssetFlows);
        // For now assumed to stay the same even after slider change: can't see rapid run graphs anyway
        // after slider change
        originalRapidRunData.connectionMetaData = liveConnectionMetaData.getClone();
        // Initialize the rapid run data
        originalRapidRunData.initializeAccumulators(
                activeEnergyCarriersRapidRun,
                activeConsumptionEnergyCarriersRapidRun,
                activeProductionEnergyCarriersRapidRun,
                activeAssetFlowsRapidRun
        );
        // Initialize the asset maps
        originalRapidRunData.assetsMetaData.setActiveAssetsInformationMaps(
                numberOfActiveAssetsRapidRunMap,
                activeAssetsCapacityRapidRunMap_kW,
                activeAssetsStorageCapacityRapidRunMap_kWh
        );
    }

    void getOriginalCumulativeIndividualGCValues() {
        cumulativeIndividualPeakDeliveryOriginal_kW = 0;
        cumulativeIndividualPeakFeedinOriginal_kW = 0;
        // Loop over membered grid connections
        for (GridConnection GC : memberGridConnections) {
            if (GC.isActive) {
                // Add all peaks for member grid connections
                cumulativeIndividualPeakDeliveryOriginal_kW += GC.originalRapidRunData.getPeakDelivery_kW();
                cumulativeIndividualPeakFeedinOriginal_kW += GC.originalRapidRunData.getPeakFeedin_kW();
            }
        }
        for (Agent a : coopMembers) {
            // Take 'behind the meter' production and consumption!
            if (a instanceof EnergyCoop) {
                EnergyCoop energyCoop = (EnergyCoop) a;
                energyCoop.getOriginalCumulativeIndividualGCValues();

                if (originalRapidRunData != null && energyCoop.originalRapidRunData != null) {
                    cumulativeIndividualPeakDeliveryOriginal_kW += energyCoop.cumulativeIndividualPeakDeliveryOriginal_kW;
                    cumulativeIndividualPeakFeedinOriginal_kW += energyCoop.cumulativeIndividualPeakFeedinOriginal_kW;
                }
            }
        }
    }

    public double getCurrentInstalledBatteryCapacity_kWh() {
        double currentInstalledBatteryCapacity_kWh = 0.0;
        for (GridConnection gc : memberGridConnections) {
            if (gc.isActive()) {
                currentInstalledBatteryCapacity_kWh += gc.getCurrentInstalledBatteryCapacity_kWh();
            }
        }
        for (Actor actor : coopMembers) {
            if (actor instanceof EnergyCoop coop) {
                currentInstalledBatteryCapacity_kWh += coop.getCurrentInstalledBatteryCapacity_kWh();
            }
        }
        return currentInstalledBatteryCapacity_kWh;
    }
}
