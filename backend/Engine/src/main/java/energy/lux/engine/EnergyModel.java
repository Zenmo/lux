package energy.lux.engine;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import com.fasterxml.jackson.annotation.*;
import energy.lux.engine.actors.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.datastructures.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gis.*;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.BatteryManagementPeakShaving;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.I_HeatingManagement;
import energy.lux.engine.optionlists.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.stream.Collectors;
import org.apache.commons.lang3.tuple.Triple;

public class EnergyModel extends Agent implements I_EnergyData {
    public AgentLink connections = new AgentLink();
    public ArrayList<GridNode> gridNodes = new ArrayList<GridNode>();

    public GridNode addGridNode() {
        GridNode __e = new GridNode();
        gridNodes.add(__e);
        return __e;
    }

    public void removeGridNode(GridNode __e) {
        gridNodes.remove(__e);
    }

    public ArrayList<GridConnection> defaultGridConnections = new ArrayList<GridConnection>();

    public GridConnection addGridConnection() {
        GridConnection __e = new GridConnection();
        defaultGridConnections.add(__e);
        return __e;
    }

    public void removeGridConnection(GridConnection __e) {
        defaultGridConnections.remove(__e);
    }

    public ArrayList<ConnectionOwner> addedConnectionOwners = new ArrayList<ConnectionOwner>();

    public ConnectionOwner addConnectionOwner() {
        ConnectionOwner __e = new ConnectionOwner();
        addedConnectionOwners.add(__e);
        return __e;
    }

    public void removeConnectionOwner(ConnectionOwner __e) {
        addedConnectionOwners.remove(__e);
    }

    public ArrayList<EnergyCoop> energyCoops = new ArrayList<EnergyCoop>();

    // L4.5: reproduceer de AnyLogic-populatie-add-lifecycle (auto-onCreate) verbatim zoals de loader
    // dat
    // handmatig doet voor elk ander agent (gc-init-flex, Loader r.42-44 / r.420-423): zonder
    // energyModel
    // + onCreate is liveData null en NPE't addEnergyCoop -> initializeCustomCoop ->
    // initialize (r.631).
    // Enige aanroeper is addEnergyCoop, dat daardoor verbatim kan blijven; onCreate vereist
    // energyModel eerst.
    public EnergyCoop addEmptyEnergyCoop(String uid) {
        EnergyCoop __e = new EnergyCoop(uid);
        energyCoops.add(__e);
        __e.energyModel = this;
        __e.onCreate();
        return __e;
    }

    public void removeEnergyCoopFromList(EnergyCoop __e) {
        energyCoops.remove(__e);
    }

    public ArrayList<GridOperator> gridOperators = new ArrayList<GridOperator>();

    public GridOperator addGridOperator() {
        GridOperator __e = new GridOperator();
        gridOperators.add(__e);
        return __e;
    }

    public void removeGridOperator(GridOperator __e) {
        gridOperators.remove(__e);
    }

    /**
     * The single national energy market. AnyLogic auto-instantiated this as an embedded agent; headless gets the
     * same thing as a field default, so it is non-null from construction — {@link #updatePricesForNextTimestep}
     * and the price-driven battery management can read it without the Loader having wired it first.
     *
     * <p>(Open question carried over from the Loader: do we keep this? One battery management class uses it for
     * the EPEX price; most classes read the price straight off the profile pointer.)
     */
    public final NationalEnergyMarket nationalEnergyMarket = createNationalEnergyMarket();

    /** Back-reference wiring for the {@link #nationalEnergyMarket} field default: the market reads
     *  {@code energyModel.dayAheadElectricityPricingProfilePointer_eurpMWh} when its price updates, so it needs its owner.
     *  Safe from a field initializer — the market only STORES the reference here, it reads nothing yet. */
    private NationalEnergyMarket createNationalEnergyMarket() {
        NationalEnergyMarket market = new NationalEnergyMarket();
        market.energyModel = this;
        return market;
    }

    public ArrayList<GCHouse> houses = new ArrayList<GCHouse>();

    public GCHouse addHouse() {
        GCHouse __e = new GCHouse();
        houses.add(__e);
        return __e;
    }

    public void removeHouse(GCHouse __e) {
        houses.remove(__e);
    }

    public ArrayList<GCDistrictHeating> districtHeatingSystems = new ArrayList<GCDistrictHeating>();

    public GCDistrictHeating addDistrictHeatingSystem() {
        GCDistrictHeating __e = new GCDistrictHeating();
        districtHeatingSystems.add(__e);
        return __e;
    }

    public void removeDistrictHeatingSystem(GCDistrictHeating __e) {
        districtHeatingSystems.remove(__e);
    }

    public ArrayList<GCEnergyProduction> energyProductionSites = new ArrayList<GCEnergyProduction>();

    public GCEnergyProduction addEnergyProductionSite() {
        GCEnergyProduction __e = new GCEnergyProduction();
        energyProductionSites.add(__e);
        return __e;
    }

    public void removeEnergyProductionSite(GCEnergyProduction __e) {
        energyProductionSites.remove(__e);
    }

    public ArrayList<GCEnergyConversion> energyConversionSites = new ArrayList<GCEnergyConversion>();

    public GCEnergyConversion addEnergyConversionSite() {
        GCEnergyConversion __e = new GCEnergyConversion();
        energyConversionSites.add(__e);
        return __e;
    }

    public void removeEnergyConversionSite(GCEnergyConversion __e) {
        energyConversionSites.remove(__e);
    }

    public ArrayList<GCUtility> utilityConnections = new ArrayList<GCUtility>();

    public GCUtility addUtilityConnection() {
        GCUtility __e = new GCUtility();
        utilityConnections.add(__e);
        return __e;
    }

    public void removeUtilityConnection(GCUtility __e) {
        utilityConnections.remove(__e);
    }

    public ArrayList<GCGridBattery> gridBatteries = new ArrayList<GCGridBattery>();

    public GCGridBattery addGridBattery() {
        GCGridBattery __e = new GCGridBattery();
        gridBatteries.add(__e);
        return __e;
    }

    public void removeGridBattery(GCGridBattery __e) {
        gridBatteries.remove(__e);
    }

    public ArrayList<GISBuilding> gisBuildings = new ArrayList<GISBuilding>();

    public GISBuilding addGISBuilding() {
        GISBuilding __e = new GISBuilding();
        gisBuildings.add(__e);
        return __e;
    }

    public void removeGISBuilding(GISBuilding __e) {
        gisBuildings.remove(__e);
    }

    public ArrayList<GISObject> gisObjects = new ArrayList<GISObject>();

    public GISObject addGISObject() {
        GISObject __e = new GISObject();
        gisObjects.add(__e);
        return __e;
    }

    public void removeGISObject(GISObject __e) {
        gisObjects.remove(__e);
    }

    public ArrayList<GISParcel> gisParcels = new ArrayList<GISParcel>();

    public GISParcel addGISParcel() {
        GISParcel __e = new GISParcel();
        gisParcels.add(__e);
        return __e;
    }

    public void removeGISParcel(GISParcel __e) {
        gisParcels.remove(__e);
    }

    public ArrayList<GCPublicCharger> publicChargers = new ArrayList<GCPublicCharger>();

    public GCPublicCharger addPublicCharger() {
        GCPublicCharger __e = new GCPublicCharger();
        publicChargers.add(__e);
        return __e;
    }

    public void removePublicCharger(GCPublicCharger __e) {
        publicChargers.remove(__e);
    }

    public ArrayList<GCNeighborhood> neighborhoods = new ArrayList<GCNeighborhood>();

    public GCNeighborhood addNeighborhood() {
        GCNeighborhood __e = new GCNeighborhood();
        neighborhoods.add(__e);
        return __e;
    }

    public void removeNeighborhood(GCNeighborhood __e) {
        neighborhoods.remove(__e);
    }

    // Fraction of yearly demand in MWh per hour, multiplied by demand in MWh per year = MW for that
    // hour
    public ProfilePointer windProductionProfilePointer_fr;
    public int timeStepsElapsed = 0;
    public double totalBatteryChargeAmount_MWh;
    public double totalBatteryDischargeAmount_MWh;
    public double totalBatteryEnergyUsed_MWh;
    public double totalEnergyCurtailed_MWh;
    public double timeSeriesRuntime_ms;
    public double gridNodesRuntime_ms;
    public double gridConnectionsRuntime_ms;
    public double incentivesRuntime_ms;
    public double financialsRuntime_ms;
    public double modelSelfSufficiency_fr = 0;
    public double modelSelfConsumption_fr = 0;
    public boolean isRapidRun = false;
    public double storedEnergyDeltaSinceStart_MWh = 0;
    // Results-plumbing exposure (PORT-GAP, fold into extract_agents.py): total end-of-sim
    // stored-energy delta
    // (battery + thermal) used by the engine's own balance check (line 1207). Was a method-LOCAL —
    // promoted to
    // a field so the parity harness / results layer can assert the SAME closure the engine warns on
    // (for heat
    // runs the thermal term is non-zero: building thermal mass). No physics change; value is
    // identical.
    public double totalDeltaStoredEnergy_MWh = 0;
    public double totalEnergyProduced_MWh = 0;
    public double totalEnergySelfConsumed_MWh = 0;
    public double currentFinalEnergyConsumption_kW;
    public double currentPrimaryEnergyProduction_kW;
    public double currentEnergyCurtailed_kW;
    public double currentEnergyImport_kW;
    public double currentEnergyExport_kW;
    public double currentElectricityImport_kW;
    public double currentElectricityExport_kW;
    public double totalElectricityConsumed_MWh = 0;
    public double totalElectricityProduced_MWh = 0;
    public double totalElectricitySelfConsumed_MWh = 0;
    public double currentPrimaryEnergyProductionHeatpumps_kW;
    public double individualSelfConsumption_fr = 0;
    public double collectiveSelfConsumption_fr = 0;
    public double individualSelfSufficiency_fr = 0;
    public double keyPerformanceIndicatorCalculationsRuntime_ms = 0;
    public double electricityYieldForecast_fr;
    public double currentDynamicLineRatingFactor_fr = 1.0;
    public double minimumDynamicLineRatingFactor_fr = 2;
    public double maximumDynamicLineRatingFactor_fr = 1;
    public Accumulator totalDynamicLineRatingFactorAccumulator_f = new Accumulator(true, 0.25, 8760);
    // Fraction of yearly demand in MWh per hour, multiplied by demand in MWh per year = MW for that
    // hour
    public ProfilePointer pvProduction35DegreesSouthProfilePointer_fr;
    public ProfileForecaster windProductionProfileForecaster_fr;
    public ProfileForecaster pvProduction35DegreesSouthProfileForecaster_fr;
    public ProfileForecaster dayAheadElectricityPricingProfileForecaster_eurpMWh;
    public ProfilePointer dayAheadElectricityPricingProfilePointer_eurpMWh;
    // The electricity price per scenario year (all with the weather year of the loaded profiles).
    // dayAheadElectricityPricingProfilePointer_eurpMWh holds the price of electricityPriceScenarioYear.
    public int electricityPriceScenarioYear;
    public LinkedHashMap<Integer, ProfilePointer> electricityPricePerScenarioYear_eurpMWh = new LinkedHashMap<>();
    public FlowsMap currentBalanceFlowsMap_kW = new FlowsMap();
    public double totalEnergyImport_MWh = 0;
    public double totalEnergyExport_MWh = 0;
    public double totalEnergyConsumed_MWh = 0;
    public FlowsMap currentConsumptionFlowsMap_kW = new FlowsMap();
    public FlowsMap currentProductionFlowsMap_kW = new FlowsMap();
    public RapidRunData previousRunData = null;
    public RapidRunData rapidRunData;
    public LiveData liveData = new LiveData();
    public AssetsMetaData liveAssetsMetaData = new AssetsMetaData(this);
    public ConnectionMetaData liveConnectionMetaData = new ConnectionMetaData(this);
    // Fraction of yearly demand in MWh per hour, multiplied by demand in MWh per year = MW for that
    // hour
    public ProfilePointer pvProduction15DegreesEastWestProfilePointer_fr;
    // Fraction of yearly demand in MWh per hour, multiplied by demand in MWh per year = MW for that
    // hour
    // PORT NOTE: that AnyLogic description is copied from the production profiles and does not
    // describe
    // this field - this pointer carries ambient temperature in degC, not a fraction of yearly demand.
    public ProfilePointer ambientTemperatureProfilePointer_degC;
    public ProfileForecaster pvProduction15DegreesEastWestProfileForecaster_fr;
    public ProfileForecaster ambientTemperatureProfileForecaster_degC;
    public ValueMap<OL_AssetFlowCategories> currentAssetFlowsMap_kW = new ValueMap(OL_AssetFlowCategories.class);
    public double batteryStoredEnergy_kWh;
    public FlowsMap consumptionForHeatingFlowsMap_kW = new FlowsMap();
    public FlowsMap heatFromEnergyCarrierFlowsMap_kW = new FlowsMap();
    public int liveSimulationLoopCount = 0;
    public ProfilePointer co2EmissionFactorElectricityImportProfilePointer_kgpkWh;
    public ProfileForecaster co2EmissionFactorElectricityImportProfileForecaster_kgpkWh;
    public Map<Integer, List<ProfilePointer>> numberOfResidentsToDomesticHotWaterProfilesMap = new HashMap<>();
    // Schakelaar om optionele visualisatie-agent te creëren.
    //
    // @since: Sprint 6
    // @author: Jorrit
    // PORT NOTE: that AnyLogic description is copied from a visualisation-agent switch and does not
    // describe this field - this boolean turns parallel computation of the connection owners on.
    public boolean parallelizeConnectionOwners;
    // Boolean om paralelle berekening van gridconnections aan te zetten.
    //
    // @since: Sprint 6
    // @author: Gillis
    public boolean parallelizeGridConnections;
    public double temperatureForecastTime_h;
    @JsonIgnore public TextFile truckTripsCsv;
    @JsonIgnore public TextFile householdTripsCsv;
    @JsonIgnore public TextFile cookingPatternCsv;
    public AverageGCData averageGCData;
    // Schakelaar om optionele visualisatie-agent te creëren.
    //
    // @since: Sprint 6
    // @author: Jorrit
    // PORT NOTE: that AnyLogic description is copied from a visualisation-agent switch and does not
    // describe this field - this boolean enables DLR (dynamic line rating).
    public boolean enableDynamicLineRating;
    public boolean isInitialized;
    // Schakelaar om optionele visualisatie-agent te creëren.
    //
    // @since: Sprint 6
    // @author: Jorrit
    // PORT NOTE: that AnyLogic description is copied from a visualisation-agent switch and does not
    // describe this field - this boolean keeps the previous rapid-run result set in memory.
    public boolean storePreviousRapidRunData = true;
    public String regionName;
    public boolean isDeserialised;
    // This is an AnyLogic parameter, instead of a variable as the name might suggest, because there
    // should
    // only be one instance of this class, created at initialisation.
    public TimeVariables timeVariables;
    public TimeParameters timeParameters;
    public double pvForecastTime_h;
    public double windForecastTime_h;
    public double epexForecastTime_h;
    public double co2EmissionFactorForecastTime_h;
    public ArrayList<ConnectionOwner> connectionOwners = new ArrayList<>();
    public ArrayList<GridConnection> gridConnections = new ArrayList<>();
    public ArrayList<GridNode> gridNodesHeat = new ArrayList<>();
    public ArrayList<EAProduction> productionAssets = new ArrayList<>();
    public ArrayList<EA> ambientDependentAssets = new ArrayList<>();
    public ArrayList<EA> energyAssets = new ArrayList<>();
    public ArrayList<EAStorage> storageAssets = new ArrayList<>();
    // BP-Future port (PHASE 1, blueprint docs/handoffs/BP_FUTURE_MACHINERY_BLUEPRINT.md): per-company
    // Current/Future scenario plans, keyed by GridConnection.uid. Populated in PHASE 2, read in
    // PHASE 3+.
    // Dormant until the scenario apply/dispatch land -> no effect on any current run.
    public LinkedHashMap<String, CompanyScenarioCurrent> scenarioMapCurrent = new LinkedHashMap<>();
    public LinkedHashMap<String, CompanyScenarioFuture> scenarioMapFuture = new LinkedHashMap<>();
    public OrderedCollections orderedCollections = new OrderedCollections();
    public ArrayList<EAElectricVehicle> electricVehicles = new ArrayList<>();
    public ArrayList<Actor> actors = new ArrayList<>();
    // A subGridConnections are a subset of (children of) of GridConnections that are "part" of
    // another GC
    // and thus are not counted towards the totals.
    public ArrayList<GridConnection> subGridConnections = new ArrayList<>();
    public ArrayList<GridNode> gridNodeExecutionList = new ArrayList<>();
    // A paused GridConnection is removed from the collection gridConnections and stored in here.
    // Paused
    // GridConnections are not operated or counted towards totals.
    public ArrayList<GridConnection> pausedGridConnections = new ArrayList<>();
    public ArrayList<ProfilePointer> profiles = new ArrayList<>();
    public ArrayList<ProfileForecaster> forecasts = new ArrayList<>();
    public ArrayList<List<ChargingSessionData>> chargerProfiles = new ArrayList<>();
    // The keys are triples: ( heatingType, boolean hasBuildingThermalModel, boolean hasHeatBuffer ).
    // These
    // map to classes (not instances!) that implement the heating interface. The classes are usually
    // instantiated with the GridConnection as an argument of the constructor.
    // An example of how to use this mapping to create an instance for a triple t, and GridConnection
    // gc:
    // I_HeatingManagement x =
    // defaultHeatingStrategies.get(t).getDeclaredConstructor(GridConnection.class,
    // OL_GridConnectionHeatingType.class).newInstance(gc, heatingType);
    @JsonIgnore public LinkedHashMap<Triple<OL_GridConnectionHeatingType, Boolean, Boolean>, Class<? extends I_HeatingManagement>> defaultHeatingStrategies = new LinkedHashMap<>();

    // ---- AdditionalClassCode ----
    public OL_ResultScope getScope() {
        return OL_ResultScope.ENERGYMODEL;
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

    public static void forceSetOwner(Agent agent, AgentArrayList population) throws Exception {
        Agent owner = population.getOwner();
        Field f = Agent.class.getDeclaredField("d");
        f.setAccessible(true);
        f.set(agent, owner);
        Field field = Agent.class.getDeclaredField("j");
        field.setAccessible(true);
        field.set(agent, population);
        /*Field c = Agent.class.getDeclaredField("c");
    traceln("Field c: %s", c);
    c.setAccessible(true);
    c.toString();*/
    }

    /**
     * Self-initialising: what AnyLogic did in {@code onCreate} happens here instead, so a plain
     * {@code new EnergyModel()} is fully usable and the Loader has no init call to remember.
     *
     * <p>This is the ROOT agent, which is why it can do this and the other agents cannot: every other
     * {@code onCreate} in the engine (GridConnection, ConnectionOwner, ...) needs its {@code energyModel}
     * back-reference assigned FIRST, so their builders must construct, wire, then call onCreate. This one
     * depends on nothing external — only on its own field initialisers, which have already run by the time a
     * constructor body executes.
     */
    public EnergyModel() {
        liveData = new LiveData();
        liveData.activeEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        liveData.activeProductionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        liveData.activeConsumptionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        liveData.connectionMetaData = liveConnectionMetaData;
        liveData.assetsMetaData = liveAssetsMetaData;
    }

    // ---- Functions ----
    void updatePricesForNextTimestep() {
        // Update the dayaheadprice
        nationalEnergyMarket.updateEnergyPrice(timeParameters, timeVariables);
        for (GridOperator g : gridOperators) {
            if (g.hasCongestionPricing) {
                g.updateCongestionTariff();
            }
        }
        for (EnergyCoop e : energyCoops) {
            // e.updateEnergyPrice();
            // e.updateOtherIncentives();
            // e.setPriceBandsExperiment();
            e.updateIncentives();
        }
        /*if (parallelize) {
    	connectionOwners.parallelStream().forEach(co -> co.updateIncentives());
    } else {*/
        for (ConnectionOwner c : addedConnectionOwners) {
            c.updateIncentives();
        }
        // }
    }

    void updateTimeseries() {
        //
        profiles.forEach(p -> p.updateValue(timeVariables.getTime_h()));
        // if (enableDynamicLineRating) {
        // currentDynamicLineRatingFactor_fr = 1 + max(-0.1,windProductionProfilePointer_fr.getCurrentValue() *
        // 0.025*(30-ambientTemperatureProfilePointer_degC.getCurrentValue()) + 0.5 -
        // pvProduction35DegreesSouthProfilePointer_fr.getCurrentValue());
        // currentDynamicLineRatingFactor_fr = 1 + uniform(-0.1, 1.0);
        // minimumDynamicLineRatingFactor_fr = min (minimumDynamicLineRatingFactor_fr, currentDynamicLineRatingFactor_fr);
        // maximumDynamicLineRatingFactor_fr = max (maximumDynamicLineRatingFactor_fr, currentDynamicLineRatingFactor_fr);
        // totalDynamicLineRatingFactorAccumulator_f.addStep( currentDynamicLineRatingFactor_fr);
        /*if (currentDynamicLineRatingFactor_fr < 0.5) {
    	traceln("currentDynamicLineRatingFactor_fr is invalid! %s", currentDynamicLineRatingFactor_fr);
    	pauseSimulation();
    }*/
        // }
        // traceln("Current DLR factor: %s, ", currentDynamicLineRatingFactor_fr);
        // traceln("Time hour " + time(HOUR) + ", time_h " + time_h + ", fleet demand " +
        // currentLogisticsFleetEDemand_fr);
        // Update ambient dependent assets
        updateAmbientDependentAssets();
        // Update forecasts,  the relevant profile pointers are already updated above
        forecasts.forEach(f -> f.updateForecast(timeVariables.getTime_h()));
    }

    void calculateGridnodeFlows() {
        currentElectricityImport_kW = 0;
        currentElectricityExport_kW = 0;

        for (GridNode n : gridNodeExecutionList) {
            n.calculateEnergyBalance(timeVariables, timeParameters, isRapidRun);
        }

        for (GridNode n : getRootGridNodes()) {
            if (n.energyCarrier == OL_EnergyCarriers.ELECTRICITY) {
                currentElectricityImport_kW += max(0, n.currentLoad_kW);
                currentElectricityExport_kW += max(0, -n.currentLoad_kW);
            }
        }
    }

    void calculateActorFlows() {
        /*
    if (parallelizeConnectionOwners) {
    	connectionOwners.parallelStream().forEach(co -> co.updateFinances());
    } else {
    	for (ConnectionOwner c : addedConnectionOwners) {
    		c.updateFinances();
    	}
    }
    */
        for (EnergyCoop h : energyCoops) {
            h.calculateEnergyBalance(timeVariables, isRapidRun);
        }
    }

    public void sumBatteryUse() {
        totalBatteryDischargeAmount_MWh = 0;
        totalBatteryChargeAmount_MWh = 0;
        totalBatteryEnergyUsed_MWh = 0;

        for (EA ea : energyAssets) {
            // Single loop of all assets without using electricVehicles and storageAssets
            if (ea.ownerIsActive()) {
                // EAStorageHeat (incl. EABuilding) does not track charged/discharged and is
                // already counted via its state of charge in performEnergyBalanceCheck.
                // Other storage (EAStorageElectric, EAStorageGas) is counted here.
                if (ea instanceof EAStorage storage && !(ea instanceof EAStorageHeat)) {
                    totalBatteryDischargeAmount_MWh += storage.getTotalDischargeAmount_kWh() / 1000;
                    totalBatteryChargeAmount_MWh += storage.getTotalChargeAmount_kWh() / 1000;
                    totalBatteryEnergyUsed_MWh += storage.getEnergyUsed_kWh() / 1000;
                } else if (ea instanceof EAElectricVehicle electricVehicle) {
                    totalBatteryDischargeAmount_MWh += electricVehicle.getTotalDischargeAmount_kWh() / 1000;
                    totalBatteryChargeAmount_MWh += electricVehicle.getTotalChargeAmount_kWh() / 1000;
                    totalBatteryEnergyUsed_MWh += electricVehicle.getEnergyUsed_kWh() / 1000;
                } else if (ea instanceof EAChargingSession chargingSession) {
                    totalBatteryDischargeAmount_MWh += chargingSession.getTotalDischargeAmount_kWh() / 1000;
                    totalBatteryChargeAmount_MWh += chargingSession.getTotalChargeAmount_kWh() / 1000;
                    totalBatteryEnergyUsed_MWh += chargingSession.getEnergyUsed_kWh() / 1000;
                }
            }
        }
        // Calculate delta stored energy in storage (batteries, EVs, gas) for energy balance check
        storedEnergyDeltaSinceStart_MWh = totalBatteryChargeAmount_MWh - totalBatteryDischargeAmount_MWh - totalBatteryEnergyUsed_MWh;
        if (Double.isNaN(storedEnergyDeltaSinceStart_MWh)) {
            storedEnergyDeltaSinceStart_MWh = 0;
        }
        traceln("Energy delta in storage (batteries, EVs, gas storage): "
                + storedEnergyDeltaSinceStart_MWh
                + " MWh");
    }

    void calculateGridConnectionFlows() {
        currentProductionFlowsMap_kW.clear();
        currentConsumptionFlowsMap_kW.clear();
        currentBalanceFlowsMap_kW.clear();
        heatFromEnergyCarrierFlowsMap_kW.clear();
        consumptionForHeatingFlowsMap_kW.clear();
        currentAssetFlowsMap_kW.clear();

        currentFinalEnergyConsumption_kW = 0;
        currentPrimaryEnergyProduction_kW = 0;
        currentEnergyCurtailed_kW = 0;
        currentPrimaryEnergyProductionHeatpumps_kW = 0;
        batteryStoredEnergy_kWh = 0;

        if (parallelizeGridConnections) {
            gridConnections.parallelStream().forEach(gc -> {
                if (!(gc instanceof GCDistrictHeating)) {
                    gc.calculateEnergyBalance(timeVariables, isRapidRun);
                }
            });
        } else {
            for (GridConnection gc : gridConnections) {
                if (!(gc instanceof GCDistrictHeating)) {
                    gc.calculateEnergyBalance(timeVariables, isRapidRun);
                }
            }
        }

        for (GCDistrictHeating districtHeatingGC : districtHeatingSystems) {
            if (districtHeatingGC.isActive()) {
                districtHeatingGC.calculateEnergyBalance(timeVariables, isRapidRun);
            }
        }
        // OLD LOCATION OF AGGREGATOR CALL, NECESSARY IF MANAGEMENT IS WITHOUT TIME STEP DELAY
        for (GridConnection gc : gridConnections) {
            // Can't do this in parallel due to different threads writing to the
            // same values!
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
        }

        for (GridConnection gc : subGridConnections) {
            gc.calculateEnergyBalance(timeVariables, isRapidRun);
        }

        currentEnergyImport_kW = 0.0;
        currentEnergyExport_kW = 0.0;
        for (OL_EnergyCarriers energyCarrier : liveData.activeEnergyCarriers) {
            double netFlow_kW = currentBalanceFlowsMap_kW.get(energyCarrier);
            currentEnergyImport_kW += max(0, netFlow_kW);
            currentEnergyExport_kW += max(0, -netFlow_kW);
        }
        // Call aggregator functions (ONLY WORK WITH TIME STEP DELAY FOR NOW) (LOCATION OF THIS CALL IS
        // NOT DETERMINED YET, FOR NOW HERE)
        runAggregators();
    }

    private void initializeForecasts() {
        forecasts.clear();
        ambientTemperatureProfileForecaster_degC = new ProfileForecaster(
                null,
                ambientTemperatureProfilePointer_degC,
                temperatureForecastTime_h,
                timeVariables.getTime_h(),
                timeParameters.getTimeStep_h()
        );
        forecasts.add(ambientTemperatureProfileForecaster_degC);

        pvProduction35DegreesSouthProfileForecaster_fr = new ProfileForecaster(
                null,
                pvProduction35DegreesSouthProfilePointer_fr,
                pvForecastTime_h,
                timeVariables.getTime_h(),
                timeParameters.getTimeStep_h()
        );
        forecasts.add(pvProduction35DegreesSouthProfileForecaster_fr);

        pvProduction15DegreesEastWestProfileForecaster_fr = new ProfileForecaster(
                null,
                pvProduction15DegreesEastWestProfilePointer_fr,
                pvForecastTime_h,
                timeVariables.getTime_h(),
                timeParameters.getTimeStep_h()
        );
        forecasts.add(pvProduction15DegreesEastWestProfileForecaster_fr);

        windProductionProfileForecaster_fr = new ProfileForecaster(
                null,
                windProductionProfilePointer_fr,
                windForecastTime_h,
                timeVariables.getTime_h(),
                timeParameters.getTimeStep_h()
        );
        forecasts.add(windProductionProfileForecaster_fr);

        dayAheadElectricityPricingProfileForecaster_eurpMWh = new ProfileForecaster(
                null,
                dayAheadElectricityPricingProfilePointer_eurpMWh,
                epexForecastTime_h,
                timeVariables.getTime_h(),
                timeParameters.getTimeStep_h()
        );
        forecasts.add(dayAheadElectricityPricingProfileForecaster_eurpMWh);

        co2EmissionFactorElectricityImportProfileForecaster_kgpkWh = new ProfileForecaster(
                null,
                co2EmissionFactorElectricityImportProfilePointer_kgpkWh,
                co2EmissionFactorForecastTime_h,
                timeVariables.getTime_h(),
                timeParameters.getTimeStep_h()
        );
        forecasts.add(co2EmissionFactorElectricityImportProfileForecaster_kgpkWh);
    }

    public void runRapidSimulation() {
        traceln(" ");
        traceln("*** Running headless simulation *** ");
        traceln(" ");

        double startTime1 = System.currentTimeMillis();

        int timeStepsElapsedLive = timeStepsElapsed;
        timeStepsElapsed = 0;
        timeVariables.updateTimeVariables(timeStepsElapsed, timeParameters);
        //// Store and reset model states
        for (GridConnection GC : gridConnections) {
            if (GC.rapidRunData != null) {
                // Every connection type but the houses: a project has thousands of those and nothing compares
                // one house against its own previous run, so keeping a second RapidRunData for each is memory
                // spent on a picture no screen draws.
                if (storePreviousRapidRunData && !(GC instanceof GCHouse)) {
                    GC.previousRunData = GC.rapidRunData;
                }
            }
            // TODO: Fix Boolean store assets here?
            GC.rapidRunData = new RapidRunData(timeParameters, true);
            GC.rapidRunData.assetsMetaData = GC.liveAssetsMetaData.getClone();
            GC.rapidRunData.assetsMetaData.saveActiveAssetAndCapacities(new ArrayList<>(List.of(GC)));
            GC.rapidRunData.connectionMetaData = GC.liveConnectionMetaData.getClone();
            GC.rapidRunData.initializeAccumulators(
                    GC.liveData.activeEnergyCarriers,
                    GC.liveData.activeConsumptionEnergyCarriers,
                    GC.liveData.activeProductionEnergyCarriers,
                    // initializeAccumulators();
                    GC.liveAssetsMetaData.activeAssetFlows
            );
            // resetStates resets the accumulators in rapidrundata, so must be after copying the
            // previous run data
            GC.resetStates(timeVariables);
        }
        for (GridConnection GC : subGridConnections) {
            GC.resetStates(timeVariables);
        }

        for (GridNode GN : gridNodes) {
            GN.resetStates(timeParameters);
        }

        for (ConnectionOwner connectionOwner : addedConnectionOwners) {
            connectionOwner.resetStates();
        }

        for (EnergyCoop energyCoop : energyCoops) {
            if (energyCoop.rapidRunData != null) {
                if (storePreviousRapidRunData) {
                    energyCoop.previousRunData = energyCoop.rapidRunData;
                }
            }
            energyCoop.rapidRunData = new RapidRunData(timeParameters, true);
            energyCoop.rapidRunData.assetsMetaData = energyCoop.liveAssetsMetaData.getClone();
            energyCoop.rapidRunData.assetsMetaData.saveActiveAssetAndCapacities(energyCoop.getAllChildMemberGridConnections());
            energyCoop.rapidRunData.connectionMetaData = energyCoop.liveConnectionMetaData.getClone();
            energyCoop.rapidRunData.setStoreTotalAssetFlows(true);
            energyCoop.rapidRunData.initializeAccumulators(
                    energyCoop.liveData.activeEnergyCarriers,
                    energyCoop.liveData.activeConsumptionEnergyCarriers,
                    energyCoop.liveData.activeProductionEnergyCarriers,
                    energyCoop.liveAssetsMetaData.activeAssetFlows
            );
            energyCoop.resetStates();
        }

        profiles.forEach(p -> p.updateValue(timeParameters.getRunStartTime_h()));
        forecasts.forEach(p -> p.initializeForecast(timeParameters.getRunStartTime_h()));

        if (rapidRunData != null && storePreviousRapidRunData) {
            previousRunData = rapidRunData;
        }
        rapidRunData = new RapidRunData(timeParameters, true);
        rapidRunData.assetsMetaData = liveAssetsMetaData.getClone();
        rapidRunData.assetsMetaData.saveActiveAssetAndCapacities(gridConnections);
        rapidRunData.connectionMetaData = liveConnectionMetaData.getClone();
        rapidRunData.initializeAccumulators(
                liveData.activeEnergyCarriers,
                liveData.activeConsumptionEnergyCarriers,
                liveData.activeProductionEnergyCarriers,
                // initializeAccumulators();
                liveAssetsMetaData.activeAssetFlows
        );
        resetAnnualValues();

        isRapidRun = true;
        //// Run energy calculations loop
        for (
                timeStepsElapsed = 0;
                timeStepsElapsed < timeParameters.getNumberOfTimeSteps();
                timeStepsElapsed++) {
            // Update time-series for model-wide variables (such as temps, wind, etc.)
            double startTime = System.currentTimeMillis();
            timeVariables.updateTimeVariables(timeStepsElapsed, timeParameters);
            updateTimeseries();
            timeSeriesRuntime_ms += (System.currentTimeMillis() - startTime);
            // Operate assets on each gridConnection
            startTime = System.currentTimeMillis();
            calculateGridConnectionFlows();
            gridConnectionsRuntime_ms += (System.currentTimeMillis() - startTime);
            // Calculate grid node flows
            startTime = System.currentTimeMillis();
            calculateGridnodeFlows();
            gridNodesRuntime_ms += (System.currentTimeMillis() - startTime);
            // Financial accounting of energy flows
            startTime = System.currentTimeMillis();
            calculateActorFlows();
            financialsRuntime_ms += (System.currentTimeMillis() - startTime);
            // Update elektriciteitsprijzen
            startTime = System.currentTimeMillis();
            updatePricesForNextTimestep();
            incentivesRuntime_ms += (System.currentTimeMillis() - startTime);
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
        //// Caclulate KPIs
        double startTime = System.currentTimeMillis();
        storeOriginalRapidRunData();
        calculateKeyPerformanceIndicators();
        // Perform energy balance check
        performEnergyBalanceCheck();

        keyPerformanceIndicatorCalculationsRuntime_ms = (System.currentTimeMillis() - startTime);

        traceln("---FINISHED YEAR MODEL RUN----");
        //// Return model to previous state to continue simulation run
        timeStepsElapsed = timeStepsElapsedLive;
        timeVariables.updateTimeVariables(timeStepsElapsed, timeParameters);

        for (GridConnection GC : gridConnections) {
            GC.resetStatesAfterRapidRun();
        }

        for (EnergyCoop energyCoop : energyCoops) {
            energyCoop.resetStatesAfterRapidRun();
        }

        isRapidRun = false;

        double duration = System.currentTimeMillis() - startTime1;

        traceln("*** headless run duration: " + duration / 1000 + " s ***");

        traceln("Live-sim time_h after rapidRun: %s", timeVariables.getTime_h());
        if (isDeserialised) {
            traceln("Anylogic Model time(HOUR): %s", time(HOUR));
        }
        profiles.forEach(p -> p.updateValue(timeVariables.getTime_h()));
        forecasts.forEach(p -> p.initializeForecast(timeVariables.getTime_h()));
    }

    private void storeOriginalRapidRunData() {
        for (GCUtility GC : utilityConnections) {
            if (GC.originalRapidRunData == null && GC.owner != null && GC.owner.detailedCompany) {
                GC.originalRapidRunData = GC.rapidRunData;
            }
        }
        for (GCNeighborhood GC : neighborhoods) {
            if (GC.originalRapidRunData == null) {
                GC.originalRapidRunData = GC.rapidRunData;
            }
        }
    }

    public void calculateKeyPerformanceIndicators() {
        gridNodes.forEach(gn -> gn.calculateKeyPerformanceIndicators());

        energyCoops.forEach(energyCoop -> energyCoop.calculateKeyPerformanceIndicators());
        // Totals from accumulators:
        totalElectricityConsumed_MWh = rapidRunData.getTotalElectricityConsumed_MWh();
        totalElectricityProduced_MWh = rapidRunData.getTotalElectricityProduced_MWh();

        totalEnergyConsumed_MWh = rapidRunData.getTotalEnergyConsumed_MWh();
        totalEnergyProduced_MWh = rapidRunData.getTotalEnergyProduced_MWh();
        totalEnergyImport_MWh = rapidRunData.totalBalanceAccumulators_kW.totalIntegralPositive_kWh() / 1000;
        totalEnergyExport_MWh = -rapidRunData.totalBalanceAccumulators_kW.totalIntegralNegative_kWh() / 1000;
        totalEnergyCurtailed_MWh = rapidRunData.getTotalEnergyCurtailed_MWh();
        // Electricity self consumption
        individualSelfSufficiency_fr = sum(gridConnections, gc -> gc.rapidRunData.getTotalElectricitySelfConsumed_MWh()) / totalElectricityConsumed_MWh;
        individualSelfConsumption_fr = sum(gridConnections, gc -> gc.rapidRunData.getTotalElectricitySelfConsumed_MWh()) / totalElectricityProduced_MWh;
        totalElectricitySelfConsumed_MWh = rapidRunData.getTotalElectricitySelfConsumed_MWh();
        collectiveSelfConsumption_fr = totalElectricitySelfConsumed_MWh / totalElectricityProduced_MWh;

        traceln("");
        traceln("__--** Totals **--__");
        traceln("Energy consumed: " + totalEnergyConsumed_MWh + " MWh");
        traceln("Energy produced: " + totalEnergyProduced_MWh + " MWh");
        traceln("Energy import: " + totalEnergyImport_MWh + " MWh");
        traceln("Energy export: " + totalEnergyExport_MWh + " MWh");
    }

    public void resetAnnualValues() {
        rapidRunData.resetAccumulators(
                liveData.activeEnergyCarriers,
                liveData.activeConsumptionEnergyCarriers,
                // initializeAccumulators();
                liveData.activeProductionEnergyCarriers
        );
        // Others
        // totalDynamicLineRatingFactorAccumulator_f.reset();
    }

    public void runTimestep() {
        if (timeVariables.getSimulationTime_h() != 0.0
                && timeVariables.getSimulationTime_h() % timeParameters.getRunDuration_h() == 0.0
        ) {
            loopSimulation();
        }
        // The very first step is to update time variables
        timeVariables.updateTimeVariables(timeStepsElapsed, timeParameters);
        // Update tijdreeksen in leesbare variabelen
        updateTimeseries();
        // Operate assets on each gridConnection
        calculateGridConnectionFlows();
        // Calculate grid node flows
        calculateGridnodeFlows();
        // Financial accounting of energy flows
        calculateActorFlows();
        // Update elektriciteitsprijzen
        updatePricesForNextTimestep();
        // Update live data
        updateLiveData();

        timeStepsElapsed++;
    }

    private void buildGridNodeTree() {
        // Initialize top level grid values
        double topLevelElectricGridCapacity_kW = 0;
        boolean topLevelGridCapacitiesKnown = true;
        // First make all links between GridNodes
        for (GridNode GN : gridNodes) {
            GN.connectToParentNode();
        }
        // First clear list (needed after deserialisation)
        gridNodeExecutionList.clear();
        // Then build execution order list
        for (GridNode GN : gridNodes) {
            GridNode parentNode = findFirst(
                    // Works as long as gridNodeID is not null.
                    gridNodes,
                    p -> p.gridNodeID
                        // Works as long as gridNodeID is not null.
                        .equals(GN.parentNodeID)
            );
            // parentNodeID can be null no problemo.
            // if (GN.parentNodeID == null) {
            if (parentNode == null) {
                gridNodeRecursiveAdd(GN);
                if (GN.energyCarrier == OL_EnergyCarriers.ELECTRICITY) {
                    topLevelElectricGridCapacity_kW += GN.capacity_kW;
                    if (!GN.realCapacityAvailable) {
                        topLevelGridCapacitiesKnown = false;
                    }
                }
            } else {
                if (GN.gridNodeID.equals(parentNode.parentNodeID)) {
                    traceln(
                            "Throwing exception because of circular dependency between gridNodes! GridNode %s and parentNode %s",
                            GN.gridNodeID,
                            parentNode.gridNodeID
                    );
                    throw new RuntimeException("Exception: circular GridNode dependency, only tree-topology supported");
                }
            }
        }
        Collections.reverse(gridNodeExecutionList);
        // Set cumulative toplevel grid values as energyModel values
        liveConnectionMetaData.setCapacities_kW(
                topLevelElectricGridCapacity_kW,
                topLevelElectricGridCapacity_kW,
                topLevelElectricGridCapacity_kW
        );
        liveConnectionMetaData.setCapacitiesKnown(
                topLevelGridCapacitiesKnown,
                topLevelGridCapacitiesKnown,
                topLevelGridCapacitiesKnown
        );
        // traceln("Grid Node execution list: %s", gridNodeExecutionList );
    }

    public void gridNodeRecursiveAdd(GridNode GN) {
        gridNodeExecutionList.add(GN);
        // The field, not getConnectedGridNodes: that getter refuses to answer before initialization, and this runs
        // during it.
        for (GridNode GNchild : GN.connectedGridNodes) {
            gridNodeRecursiveAdd(GNchild);
        }
    }

    public ArrayList<GridConnection> getActiveGridConnections() {
        ArrayList<GridConnection> copyOfGridConnectionList = new ArrayList<>(gridConnections);
        copyOfGridConnectionList.removeAll(Arrays.asList(
                // Remove all default gridconnections (no flex control, only used
                defaultGridConnections
        ));
        // for gridnode profile)
        return copyOfGridConnectionList;
    }

    public void initializeEngine() {
        // What if this function is accidently called twice? Need to start with a clean sheet?
        if (isInitialized) {
            throw new RuntimeException("Error: Engine was initalized a second time.");
        }
        /*
    Date startDate = date();
    year = startDate.getYear() + 1900;

    LocalDate localDate = LocalDate.of(year, 1, 1);
    dayOfWeek1January = DayOfWeek.from(localDate).getValue();
    startOfWinterWeek_h = roundToInt(24 * (winterWeekNumber * 7 + (8-dayOfWeek1January)%7)); // Week 49 is winterweek.
    startOfSummerWeek_h = roundToInt(24 * (summerWeekNumber * 7 + (8-dayOfWeek1January)%7)); // Week 18 is summerweek.

    int monthIndex = 0;
    while ( time_h > hourOfYearPerMonth[monthIndex] ) {
    	monthIndex++;
    	if (monthIndex==hourOfYearPerMonth.length){
    		break;
    	}
    }

    int dayOfMonth = 1+(int)((time_h - hourOfYearPerMonth[monthIndex])/24.0);
    traceln("Day of month start: %s", dayOfMonth);
    traceln("Month of year start: %s", monthIndex);
    startDate.setMonth(monthIndex);
    startDate.setDate(dayOfMonth);
    startDate.setHours(0);
    startDate.setMinutes(0);
    traceln("Startdate: %s", startDate);
    //startDate.set
    getEngine().setStartDate(startDate);
    */
        // traceln("Day of the week on january 1st %s: %s, int value: %s", year,
        // DayOfWeek.from(localDate).name(), dayOfWeek1January);
        // Initialize all agents in the correct order, creating all connections. What about setting
        // initial values? And how about repeated simulations?
        buildGridNodeTree();
        gridConnections.forEach(GC -> GC.initialize(timeParameters, timeVariables));
        // Only relevant for deserialisation:
        pausedGridConnections.forEach(GC -> GC.initialize(timeParameters, timeVariables));

        addedConnectionOwners.forEach(connectionOwner -> connectionOwner.initialize());
        // Initializing Live Data Class
        liveAssetsMetaData.updateActiveAssetData(gridConnections);
        for (GridConnection GC : gridConnections) {
            liveData.activeEnergyCarriers.addAll(GC.liveData.activeEnergyCarriers);
            liveData.activeConsumptionEnergyCarriers.addAll(GC.liveData.activeConsumptionEnergyCarriers);
            liveData.activeProductionEnergyCarriers.addAll(GC.liveData.activeProductionEnergyCarriers);
        }
        // Loop over populations to check ispaused
        initializePause();

        //Needs to happen after initializePause!
        energyCoops.forEach(energyCoop -> energyCoop.initialize(
                // Not yet robust when there is no supplier initialized!
                timeParameters
        ));

        for (GridNode GN : gridNodeExecutionList) {
            GN.initializeGridnode();
        }

        liveData.connectionMetaData.setContractedDeliveryCapacityKnown(false);
        liveData.connectionMetaData.setContractedFeedinCapacityKnown(false);
        liveData.connectionMetaData.setPhysicalCapacityKnown(false);

        initializeForecasts();

        initializeLiveDataSets();
        // initializeAccumulators();
        // Use parallelisation?
        if (gridConnections.size() > 100) {
            parallelizeGridConnections = true;
        }
        if (addedConnectionOwners.size() > 500 && parallelizeGridConnections) {
            parallelizeConnectionOwners = true;
        }

        isInitialized = true;
    }

    public ArrayList<ConnectionOwner> getConnectionOwners() {
        return connectionOwners;
    }

    public double getTopLevelGridCapacity_kW() {
        return liveConnectionMetaData.getPhysicalCapacity_kW();
    }

    public ArrayList<EA> getEnergyAssets() {
        return energyAssets;
    }

    public List<GridNode> getNonRootGridNodes() {
        var topGridNodes = new ArrayList<GridNode>();

        for (var gridNode : this.gridNodes) {
            if (gridNode.parentNodeID != null) {
                topGridNodes.add(gridNode);
            }
        }

        return Collections.unmodifiableList(topGridNodes);
    }

    void initializePause() {
        for (GridConnection GC : utilityConnections) {
            if (!GC.isActive) {
                GC.setActive(false, timeParameters, timeVariables);
            }
        }
        for (GridConnection GC : energyProductionSites) {
            if (!GC.isActive) {
                GC.setActive(false, timeParameters, timeVariables);
            }
        }
        for (GridConnection GC : energyConversionSites) {
            if (!GC.isActive) {
                GC.setActive(false, timeParameters, timeVariables);
            }
        }
        for (GridConnection GC : gridBatteries) {
            if (!GC.isActive) {
                GC.setActive(false, timeParameters, timeVariables);
            }
        }
        for (GridConnection GC : publicChargers) {
            if (!GC.isActive) {
                GC.setActive(false, timeParameters, timeVariables);
            }
        }
        for (GridConnection GC : districtHeatingSystems) {
            if (!GC.isActive) {
                GC.setActive(false, timeParameters, timeVariables);
            }
        }
    }

    public void addProfile(ProfilePointer profile) {
        profiles.add(profile);
    }

    public ArrayList<GridConnection> getPausedGridConnections() {
        return pausedGridConnections;
    }

    public ProfilePointer findProfile(String assetName) {
        ProfilePointer profilePointer = findFirst(profiles, p -> p.getName().equals(assetName));
        // traceln("EAConsumption with name %s found profile asset: %s", assetName, profilePointer);
        if (profilePointer == null) {
            traceln("No profilePointer with name %s found", assetName);
            throw new RuntimeException(String.format("Consumption or production asset without valid profile!"));
        }
        return profilePointer;
    }

    /**
     * Lets the model use the electricity price of another scenario year (with the model's own weather year). The values
     * go into dayAheadElectricityPricingProfilePointer_eurpMWh, the profile every algorithm and forecaster already uses. Used per
     * scenario; the reset to the current scenario brings the original price back.
     */
    public void setElectricityPriceScenarioYear(int scenarioYear) {
        ProfilePointer price = electricityPricePerScenarioYear_eurpMWh.get(scenarioYear);
        if (price == null) {
            throw new IllegalArgumentException("No electricity price for scenario year " + scenarioYear + "; there are " + electricityPricePerScenarioYear_eurpMWh.keySet());
        }
        dayAheadElectricityPricingProfilePointer_eurpMWh.copyValuesFrom(price);
        dayAheadElectricityPricingProfilePointer_eurpMWh.updateValue(timeVariables.getTime_h());
        electricityPriceScenarioYear = scenarioYear;
    }

    void updateLiveData() {
        // Current timestep
        double currentTime_h = timeVariables.getSimulationTime_h();

        liveData.addTimeStep(
                currentTime_h,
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

    void initializeLiveDataSets() {
        liveData.liveDemandDataSetMap_kW.createEmptyDataSets(
                liveData.activeEnergyCarriers,
                roundToInt(168 / timeParameters.getTimeStep_h())
        );
        liveData.liveSupplyDataSetMap_kW.createEmptyDataSets(
                liveData.activeEnergyCarriers,
                roundToInt(168 / timeParameters.getTimeStep_h())
        );
        liveData.liveAssetFlowsDataSetMap_kW.createEmptyDataSets(
                liveData.assetsMetaData.activeAssetFlows,
                roundToInt(168 / timeParameters.getTimeStep_h())
        );
    }

    public GridConnection createGridConnectionDuringRuntime(
            Class<? extends GridConnection> gcClassType,
            String id,
            String ownerID,
            String parentNodeElectricID,
            String parentNodeHeatID
    ) {
        GridConnection gc;
        if (gcClassType == GCDistrictHeating.class) {
            gc = addDistrictHeatingSystem();
        } else if (gcClassType == GCEnergyConversion.class) {
            gc = addEnergyConversionSite();
        } else if (gcClassType == GCEnergyProduction.class) {
            gc = addEnergyProductionSite();
        } else if (gcClassType == GCGridBattery.class) {
            gc = addGridBattery();
        } else if (gcClassType == GCHouse.class) {
            gc = addHouse();
        } else if (gcClassType == GCNeighborhood.class) {
            gc = addNeighborhood();
        } else if (gcClassType == GCPublicCharger.class) {
            gc = addPublicCharger();
        } else if (gcClassType == GCUtility.class) {
            gc = addUtilityConnection();
        } else {
            throw new RuntimeException("gcClassType needs to be a child of the abstract GridConnection");
        }

        gc.energyModel = this;
        gc.onCreate();

        gc.gridConnectionID = id;
        gc.ownerID = ownerID;

        gc.parentNodeElectricID = parentNodeElectricID;
        gc.parentNodeHeatID = parentNodeHeatID;

        gc.liveConnectionMetaData.setCapacities_kW(0, 0, 0);
        gc.liveConnectionMetaData.setCapacitiesKnown(false, false, false);

        gc.initialize(timeParameters, timeVariables);

        return gc;
    }

    public EnergyCoop addEnergyCoop(
            List<GridConnection> gcList, TimeParameters timeParameters, String actorId) {
        return addEnergyCoop(gcList, timeParameters, actorId, UUID.randomUUID().toString());
    }

    /** With the id the coop goes by, for a coop that takes the place of an earlier one. */
    public EnergyCoop addEnergyCoop(
            List<GridConnection> gcList, TimeParameters timeParameters, String actorId, String uid) {
        // Add energyCoop
        EnergyCoop energyCoop = addEmptyEnergyCoop(uid);
        energyCoop.actorID = actorId;
        // Connect GCs, connectionOwners and energyCoop and gather data
        /*for(GridConnection gc : gcList) {
    	if(gc.owner == null) {
    		throw new RuntimeException("Can't add gridConnection without a connectionOwner to EnergyCoop!");
    	} else {
    		gc.owner.actorGroup = "member";
    		gc.owner.coopParent = energyCoop;
    		gc.owner.initialize();
    	}
    }*/
        // Initialisation, collecting data and calculating KPIs.
        energyCoop.initializeCustomCoop(gcList, timeParameters);
        // Adding this coop to the list of coops in the GC
        gcList.forEach(gc -> gc.parentCoops.add(energyCoop));
        // Return energyCoop to caller
        return energyCoop;
    }

    public void removeEnergyCoop(
            EnergyCoop energyCoop,
            TimeParameters timeParameters,
            TimeVariables timeVariables
    ) {
        // Connect GCs, connectionOwners and energyCoop and gather data
        for (Agent connectionOwner : energyCoop.coopCustomers) {
            if (connectionOwner instanceof ConnectionOwner) {
                ((ConnectionOwner) connectionOwner).coopParent = null;
                ((ConnectionOwner) connectionOwner).initialize();
            }
        }

        for (Agent connectionOwner : energyCoop.coopMembers) {
            if (connectionOwner instanceof ConnectionOwner) {
                ((ConnectionOwner) connectionOwner).coopParent = null;
                ((ConnectionOwner) connectionOwner).initialize();
            }
        }
        // Removing this coop from the list of coops in the GC
        for (GridConnection GC : energyCoop.getAllChildMemberGridConnections()) {
            GC.parentCoops.remove(energyCoop);
            if (GC instanceof GCGridBattery
                    && GC.getBatteryManagement() instanceof BatteryManagementPeakShaving
                    && ((BatteryManagementPeakShaving) GC.getBatteryManagement()).getTargetType() == OL_ResultScope.ENERGYCOOP) {
                ((BatteryManagementPeakShaving) GC.getBatteryManagement()).setTarget(null);
                ((BatteryManagementPeakShaving) GC.getBatteryManagement()).setTargetType(OL_ResultScope.ENERGYCOOP);
                GC.setActive(false, timeParameters, timeVariables);
            }
        }
        // Remove energyCoop from energyCoops.
        removeEnergyCoopFromList(energyCoop);
    }

    public void updateActiveAssetsMetaData() {
        // Update main area
        liveAssetsMetaData.updateActiveAssetData(getAllGridConnections());
        // Update coop
        if (energyCoops.size() > 0) {
            energyCoops.get(energyCoops.size() - 1).liveAssetsMetaData.updateActiveAssetData(energyCoops
                .get(energyCoops.size() - 1)
                .getAllChildMemberGridConnections()
            );
        }
        // Update grid connection active asset data
        for (GridConnection GC : getAllGridConnections()) {
            GC.liveAssetsMetaData.updateActiveAssetData(new ArrayList<>(List.of(GC)));
        }
    }

    void updateAmbientDependentAssets() {
        // Update environmental conditions for relevant energy assets
        for (EA e : ambientDependentAssets) {
            if (e instanceof EAStorageHeat) {
                // includes EABuilding
                switch (((EAStorageHeat) e).getAmbientTemperatureType()) {
                    case FIXED:
                        // Do nothing, use preset ambient temp
                        break;
                    case AMBIENT_AIR:
                        ((EAStorageHeat) e).updateAmbientTemperature(ambientTemperatureProfilePointer_degC.getCurrentValue());
                        break;
                    case BUILDING:
                        throw new RuntimeException(
                                "AmbientTempType 'BUILDING' is not supported yet for EAStorageHeat!"
                        );
                    /*
          GridConnection parentGC = (GridConnection)e.getParentAgent();
          if(parentGC.buildingThermalAsset == null){
          	new RuntimeException("GC has heat storage with AmbientTempType 'Building', with no EABuilding present");
          }
          else{
          	((EAStorageHeat)e).updateAmbientTemperature(parentGC.buildingThermalAsset.getCurrentTemperature());
          }
          */
                    case HEAT_GRID:
                        // Do Nothing, keep fixed temp for now
                        // throw new RuntimeException("AmbientTempType 'HEAT_GRID' is not supported yet for
                        // EAStorageHeat!");
                        break;
                    case HEAT_STORAGE:
                        throw new RuntimeException(
                                "AmbientTempType 'HEAT_STORAGE' is not supported yet for EAStorageHeat!"
                        );
                }
            }
            if (e instanceof EAConversionHeatPump heatpump) {
                switch (((EAConversionHeatPump) e).getAmbientTemperatureType()) {
                    case FIXED:
                        // Do nothing, use preset ambient temp
                        break;
                    case AMBIENT_AIR:
                        ((EAConversionHeatPump) e).updateAmbientTemperature(ambientTemperatureProfilePointer_degC.getCurrentValue()
                        );
                        break;
                    case BUILDING:
                        throw new RuntimeException(
                                "AmbientTempType 'BUILDING' is not supported yet for EAConversionHeatPump!"
                        );
                    /*
          GridConnection parentGC = (GridConnection)e.getParentAgent();
          if(parentGC.buildingThermalAsset == null){
          	new RuntimeException("GC has heatpump with AmbientTempType 'Building', with no EABuilding present");
          }
          else{
          	((EAConversionHeatPump)e).updateAmbientTemperature(parentGC.buildingThermalAsset.getCurrentTemperature());
          }
          */
                    case HEAT_GRID:
                        // Do Nothing, keep fixed temp for now
                        // throw new RuntimeException("AmbientTempType 'HEAT_GRID' is not supported yet for
                        // EAConversionHeatPump!");
                        break;
                    case HEAT_STORAGE:
                        throw new RuntimeException(
                                "AmbientTempType 'HEAT_STORAGE' is not supported yet for EAConversionHeatPump!"
                        );
                }
            }
            if (e instanceof EABuilding) {
                // traceln("currentSolarPowerNormalized_r: %s", currentSolarPowerNormalized_r);
                ((EABuilding) e).updateSolarRadiation(pvProduction35DegreesSouthProfilePointer_fr.getCurrentValue() * 1000);
            }
        }
    }

    void performEnergyBalanceCheck() {
        // Get battery energy use for balance check
        sumBatteryUse();
        // *** Total energy balance ***
        double deltaThermalEnergySinceStart_MWh = 0;
        double totalAmbientHeating_MWh = 0;
        double totalEnergyProducedByAssets_MWh = 0;
        double totalEnergyUsed_MWh = 0;
        double totalEnergyChargedOutsideModel_MWh = 0;
        double totalHeatProduced_MWh = 0;
        for (EA e : energyAssets) {
            if (e.ownerIsActive()) {
                double energyUsed_kWh = e.getEnergyUsed_kWh();
                if (energyUsed_kWh > 0) {
                    if (e instanceof EAConversionGasCHP) {
                        totalEnergyUsed_MWh += energyUsed_kWh / 1000;
                        // electricityProduced_kWh = ((EAConversionGasCHP)e).getElectricityProduced_kWh();
                        // electricityProduced_MWh += electricityProduced_kWh/1000;
                    } else {
                        totalEnergyUsed_MWh += energyUsed_kWh / 1000;
                    }
                } else {
                    totalEnergyProducedByAssets_MWh -= energyUsed_kWh / 1000;
                    if (e instanceof EABuilding) {
                        traceln("Building has produced more energy than it has used?? Is lossfactor too low?");
                        traceln("Lossfactor: %s", ((EABuilding) e).getLossFactor_WpK());
                    }
                }
                if (e instanceof EAStorageHeat) {
                    // includes EABuilding
                    totalAmbientHeating_MWh += ((EAStorageHeat) e).getAmbientEnergyAbsorbed_kWh() / 1000;
                    totalHeatProduced_MWh += ((EAStorageHeat) e).getAmbientEnergyAbsorbed_kWh() / 1000;
                    totalEnergyProducedByAssets_MWh += ((EAStorageHeat) e).getAmbientEnergyAbsorbed_kWh() / 1000;
                    deltaThermalEnergySinceStart_MWh += (((EAStorageHeat) e).getRemainingHeatStorageHeat_kWh() - ((EAStorageHeat) e)
                        .getStartingHeatStorageHeat_kWh()) / 1000;
                }
                if (e instanceof EAElectricVehicle) {
                    totalEnergyChargedOutsideModel_MWh += ((EAElectricVehicle) e).getEnergyChargedOutsideModelArea_kWh() / 1000;
                }
                if (e instanceof EAConversionHeatPump) {
                    totalHeatProduced_MWh -= energyUsed_kWh / 1000;
                }
            }
        }
        // (field, not local — see decl above)
        totalDeltaStoredEnergy_MWh = storedEnergyDeltaSinceStart_MWh
                + deltaThermalEnergySinceStart_MWh // Positive number means more energy stored at the
        ;
        // end of the simulation.
        // Total selfconsumption, selfsufficiency
        totalEnergySelfConsumed_MWh = totalEnergyConsumed_MWh - (totalEnergyImport_MWh
                + max(
                // Putting positive delta-stored energy here
        0,
                -totalDeltaStoredEnergy_MWh));
        // assumes this energy was imported as opposed
        // to self-produced. Putting negative
        // delta-stored energy here assumes this energy
        // was self-consumed, as opposed to exported.
        // totalSelfConsumedEnergy_MWh = totalEnergyUsed_MWh - (totalImportedEnergy_MWh +
        // max(0,-totalDeltaStoredEnergy_MWh)); // Putting positive delta-stored energy here assumes
        // this energy was imported as opposed to self-produced. Putting negative delta-stored energy
        // here assumes this energy was self-consumed, as opposed to exported.
        // Export and production-based selfconsumption
        if (totalEnergyProduced_MWh > 0) {
            modelSelfConsumption_fr = totalEnergySelfConsumed_MWh / totalEnergyProduced_MWh;
        }
        traceln("");
        traceln("Total energy absorbed from environment by buildings: %s MWh", totalAmbientHeating_MWh);
        traceln("Delta thermal stored energy since start: %s MWh", deltaThermalEnergySinceStart_MWh);
        traceln(
                "Total energy from vehicles charging outside the model scope: %s MWh",
                totalEnergyChargedOutsideModel_MWh
        );

        traceln("Energy selfconsumption: " + modelSelfConsumption_fr * 100 + "%");
        double totalElectricitySelfConsumption_fr = 0;
        /*if ( totalElectricityProduced_MWh > 0 ){
    	totalElectricitySelfConsumption_fr = 1 - totalExportsFlowsMap_MWh.get(OL_EnergyCarriers.ELECTRICITY)/totalElectricityProduced_MWh;
    }*/
        // modelSelfSufficiency_fr = 1 - (totalElectricityImport_MWh +
        // max(0,totalMethaneImport_MWh - totalMethaneExport_MWh) + max(0,totalHydrogenImport_MWh
        // - totalHydrogenExport_MWh) + totalPetroleumFuelImport_MWh -
        // storedEnergyDeltaSinceStart_MWh - deltaThermalEnergySinceStart_MWh) /
        // totalEnergyUsed_MWh;
        // Calculation based on (total_consumption - total_import)
        modelSelfSufficiency_fr = totalEnergySelfConsumed_MWh / totalEnergyConsumed_MWh;
        // / total_consumption. Positive delta-stored energy is
        // contained in totalSelfConsumedEnergy_MWh.
        // modelSelfSufficiency_fr = totalSelfConsumedEnergy_MWh / totalEnergyUsed_MWh; //
        // Calculation based on (total_consumption - total_import) / total_consumption. Positive
        // delta-stored energy is contained in totalSelfConsumedEnergy_MWh.
        traceln("Energy selfsufficiency (via import calc): %s %%", modelSelfSufficiency_fr * 100);
        // double totalSelfSufficiency_fr_check = (totalEnergyProduced_MWh -
        // (totalElectricityExport_MWh + max(0,totalMethaneExport_MWh-totalMethaneImport_MWh) +
        // max(0,totalHydrogenExport_MWh-totalHydrogenImport_MWh)))/totalEnergyUsed_MWh; //
        // Calculation based on (total_production - total_export) / total_consumption
        // double totalSelfSufficiency_fr_check = totalSelfConsumedEnergyCheck_MWh /
        // totalEnergyUsed_MWh; // Calculation based on (total_production - total_export) /
        // total_consumption. Negative delta-stored energy is contained in
        // totalSelfConsumedEnergy_MWh.
        // Remaining difference due to different temps of houses start vs end?
        traceln("");
        for (OL_EnergyCarriers energyCarrier : liveData.activeEnergyCarriers) {
            traceln("Import " + energyCarrier.toString() + ": " + rapidRunData.getTotalImport_MWh(energyCarrier) + " MWh");
            traceln("Export " + energyCarrier.toString() + ": " + rapidRunData.getTotalExport_MWh(energyCarrier) + " MWh");
        }

        traceln("");
        traceln("__--** Checks **--__");

        traceln(
                "Check energy used from array and from energy assets: %s MWh",
                (totalEnergyConsumed_MWh - totalEnergyUsed_MWh)
        );
        traceln(
                "Check energy produced from array and from energy assets: %s MWh",
                (totalEnergyProduced_MWh - totalEnergyProducedByAssets_MWh)
        );

        double energyBalanceCheck_MWh = totalEnergyImport_MWh + totalEnergyProduced_MWh - (totalEnergyExport_MWh
                + totalEnergyConsumed_MWh
                + totalDeltaStoredEnergy_MWh);
        traceln("Check on energy balance is: " + energyBalanceCheck_MWh + " MWh, must be zero!");
        traceln("");

        if (Math.abs(energyBalanceCheck_MWh) > 1e-6) {
            traceln("");
            String warningString = String.format("__--** WARNING!!!! **--__");
            String errorString =
                    String.format("ENERGY BALANCE ERROR EXCEEDING TOLERANCE!! Error: %s MWh", energyBalanceCheck_MWh);
            traceln(warningString);
            // traceln(red, errorString);
            System.err.println(errorString);
            traceln(warningString);
            traceln("");
        }
    }

    public void startAfterDeserialisation() {
        // Reconstruct the LiveData class
        /*liveData = new LiveData(this);
    liveData.activeEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
    liveData.activeProductionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
    liveData.activeConsumptionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);

    //liveConnectionMetaData = new ConnectionMetaData(this);
    //liveAssetsMetaData = new AssetsMetaData(this);
    liveData.connectionMetaData = liveConnectionMetaData;
    liveData.assetsMetaData = liveAssetsMetaData;*/
        liveData.createNewLiveDataSets(timeParameters, timeVariables);

        currentProductionFlowsMap_kW = new FlowsMap();
        currentConsumptionFlowsMap_kW = new FlowsMap();
        currentBalanceFlowsMap_kW = new FlowsMap();
        currentAssetFlowsMap_kW = new ValueMap(OL_AssetFlowCategories.class);
        heatFromEnergyCarrierFlowsMap_kW = new FlowsMap();
        consumptionForHeatingFlowsMap_kW = new FlowsMap();
        // Reconstruct the LiveData class in the EnergyCoops
        energyCoops.forEach(energyCoop -> energyCoop.startAfterDeserialisation(timeParameters));
        // Reconstruct the LiveData class in the GridConnections and add EnergyCarriers
        List<GridConnection> allGridConnections = new ArrayList<>(gridConnections);
        allGridConnections.addAll(pausedGridConnections);

        allGridConnections.forEach(gc -> gc.startAfterDeserialisation(timeParameters, timeVariables));
        // The line above also added the asset flows of the paused connections, keep only those of the active ones
        updateActiveAssetsMetaData();
        for (GridNode GN : gridNodeExecutionList) {
            GN.initializeGridnode();
        }
        // Initialize time and date
        // hourOfYearStart=hourOfYearPerMonth[getMonth()] + (getDayOfMonth()-1)*24;
        timeStepsElapsed = 0;
        timeVariables.updateTimeVariables(timeStepsElapsed, timeParameters);
        gridConnections.forEach(GC -> GC.restartTripTrackers(timeVariables));
        /*
    Date startDate = date();
    year = startDate.getYear() + 1900;

    LocalDate localDate = LocalDate.of(year, 1, 1);
    //dayOfWeek1January = DayOfWeek.from(localDate).getValue();
    startOfWinterWeek_h = roundToInt(24 * (winterWeekNumber * 7 + (8-dayOfWeek1January)%7)); // Week 49 is winterweek.
    startOfSummerWeek_h = roundToInt(24 * (summerWeekNumber * 7 + (8-dayOfWeek1January)%7)); // Week 18 is summerweek.

    int monthIndex = 0;
    while ( time_h > hourOfYearPerMonth[monthIndex] ) {
    	monthIndex++;
    	if (monthIndex==hourOfYearPerMonth.length){
    		break;
    	}
    }

    int dayOfMonth = 1+(int)((time_h - hourOfYearPerMonth[monthIndex])/24.0);
    traceln("Day of month start: %s", dayOfMonth);
    traceln("Month of year start: %s", monthIndex);
    startDate.setMonth(monthIndex);
    startDate.setDate(dayOfMonth);
    startDate.setHours(0);
    startDate.setMinutes(0);
    traceln("Startdate: %s", startDate);
    //startDate.set
    getEngine().setStartDate(startDate);
    */
        initializeForecasts();

        initializeLiveDataSets();

        isDeserialised = true;
    }

    public Pair<DataSetMap, DataSetMap> getPeakWeekDataSets() {
        double[] electricityBalance_kW =
                rapidRunData.totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY).getTimeSeries_kW();
        double timeStep_h = timeParameters.getTimeStep_h();
        int weekSteps = roundToInt(7 * 24 / timeStep_h);

        int startIndex = roundToInt(rapidRunData.getHighestBalanceWeekStart_h(OL_EnergyCarriers.ELECTRICITY) / timeStep_h);
        int endIndex = min(startIndex + weekSteps, electricityBalance_kW.length);
        DataSetMap peakImportWeekAssetFlows = new DataSetMap(OL_AssetFlowCategories.class);
        for (OL_AssetFlowCategories assetFlowCategory : rapidRunData.assetFlowsAccumulators_kW.keySet()) {
            double[] assetFlowArray_kW = rapidRunData.assetFlowsAccumulators_kW.get(assetFlowCategory).getTimeSeries_kW();
            for (int i = startIndex; i < endIndex; i++) {
                peakImportWeekAssetFlows.get(assetFlowCategory).add(timeParameters.getTimeStep_h() * i, assetFlowArray_kW[i]);
            }
        }

        startIndex = roundToInt(rapidRunData.getLowestBalanceWeekStart_h(OL_EnergyCarriers.ELECTRICITY) / timeStep_h);
        endIndex = min(startIndex + weekSteps, electricityBalance_kW.length);
        DataSetMap peakExportWeekAssetFlows = new DataSetMap(OL_AssetFlowCategories.class);
        for (OL_AssetFlowCategories assetFlowCategory : rapidRunData.assetFlowsAccumulators_kW.keySet()) {
            double[] assetFlowArray_kW = rapidRunData.assetFlowsAccumulators_kW.get(assetFlowCategory).getTimeSeries_kW();
            for (int i = startIndex; i < endIndex; i++) {
                peakExportWeekAssetFlows.get(assetFlowCategory).add(timeParameters.getTimeStep_h() * i, assetFlowArray_kW[i]);
            }
        }

        return new Pair<>(peakImportWeekAssetFlows, peakExportWeekAssetFlows);
    }

    public List<GridConnection> getGridConnectionsCollectionPointer() {
        return this.gridConnections;
    }

    public List<GridConnection> getPausedGridConnectionsCollectionPointer() {
        return this.pausedGridConnections;
    }

    void runAggregators() {
        // Function used to perform central management functions (like setpoint battery steering)
        // Run energy coop aggrator
        for (EnergyCoop energyCoop : energyCoops) {
            energyCoop.operateAggregatorEnergyManagement(timeVariables);
        }
    }

    public Date getDate() {
        Date startDate = getEngine().getStartDate();
        long startDateUnixTime_ms = startDate.getTime();
        long runtime_ms = (long) (timeStepsElapsed * timeParameters.getTimeStep_h() * 60 * 60 * 1000);
        Date date = new Date();
        date.setTime(startDateUnixTime_ms + runtime_ms);
        return date;
    }

    void loopSimulation() {
        liveSimulationLoopCount++;
        timeStepsElapsed = 0;
        // The trip trackers restart from the clock, which runTimestep only moves after this.
        timeVariables.updateTimeVariables(timeStepsElapsed, timeParameters);
        gridConnections.forEach(GC -> GC.restartTripTrackers(timeVariables));
        getAllGridConnections().forEach(GC -> GC.chargingSessions.forEach(chargingSession -> chargingSession.restartSessionIndex(GC.chargePoint)));
        clearAllLiveDatasets();
        traceln("The simulation has been looped.");
    }

    void clearAllLiveDatasets() {
        // Note: We don't call createNewLiveDataSets on the LiveData, that creates new references which
        // would require the results UI to reload.
        // Energy Model
        liveData.resetLiveDatasets();
        // Energy Coops
        energyCoops.forEach(energyCoop -> energyCoop.liveData.resetLiveDatasets());
        // GridConnections
        gridConnections.forEach(GC -> GC.liveData.resetLiveDatasets());
        pausedGridConnections.forEach(GC -> GC.liveData.resetLiveDatasets());
    }

    public ArrayList<GridConnection> getAllGridConnections() {
        ArrayList<GridConnection> copyOfGridConnectionList = new ArrayList<>(gridConnections);
        copyOfGridConnectionList.addAll(pausedGridConnections);
        copyOfGridConnectionList.removeAll(Arrays.asList(
                // Remove all default gridconnections (no flex control, only used
                defaultGridConnections
        ));
        // for gridnode profile)
        return copyOfGridConnectionList;
    }

    public void checkConfiguration() {
        gridConnections.forEach(gc -> gc.checkConfiguration());
    }

    public List<GridNode> getRootGridNodes() {
        var topGridNodes = new ArrayList<GridNode>();

        for (var gridNode : this.gridNodes) {
            if (gridNode.parentNodeID == null) {
                topGridNodes.add(gridNode);
            }
        }

        return Collections.unmodifiableList(topGridNodes);
    }

    public double getCurrentInstalledBatteryCapacity_kWh() {
        double currentInstalledBatteryCapacity_kWh = 0.0;
        for (GridConnection gc : gridConnections) {
            if (gc.isActive()) {
                currentInstalledBatteryCapacity_kWh += gc.getCurrentInstalledBatteryCapacity_kWh();
            }
        }
        return currentInstalledBatteryCapacity_kWh;
    }
}
