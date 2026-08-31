package energy.lux.engine;
import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;
import static java.lang.Math.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;
import energy.lux.engine.actors.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.datastructures.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gis.*;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementPeakShaving;
import energy.lux.engine.managementclasses.assetmanagements.heatingmanagements.I_HeatingManagement;
import energy.lux.engine.optionlists.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.stream.Collectors;
import org.apache.commons.lang3.tuple.Triple;

public class EnergyModel extends Agent {
    public ZLink connections = new ZLink();
    public ArrayList<GridNode> pop_gridNodes = new ArrayList<GridNode>();

    public GridNode add_pop_gridNodes() {
        GridNode __e = new GridNode();
        pop_gridNodes.add(__e);
        return __e;
    }

    public void remove_pop_gridNodes(GridNode __e) {
        pop_gridNodes.remove(__e);
    }

    public ArrayList<GridConnection> pop_gridConnections = new ArrayList<GridConnection>();

    public GridConnection add_pop_gridConnections() {
        GridConnection __e = new GridConnection();
        pop_gridConnections.add(__e);
        return __e;
    }

    public void remove_pop_gridConnections(GridConnection __e) {
        pop_gridConnections.remove(__e);
    }

    public ArrayList<EnergyDataViewer> energyDataViewer = new ArrayList<EnergyDataViewer>();

    public EnergyDataViewer add_energyDataViewer() {
        EnergyDataViewer __e = new EnergyDataViewer();
        energyDataViewer.add(__e);
        return __e;
    }

    public void remove_energyDataViewer(EnergyDataViewer __e) {
        energyDataViewer.remove(__e);
    }

    public ArrayList<ConnectionOwner> pop_connectionOwners = new ArrayList<ConnectionOwner>();

    public ConnectionOwner add_pop_connectionOwners() {
        ConnectionOwner __e = new ConnectionOwner();
        pop_connectionOwners.add(__e);
        return __e;
    }

    public void remove_pop_connectionOwners(ConnectionOwner __e) {
        pop_connectionOwners.remove(__e);
    }

    public ArrayList<EnergySupplier> pop_energySuppliers = new ArrayList<EnergySupplier>();

    public EnergySupplier add_pop_energySuppliers() {
        EnergySupplier __e = new EnergySupplier();
        pop_energySuppliers.add(__e);
        return __e;
    }

    public void remove_pop_energySuppliers(EnergySupplier __e) {
        pop_energySuppliers.remove(__e);
    }

    public ArrayList<EnergyCoop> pop_energyCoops = new ArrayList<EnergyCoop>();

    // L4.5: reproduceer de AnyLogic-populatie-add-lifecycle (auto-onCreate) verbatim zoals de loader
    // dat
    // handmatig doet voor elk ander agent (gc-init-flex, Loader r.42-44 / r.420-423): zonder
    // energyModel
    // + onCreate is v_liveData null en NPE't f_addEnergyCoop -> f_initializeCustomCoop ->
    // f_initialize (r.631).
    // Enige aanroeper is f_addEnergyCoop, dat daardoor verbatim kan blijven; onCreate vereist
    // energyModel eerst.
    public EnergyCoop add_pop_energyCoops() {
        EnergyCoop __e = new EnergyCoop();
        pop_energyCoops.add(__e);
        __e.energyModel = this;
        __e.onCreate();
        return __e;
    }

    public void remove_pop_energyCoops(EnergyCoop __e) {
        pop_energyCoops.remove(__e);
    }

    public ArrayList<GridOperator> pop_gridOperators = new ArrayList<GridOperator>();

    public GridOperator add_pop_gridOperators() {
        GridOperator __e = new GridOperator();
        pop_gridOperators.add(__e);
        return __e;
    }

    public void remove_pop_gridOperators(GridOperator __e) {
        pop_gridOperators.remove(__e);
    }

    /**
     * The single national energy market. AnyLogic auto-instantiated this as an embedded agent; headless gets the
     * same thing as a field default, so it is non-null from construction — {@link #f_updatePricesForNextTimestep}
     * and the price-driven battery/supplier managements can read it without the Loader having wired it first.
     *
     * <p>(Open question carried over from the Loader: do we keep this? One battery management class uses it for
     * the EPEX price; most classes read the price straight off the profile pointer.)
     */
    public final NationalEnergyMarket nationalEnergyMarket = f_createNationalEnergyMarket();

    /** Back-reference wiring for the {@link #nationalEnergyMarket} field default: the market reads
     *  {@code energyModel.pp_dayAheadElectricityPricing_eurpMWh} when its price updates, so it needs its owner.
     *  Safe from a field initializer — the market only STORES the reference here, it reads nothing yet. */
    private NationalEnergyMarket f_createNationalEnergyMarket() {
        NationalEnergyMarket market = new NationalEnergyMarket();
        market.energyModel = this;
        return market;
    }

    public ArrayList<ZeroAgent> pop_governmentLayer = new ArrayList<ZeroAgent>();

    public ZeroAgent add_pop_governmentLayer() {
        ZeroAgent __e = new ZeroAgent();
        pop_governmentLayer.add(__e);
        return __e;
    }

    public void remove_pop_governmentLayer(ZeroAgent __e) {
        pop_governmentLayer.remove(__e);
    }

    public ArrayList<GCHouse> Houses = new ArrayList<GCHouse>();

    public GCHouse add_Houses() {
        GCHouse __e = new GCHouse();
        Houses.add(__e);
        return __e;
    }

    public void remove_Houses(GCHouse __e) {
        Houses.remove(__e);
    }

    public ArrayList<GCDistrictHeating> DistrictHeatingSystems = new ArrayList<GCDistrictHeating>();

    public GCDistrictHeating add_DistrictHeatingSystems() {
        GCDistrictHeating __e = new GCDistrictHeating();
        DistrictHeatingSystems.add(__e);
        return __e;
    }

    public void remove_DistrictHeatingSystems(GCDistrictHeating __e) {
        DistrictHeatingSystems.remove(__e);
    }

    public ArrayList<GCEnergyProduction> EnergyProductionSites = new ArrayList<GCEnergyProduction>();

    public GCEnergyProduction add_EnergyProductionSites() {
        GCEnergyProduction __e = new GCEnergyProduction();
        EnergyProductionSites.add(__e);
        return __e;
    }

    public void remove_EnergyProductionSites(GCEnergyProduction __e) {
        EnergyProductionSites.remove(__e);
    }

    public ArrayList<GCEnergyConversion> EnergyConversionSites = new ArrayList<GCEnergyConversion>();

    public GCEnergyConversion add_EnergyConversionSites() {
        GCEnergyConversion __e = new GCEnergyConversion();
        EnergyConversionSites.add(__e);
        return __e;
    }

    public void remove_EnergyConversionSites(GCEnergyConversion __e) {
        EnergyConversionSites.remove(__e);
    }

    public ArrayList<GCUtility> UtilityConnections = new ArrayList<GCUtility>();

    public GCUtility add_UtilityConnections() {
        GCUtility __e = new GCUtility();
        UtilityConnections.add(__e);
        return __e;
    }

    public void remove_UtilityConnections(GCUtility __e) {
        UtilityConnections.remove(__e);
    }

    public ArrayList<GCGridBattery> GridBatteries = new ArrayList<GCGridBattery>();

    public GCGridBattery add_GridBatteries() {
        GCGridBattery __e = new GCGridBattery();
        GridBatteries.add(__e);
        return __e;
    }

    public void remove_GridBatteries(GCGridBattery __e) {
        GridBatteries.remove(__e);
    }

    public ArrayList<GIS_Building> pop_GIS_Buildings = new ArrayList<GIS_Building>();

    public GIS_Building add_pop_GIS_Buildings() {
        GIS_Building __e = new GIS_Building();
        pop_GIS_Buildings.add(__e);
        return __e;
    }

    public void remove_pop_GIS_Buildings(GIS_Building __e) {
        pop_GIS_Buildings.remove(__e);
    }

    public ArrayList<GIS_Object> pop_GIS_Objects = new ArrayList<GIS_Object>();

    public GIS_Object add_pop_GIS_Objects() {
        GIS_Object __e = new GIS_Object();
        pop_GIS_Objects.add(__e);
        return __e;
    }

    public void remove_pop_GIS_Objects(GIS_Object __e) {
        pop_GIS_Objects.remove(__e);
    }

    public ArrayList<GIS_Parcel> pop_GIS_Parcels = new ArrayList<GIS_Parcel>();

    public GIS_Parcel add_pop_GIS_Parcels() {
        GIS_Parcel __e = new GIS_Parcel();
        pop_GIS_Parcels.add(__e);
        return __e;
    }

    public void remove_pop_GIS_Parcels(GIS_Parcel __e) {
        pop_GIS_Parcels.remove(__e);
    }

    public ArrayList<GCPublicCharger> PublicChargers = new ArrayList<GCPublicCharger>();

    public GCPublicCharger add_PublicChargers() {
        GCPublicCharger __e = new GCPublicCharger();
        PublicChargers.add(__e);
        return __e;
    }

    public void remove_PublicChargers(GCPublicCharger __e) {
        PublicChargers.remove(__e);
    }

    public ArrayList<GCNeighborhood> Neighborhoods = new ArrayList<GCNeighborhood>();

    public GCNeighborhood add_Neighborhoods() {
        GCNeighborhood __e = new GCNeighborhood();
        Neighborhoods.add(__e);
        return __e;
    }

    public void remove_Neighborhoods(GCNeighborhood __e) {
        Neighborhoods.remove(__e);
    }

    public double // RECONSTRUCTED dangling ref: sim timestep (h); verify vs 8.9.9.
    // RECONSTRUCTED dangling ref: sim timestep (h); verify vs 8.9.9.
    p_timeStep_h = 0.25;
    // PHASE2: default 0.25 (AnyLogic param default) so the field initializer acc_totalDLRfactor_f =
    // new ZeroAccumulator(true, p_timeStep_h, 8760) does not throw on resolution 0.0. DLR is dead
    // code
    // (commented out); the run uses p_timeParameters.getTimeStep_h(), not this field.
    // Fraction of yearly demand in MWh per hour, multiplied by demand in MWh per year = MW for that
    // hour
    public J_ProfilePointer pp_windProduction_fr;
    public int v_timeStepsElapsed = 0;
    public double v_totalBatteryChargeAmount_MWh;
    public double v_totalBatteryDischargeAmount_MWh;
    public double v_totalBatteryEnergyUsed_MWh;
    public double v_totalEnergyCurtailed_MWh;
    public double v_timeSeriesRuntime_ms;
    public double v_gridNodesRuntime_ms;
    public double v_gridConnectionsRuntime_ms;
    public double v_incentivesRuntime_ms;
    public double v_financialsRuntime_ms;
    public double v_modelSelfSufficiency_fr = 0;
    public double v_modelSelfConsumption_fr = 0;
    public boolean v_isRapidRun = false;
    public double v_batteryStoredEnergyDeltaSinceStart_MWh = 0;
    // Results-plumbing exposure (PORT-GAP, fold into extract_agents.py): total end-of-sim
    // stored-energy delta
    // (battery + thermal) used by the engine's own balance check (line 1207). Was a method-LOCAL —
    // promoted to
    // a field so the parity harness / results layer can assert the SAME closure the engine warns on
    // (for heat
    // runs the thermal term is non-zero: building thermal mass). No physics change; value is
    // identical.
    public double v_totalDeltaStoredEnergy_MWh = 0;
    public double v_totalEnergyProduced_MWh = 0;
    public double v_totalEnergySelfConsumed_MWh = 0;
    public double v_currentFinalEnergyConsumption_kW;
    public double v_currentPrimaryEnergyProduction_kW;
    public double v_currentEnergyCurtailed_kW;
    public double v_currentEnergyImport_kW;
    public double v_currentEnergyExport_kW;
    public double v_currentElectricityImport_kW;
    public double v_currentElectricityExport_kW;
    public double v_totalElectricityConsumed_MWh = 0;
    public double v_totalElectricityProduced_MWh = 0;
    public double v_totalElectricitySelfConsumed_MWh = 0;
    public double v_currentPrimaryEnergyProductionHeatpumps_kW;
    public double v_individualSelfConsumption_fr = 0;
    public double v_collectiveSelfConsumption_fr = 0;
    public double v_individualSelfSufficiency_fr = 0;
    public double v_kpiCalcsRuntime_ms = 0;
    public double v_electricityYieldForecast_fr;
    public double v_currentDLRfactor_fr = 1.0;
    public double v_minDLRfactor_fr = 2;
    public double v_maxDLRfactor_fr = 1;
    public ZeroAccumulator acc_totalDLRfactor_f = new ZeroAccumulator(true, p_timeStep_h, 8760);
    // Fraction of yearly demand in MWh per hour, multiplied by demand in MWh per year = MW for that
    // hour
    public J_ProfilePointer pp_PVProduction35DegSouth_fr;
    public J_ProfileForecaster pf_windProduction_fr;
    public J_ProfileForecaster pf_PVProduction35DegSouth_fr;
    public J_ProfileForecaster pf_dayAheadElectricityPricing_eurpMWh;
    public J_ProfilePointer pp_dayAheadElectricityPricing_eurpMWh;
    public J_FlowsMap fm_currentBalanceFlows_kW = new J_FlowsMap();
    public double v_totalEnergyImport_MWh = 0;
    public double v_totalEnergyExport_MWh = 0;
    public double v_totalEnergyConsumed_MWh = 0;
    public J_FlowsMap fm_currentConsumptionFlows_kW = new J_FlowsMap();
    public J_FlowsMap fm_currentProductionFlows_kW = new J_FlowsMap();
    public J_RapidRunData v_previousRunData = null;
    public J_RapidRunData v_rapidRunData;
    public J_LiveData v_liveData = new J_LiveData();
    public J_AssetsMetaData v_liveAssetsMetaData = new J_AssetsMetaData(this);
    public J_ConnectionMetaData v_liveConnectionMetaData = new J_ConnectionMetaData(this);
    // Fraction of yearly demand in MWh per hour, multiplied by demand in MWh per year = MW for that
    // hour
    public J_ProfilePointer pp_PVProduction15DegEastWest_fr;
    // Fraction of yearly demand in MWh per hour, multiplied by demand in MWh per year = MW for that
    // hour
    // PORT NOTE: that AnyLogic description is copied from the production profiles and does not
    // describe
    // this field - this pointer carries ambient temperature in degC, not a fraction of yearly demand.
    public J_ProfilePointer pp_ambientTemperature_degC;
    public J_ProfileForecaster pf_PVProduction15DegEastWest_fr;
    public J_ProfileForecaster pf_ambientTemperature_degC;
    public J_ValueMap<OL_AssetFlowCategories> fm_currentAssetFlows_kW = new J_ValueMap(OL_AssetFlowCategories.class);
    public double v_batteryStoredEnergy_kWh;
    public J_FlowsMap fm_consumptionForHeating_kW = new J_FlowsMap();
    public J_FlowsMap fm_heatFromEnergyCarrier_kW = new J_FlowsMap();
    public int v_liveSimLoopCount = 0;
    public J_ProfilePointer pp_CO2EmissionFactorElectricityImport_kgpkWh;
    public J_ProfileForecaster pf_CO2EmissionFactorElectricityImport_kgpkWh;
    public Map<Integer, List<J_ProfilePointer>> map_nrOfResidentsToDHWprofiles = new HashMap<>();
    // Schakelaar om optionele visualisatie-agent te creëren.
    //
    // @since: Sprint 6
    // @author: Jorrit
    // PORT NOTE: that AnyLogic description is copied from a visualisation-agent switch and does not
    // describe this field - this boolean turns parallel computation of the connection owners on.
    public boolean b_parallelizeConnectionOwners;
    // Boolean om paralelle berekening van gridconnections aan te zetten.
    //
    // @since: Sprint 6
    // @author: Gillis
    public boolean b_parallelizeGridConnections;
    public double p_tempForecastTime_h;
    public TextFile p_truckTripsCsv;
    public TextFile p_householdTripsCsv;
    public TextFile p_cookingPatternCsv;
    public J_AVGC_data avgc_data;
    // Schakelaar om optionele visualisatie-agent te creëren.
    //
    // @since: Sprint 6
    // @author: Jorrit
    // PORT NOTE: that AnyLogic description is copied from a visualisation-agent switch and does not
    // describe this field - this boolean enables DLR (dynamic line rating).
    public boolean b_enableDLR;
    public boolean b_isInitialized;
    // Schakelaar om optionele visualisatie-agent te creëren.
    //
    // @since: Sprint 6
    // @author: Jorrit
    // PORT NOTE: that AnyLogic description is copied from a visualisation-agent switch and does not
    // describe this field - this boolean keeps the previous rapid-run result set in memory.
    public boolean b_storePreviousRapidRunData;
    public String p_regionName;
    public boolean b_isDeserialised;
    // This is an AnyLogic parameter, instead of a variable as the name might suggest, because there
    // should
    // only be one instance of this class, created at initialisation.
    public J_TimeVariables p_timeVariables;
    public J_TimeParameters p_timeParameters;
    public double p_pvForecastTime_h;
    public double p_windForecastTime_h;
    public double p_epexForecastTime_h;
    public double p_CO2EmissionFactorForecastTime_h;
    public ArrayList<ConnectionOwner> c_connectionOwners = new ArrayList<>();
    public ArrayList<GridConnection> c_gridConnections = new ArrayList<>();
    public ArrayList<GridNode> c_gridNodesHeat = new ArrayList<>();
    public ArrayList<J_EAProduction> c_productionAssets = new ArrayList<>();
    public ArrayList<J_EA> c_ambientDependentAssets = new ArrayList<>();
    public ArrayList<J_EA> c_energyAssets = new ArrayList<>();
    public ArrayList<J_EAStorage> c_storageAssets = new ArrayList<>();
    // BP-Future port (PHASE 1, blueprint docs/handoffs/BP_FUTURE_MACHINERY_BLUEPRINT.md): per-company
    // Current/Future scenario plans, keyed by GridConnection.p_uid. Populated in PHASE 2, read in
    // PHASE 3+.
    // Dormant until the scenario apply/dispatch land -> no effect on any current run.
    public LinkedHashMap<String, J_scenario_Current> c_scenarioMap_Current = new LinkedHashMap<>();
    public LinkedHashMap<String, J_scenario_Future> c_scenarioMap_Future = new LinkedHashMap<>();
    // BP-Future port (PHASE 3b, blueprint quirk 7): the headless analogue of zero_Interface's
    // interface-level
    // vehicle collections. c_orderedVehicles is the traversal-ordered list the per-company slider
    // setters walk
    // to convert petroleum<->EV/H2 (findFirst removal + add(0,..) PREPEND order is
    // parity-load-bearing for
    // config). c_additionalVehicles maps each company GC's p_uid to the vehicles created ON TOP of
    // the current
    // fleet. Built ONCE by f_ensureVehicleCollectionsInitialized() at the first company scenario
    // apply
    // (equivalent to Zero_Interface f_initialElectricVehiclesOrder:503 +
    // f_initializeAdditionalVehicles:3044,
    // which run post-load / pre-scenario). Never read by the simulation -> zero effect on Huidige
    // results.
    public List<I_Vehicle> c_orderedVehicles = new ArrayList<>();
    public Map<String, List<I_Vehicle>> c_additionalVehicles = new LinkedHashMap<>();
    private boolean c_vehicleCollectionsInitialized = false;
    // Zero_Interface UI-startup state (Woonwijk mobiliteit): headless analogue of the interface-agent
    // collections built by f_initialChargerOrder (Functions.java:1942) and
    // f_initializePrivateAndPublicParkingCarsOrder (Functions.java:2798), run by
    // loader.InterfaceStartup at the
    // end of every load (AnyLogic always runs f_UIStartup before any run — the goldens carry this
    // state).
    // Read by the (future) public-chargers/V2G slider layer; the ONLY physics side-effect happens at
    // build time
    // (petrol cars mapped to ACTIVE chargers are removeEnergyAsset'd, source :2834-2839). Keyed by
    // p_uid (String).
    public ArrayList<GCPublicCharger> c_orderedV1GChargers = new ArrayList<>();
    public ArrayList<GCPublicCharger> c_orderedV2GChargers = new ArrayList<>();
    public ArrayList<GCPublicCharger> c_orderedPublicChargers = new ArrayList<>();
    public List<I_Vehicle> c_orderedVehiclesPrivateParking = new ArrayList<>();
    public Map<String, List<J_EAFuelVehicle>> c_mappingOfVehiclesPerCharger = new LinkedHashMap<>();
    public ArrayList<J_EAEV> c_EVs = new ArrayList<>();
    public ArrayList<Actor> c_actors = new ArrayList<>();
    // A subGridConnections are a subset of (children of) of GridConnections that are "part" of
    // another GC
    // and thus are not counted towards the totals.
    public ArrayList<GridConnection> c_subGridConnections = new ArrayList<>();
    public ArrayList<GridNode> c_gridNodeExecutionList = new ArrayList<>();
    public ArrayList<GridNode> c_gridNodeExecutionListReverse = new ArrayList<>();
    // A paused GridConnection is removed from the collection c_gridConnections and stored in here.
    // Paused
    // GridConnections are not operated or counted towards totals.
    public ArrayList<GridConnection> c_pausedGridConnections = new ArrayList<>();
    public ArrayList<J_ProfilePointer> c_profiles = new ArrayList<>();
    public ArrayList<J_ProfileForecaster> c_forecasts = new ArrayList<>();
    public ArrayList<List<J_ChargingSessionData>> c_chargerProfiles = new ArrayList<>();
    // The keys are triples: ( heatingType, boolean hasBuildingThermalModel, boolean hasHeatBuffer ).
    // These
    // map to classes (not instances!) that implement the heating interface. The classes are usually
    // instantiated with the GridConnection as an argument of the constructor.
    // An example of how to use this mapping to create an instance for a triple t, and GridConnection
    // gc:
    // I_HeatingManagement x =
    // c_defaultHeatingStrategies.get(t).getDeclaredConstructor(GridConnection.class,
    // OL_GridConnectionHeatingType.class).newInstance(gc, heatingType);
    public LinkedHashMap<Triple<OL_GridConnectionHeatingType, Boolean, Boolean>, Class<? extends I_HeatingManagement>> c_defaultHeatingStrategies =
            new LinkedHashMap<>();

    // ---- AdditionalClassCode ----
    public OL_ResultScope getScope() {
        return OL_ResultScope.ENERGYMODEL;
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

    public static void forceSetOwner(Agent agent, AgentArrayList pop) throws Exception {
        Agent owner = pop.getOwner();
        Field f = Agent.class.getDeclaredField("d");
        f.setAccessible(true);
        f.set(agent, owner);
        Field ff = Agent.class.getDeclaredField("j");
        ff.setAccessible(true);
        ff.set(agent, pop);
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
        v_liveData = new J_LiveData();
        v_liveData.activeEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        v_liveData.activeProductionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        v_liveData.activeConsumptionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
        v_liveData.connectionMetaData = v_liveConnectionMetaData;
        v_liveData.assetsMetaData = v_liveAssetsMetaData;
    }

    // ---- Functions ----
    void f_updatePricesForNextTimestep() {
        // Update the dayaheadprice
        nationalEnergyMarket.f_updateEnergyPrice(p_timeParameters, p_timeVariables);
        //
        for (EnergySupplier e : pop_energySuppliers) {
            e.f_updateEnergyPrice();
        }
        for (GridOperator g : pop_gridOperators) {
            if (g.p_hasCongestionPricing) {
                g.f_updateCongestionTariff();
            }
        }
        for (EnergyCoop e : pop_energyCoops) {
            // e.f_updateEnergyPrice();
            // e.f_updateOtherIncentives();
            // e.f_setPriceBandsExperiment();
            e.f_updateIncentives();
        }

        for (GridNode GN : c_gridNodeExecutionListReverse) {
            GN.f_propagateNodalPricing();
        }
        /*if (p_parallelize) {
    	c_connectionOwners.parallelStream().forEach(co -> co.f_updateIncentives());
    } else {*/
        for (ConnectionOwner c : pop_connectionOwners) {
            c.f_updateIncentives();
        }
        // }
    }

    void f_updateTimeseries() {
        //
        c_profiles.forEach(p -> p.updateValue(p_timeVariables.getT_h()));
        // if (b_enableDLR) {
        // v_currentDLRfactor_fr = 1 + max(-0.1,pp_windProduction_fr.getCurrentValue() *
        // 0.025*(30-pp_ambientTemperature_degC.getCurrentValue()) + 0.5 -
        // pp_PVProduction35DegSouth_fr.getCurrentValue());
        // v_currentDLRfactor_fr = 1 + uniform(-0.1, 1.0);
        // v_minDLRfactor_fr = min (v_minDLRfactor_fr, v_currentDLRfactor_fr);
        // v_maxDLRfactor_fr = max (v_maxDLRfactor_fr, v_currentDLRfactor_fr);
        // acc_totalDLRfactor_f.addStep( v_currentDLRfactor_fr);
        /*if (v_currentDLRfactor_fr < 0.5) {
    	traceln("v_currentDLRfactor_fr is invalid! %s", v_currentDLRfactor_fr);
    	pauseSimulation();
    }*/
        // }
        // traceln("Current DLR factor: %s, ", v_currentDLRfactor_fr);
        // traceln("Time hour " + time(HOUR) + ", t_h " + t_h + ", fleet demand " +
        // v_currentLogisticsFleetEDemand_fr);
        // Update ambient dependent assets
        f_updateAmbientDependentAssets();
        // Update forecasts,  the relevant profile pointers are already updated above
        c_forecasts.forEach(f -> f.updateForecast(p_timeVariables.getT_h()));
        // The ElectricityYieldForecast assumes solar and wind forecasts have the same forecast time
        if (v_liveAssetsMetaData.totalInstalledPVPower_kW + v_liveAssetsMetaData.totalInstalledWindPower_kW > 0) {
            v_electricityYieldForecast_fr = (pf_PVProduction35DegSouth_fr.getForecast() * v_liveAssetsMetaData.totalInstalledPVPower_kW
                    + pf_windProduction_fr.getForecast() * v_liveAssetsMetaData.totalInstalledWindPower_kW) / (v_liveAssetsMetaData.totalInstalledPVPower_kW
                    + v_liveAssetsMetaData.totalInstalledWindPower_kW);
        }

        for (GridNode GN : c_gridNodeExecutionList) {
            GN.f_updateForecasts();
        }
    }

    void f_calculateGridnodeFlows() {
        v_currentElectricityImport_kW = 0;
        v_currentElectricityExport_kW = 0;

        for (GridNode n : c_gridNodeExecutionList) {
            n.f_calculateEnergyBalance(p_timeVariables, p_timeParameters, v_isRapidRun);
        }

        for (GridNode n : f_getRootGridNodes()) {
            if (n.p_energyCarrier == OL_EnergyCarriers.ELECTRICITY) {
                v_currentElectricityImport_kW += max(0, n.v_currentLoad_kW);
                v_currentElectricityExport_kW += max(0, -n.v_currentLoad_kW);
            }
        }
    }

    void f_calculateActorFlows() {
        /*
    if (b_parallelizeConnectionOwners) {
    	c_connectionOwners.parallelStream().forEach(co -> co.f_updateFinances());
    } else {
    	for (ConnectionOwner c : pop_connectionOwners) {
    		c.f_updateFinances();
    	}
    }
    */
        for (EnergyCoop h : pop_energyCoops) {
            h.f_calculateEnergyBalance(p_timeVariables, v_isRapidRun);
        }
        /*for (EnergySupplier e : pop_energySuppliers) {
    	e.f_updateFinances();
    }*/
    }

    public void f_sumBatteryUse() {
        v_totalBatteryDischargeAmount_MWh = 0;
        v_totalBatteryChargeAmount_MWh = 0;
        v_totalBatteryEnergyUsed_MWh = 0;

        for (J_EA ea : c_energyAssets) {
            // Single loop of all assets without using c_EVs and c_storageAssets
            if (ea.ownerIsActive()) {
                if (ea instanceof J_EAStorageElectric storageElectric) {
                    v_totalBatteryDischargeAmount_MWh += storageElectric.getTotalDischargeAmount_kWh() / 1000;
                    v_totalBatteryChargeAmount_MWh += storageElectric.getTotalChargeAmount_kWh() / 1000;
                    v_totalBatteryEnergyUsed_MWh += storageElectric.getEnergyUsed_kWh() / 1000;
                }

                if (ea instanceof J_EAEV ev) {
                    v_totalBatteryDischargeAmount_MWh += ev.getTotalDischargeAmount_kWh() / 1000;
                    v_totalBatteryChargeAmount_MWh += ev.getTotalChargeAmount_kWh() / 1000;
                    v_totalBatteryEnergyUsed_MWh += ev.getEnergyUsed_kWh() / 1000;
                }

                if (ea instanceof J_EAChargingSession cs) {
                    v_totalBatteryDischargeAmount_MWh += cs.getTotalDischargeAmount_kWh() / 1000;
                    v_totalBatteryChargeAmount_MWh += cs.getTotalChargeAmount_kWh() / 1000;
                    v_totalBatteryEnergyUsed_MWh += cs.getEnergyUsed_kWh() / 1000;
                }
            }
        }
        // Calculate delta stored energy in battery for energy balance check
        v_batteryStoredEnergyDeltaSinceStart_MWh = v_totalBatteryChargeAmount_MWh - v_totalBatteryDischargeAmount_MWh - v_totalBatteryEnergyUsed_MWh;
        if (v_batteryStoredEnergyDeltaSinceStart_MWh == Double.NaN) {
            v_batteryStoredEnergyDeltaSinceStart_MWh = 0;
        }
        traceln("Electricity delta in batteries (including EVs): "
                + v_batteryStoredEnergyDeltaSinceStart_MWh
                + " MWh");
    }

    void f_calculateGridConnectionFlows() {
        fm_currentProductionFlows_kW.clear();
        fm_currentConsumptionFlows_kW.clear();
        fm_currentBalanceFlows_kW.clear();
        fm_heatFromEnergyCarrier_kW.clear();
        fm_consumptionForHeating_kW.clear();
        fm_currentAssetFlows_kW.clear();

        v_currentFinalEnergyConsumption_kW = 0;
        v_currentPrimaryEnergyProduction_kW = 0;
        v_currentEnergyCurtailed_kW = 0;
        v_currentPrimaryEnergyProductionHeatpumps_kW = 0;
        v_batteryStoredEnergy_kWh = 0;

        if (b_parallelizeGridConnections) {
            c_gridConnections.parallelStream().forEach(gc -> {
                if (!(gc instanceof GCDistrictHeating)) {
                    gc.f_calculateEnergyBalance(p_timeVariables, v_isRapidRun);
                }
            });
        } else {
            for (GridConnection gc : c_gridConnections) {
                if (!(gc instanceof GCDistrictHeating)) {
                    gc.f_calculateEnergyBalance(p_timeVariables, v_isRapidRun);
                }
            }
        }

        for (GCDistrictHeating GCDH : DistrictHeatingSystems) {
            if (GCDH.f_isActive()) {
                GCDH.f_calculateEnergyBalance(p_timeVariables, v_isRapidRun);
            }
        }
        // OLD LOCATION OF AGGREGATOR CALL, NECESSARY IF MANAGEMENT IS WITHOUT TIME STEP DELAY
        for (GridConnection gc : c_gridConnections) {
            // Can't do this in parallel due to different threads writing to the
            // same values!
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
        }

        for (GridConnection gc : c_subGridConnections) {
            gc.f_calculateEnergyBalance(p_timeVariables, v_isRapidRun);
        }

        v_currentEnergyImport_kW = 0.0;
        v_currentEnergyExport_kW = 0.0;
        for (OL_EnergyCarriers EC : v_liveData.activeEnergyCarriers) {
            double netFlow_kW = fm_currentBalanceFlows_kW.get(EC);
            v_currentEnergyImport_kW += max(0, netFlow_kW);
            v_currentEnergyExport_kW += max(0, -netFlow_kW);
        }
        // Call aggregator functions (ONLY WORK WITH TIME STEP DELAY FOR NOW) (LOCATION OF THIS CALL IS
        // NOT DETERMINED YET, FOR NOW HERE)
        f_runAggregators();
    }

    private void f_initializeForecasts() {
        pf_ambientTemperature_degC = new J_ProfileForecaster(
                null,
                pp_ambientTemperature_degC,
                p_tempForecastTime_h,
                p_timeVariables.getT_h(),
                p_timeParameters.getTimeStep_h()
        );
        c_forecasts.add(pf_ambientTemperature_degC);

        pf_PVProduction35DegSouth_fr = new J_ProfileForecaster(
                null,
                pp_PVProduction35DegSouth_fr,
                p_pvForecastTime_h,
                p_timeVariables.getT_h(),
                p_timeParameters.getTimeStep_h()
        );
        c_forecasts.add(pf_PVProduction35DegSouth_fr);

        pf_PVProduction15DegEastWest_fr = new J_ProfileForecaster(
                null,
                pp_PVProduction15DegEastWest_fr,
                p_pvForecastTime_h,
                p_timeVariables.getT_h(),
                p_timeParameters.getTimeStep_h()
        );
        c_forecasts.add(pf_PVProduction15DegEastWest_fr);

        pf_windProduction_fr = new J_ProfileForecaster(
                null,
                pp_windProduction_fr,
                p_windForecastTime_h,
                p_timeVariables.getT_h(),
                p_timeParameters.getTimeStep_h()
        );
        c_forecasts.add(pf_windProduction_fr);

        pf_dayAheadElectricityPricing_eurpMWh = new J_ProfileForecaster(
                null,
                pp_dayAheadElectricityPricing_eurpMWh,
                p_epexForecastTime_h,
                p_timeVariables.getT_h(),
                p_timeParameters.getTimeStep_h()
        );
        c_forecasts.add(pf_dayAheadElectricityPricing_eurpMWh);

        pf_CO2EmissionFactorElectricityImport_kgpkWh = new J_ProfileForecaster(
                null,
                pp_CO2EmissionFactorElectricityImport_kgpkWh,
                p_CO2EmissionFactorForecastTime_h,
                p_timeVariables.getT_h(),
                p_timeParameters.getTimeStep_h()
        );
        c_forecasts.add(pf_CO2EmissionFactorElectricityImport_kgpkWh);
    }

    public void f_runRapidSimulation() {
        pauseSimulation();

        traceln(" ");
        traceln("*** Running headless simulation *** ");
        traceln(" ");

        double startTime1 = System.currentTimeMillis();

        int v_timeStepsElapsed_live = v_timeStepsElapsed;
        v_timeStepsElapsed = 0;
        p_timeVariables.updateTimeVariables(v_timeStepsElapsed, p_timeParameters);
        //// Store and reset model states
        for (GridConnection GC : c_gridConnections) {
            if (GC.v_rapidRunData != null) {
                if (b_storePreviousRapidRunData) {
                    GC.v_previousRunData = GC.v_rapidRunData;
                }
            }
            // TODO: Fix Boolean store assets here?
            GC.v_rapidRunData = new J_RapidRunData(p_timeParameters, true);
            GC.v_rapidRunData.assetsMetaData = GC.v_liveAssetsMetaData.getClone();
            GC.v_rapidRunData.assetsMetaData.saveActiveAssetAndCapacities(new ArrayList<>(List.of(GC)));
            GC.v_rapidRunData.connectionMetaData = GC.v_liveConnectionMetaData.getClone();
            GC.v_rapidRunData.initializeAccumulators(
                    GC.v_liveData.activeEnergyCarriers,
                    GC.v_liveData.activeConsumptionEnergyCarriers,
                    GC.v_liveData.activeProductionEnergyCarriers,
                    // f_initializeAccumulators();
                    GC.v_liveAssetsMetaData.activeAssetFlows
            );
            // f_resetStates resets the accumulators in rapidrundata, so must be after copying the
            // previous run data
            GC.f_resetStates(p_timeVariables);
        }
        for (GridConnection GC : c_subGridConnections) {
            GC.f_resetStates(p_timeVariables);
        }

        for (GridNode GN : pop_gridNodes) {
            GN.f_resetStates(p_timeParameters);
        }

        for (ConnectionOwner CO : pop_connectionOwners) {
            CO.f_resetStates();
        }

        for (EnergyCoop EC : pop_energyCoops) {
            if (EC.v_rapidRunData != null) {
                if (b_storePreviousRapidRunData) {
                    EC.v_previousRunData = EC.v_rapidRunData;
                }
            }
            EC.v_rapidRunData = new J_RapidRunData(p_timeParameters, true);
            EC.v_rapidRunData.assetsMetaData = EC.v_liveAssetsMetaData.getClone();
            EC.v_rapidRunData.assetsMetaData.saveActiveAssetAndCapacities(EC.f_getAllChildMemberGridConnections());
            EC.v_rapidRunData.connectionMetaData = EC.v_liveConnectionMetaData.getClone();
            EC.v_rapidRunData.setStoreTotalAssetFlows(true);
            EC.v_rapidRunData.initializeAccumulators(
                    EC.v_liveData.activeEnergyCarriers,
                    EC.v_liveData.activeConsumptionEnergyCarriers,
                    EC.v_liveData.activeProductionEnergyCarriers,
                    EC.v_liveAssetsMetaData.activeAssetFlows
            );
            EC.f_resetStates();
        }

        c_profiles.forEach(p -> p.updateValue(p_timeParameters.getRunStartTime_h()));
        c_forecasts.forEach(p -> p.initializeForecast(p_timeParameters.getRunStartTime_h()));

        if (v_rapidRunData != null && b_storePreviousRapidRunData) {
            v_previousRunData = v_rapidRunData;
        }
        v_rapidRunData = new J_RapidRunData(p_timeParameters, true);
        v_rapidRunData.assetsMetaData = v_liveAssetsMetaData.getClone();
        v_rapidRunData.assetsMetaData.saveActiveAssetAndCapacities(c_gridConnections);
        v_rapidRunData.connectionMetaData = v_liveConnectionMetaData.getClone();
        v_rapidRunData.initializeAccumulators(
                v_liveData.activeEnergyCarriers,
                v_liveData.activeConsumptionEnergyCarriers,
                v_liveData.activeProductionEnergyCarriers,
                // f_initializeAccumulators();
                v_liveAssetsMetaData.activeAssetFlows
        );
        f_resetAnnualValues();

        v_isRapidRun = true;
        //// Run energy calculations loop
        for (
                v_timeStepsElapsed = 0;
                v_timeStepsElapsed < (p_timeParameters.getRunEndTime_h() - p_timeParameters.getRunStartTime_h()) / p_timeParameters.getTimeStep_h();
                v_timeStepsElapsed++) {
            // Update time-series for model-wide variables (such as temps, wind, etc.)
            double startTime = System.currentTimeMillis();
            p_timeVariables.updateTimeVariables(v_timeStepsElapsed, p_timeParameters);
            f_updateTimeseries();
            v_timeSeriesRuntime_ms += (System.currentTimeMillis() - startTime);
            // Operate assets on each gridConnection
            startTime = System.currentTimeMillis();
            f_calculateGridConnectionFlows();
            v_gridConnectionsRuntime_ms += (System.currentTimeMillis() - startTime);
            // Calculate grid node flows
            startTime = System.currentTimeMillis();
            f_calculateGridnodeFlows();
            v_gridNodesRuntime_ms += (System.currentTimeMillis() - startTime);
            // Financial accounting of energy flows
            startTime = System.currentTimeMillis();
            f_calculateActorFlows();
            v_financialsRuntime_ms += (System.currentTimeMillis() - startTime);
            // Update elektriciteitsprijzen
            startTime = System.currentTimeMillis();
            f_updatePricesForNextTimestep();
            v_incentivesRuntime_ms += (System.currentTimeMillis() - startTime);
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
                    p_timeVariables
            );
        }
        //// Caclulate KPIs
        double startTime = System.currentTimeMillis();
        f_calculateKPIs();
        // Perform energy balance check
        f_performEnergyBalanceCheck();

        v_kpiCalcsRuntime_ms = (System.currentTimeMillis() - startTime);

        traceln("---FINISHED YEAR MODEL RUN----");
        //// Return model to previous state to continue simulation run
        v_timeStepsElapsed = v_timeStepsElapsed_live;
        p_timeVariables.updateTimeVariables(v_timeStepsElapsed, p_timeParameters);

        for (GridConnection GC : c_gridConnections) {
            GC.f_resetStatesAfterRapidRun();
        }

        v_isRapidRun = false;

        double duration = System.currentTimeMillis() - startTime1;

        traceln("*** headless run duration: " + duration / 1000 + " s ***");

        traceln("Live-sim t_h after rapidRun: %s", p_timeVariables.getT_h());
        if (b_isDeserialised) {
            traceln("Anylogic Model time(HOUR): %s", time(HOUR));
        }
        c_profiles.forEach(p -> p.updateValue(p_timeVariables.getT_h()));
        c_forecasts.forEach(p -> p.initializeForecast(p_timeVariables.getT_h()));
    }

    public void f_calculateKPIs() {
        pop_gridNodes.forEach(gn -> gn.f_calculateKPIs());

        pop_energyCoops.forEach(ec -> ec.f_calculateKPIs());
        // Totals from accumulators:
        v_totalElectricityConsumed_MWh = v_rapidRunData.getTotalElectricityConsumed_MWh();
        v_totalElectricityProduced_MWh = v_rapidRunData.getTotalElectricityProduced_MWh();

        v_totalEnergyConsumed_MWh = v_rapidRunData.getTotalEnergyConsumed_MWh();
        v_totalEnergyProduced_MWh = v_rapidRunData.getTotalEnergyProduced_MWh();
        v_totalEnergyImport_MWh = v_rapidRunData.am_totalBalanceAccumulators_kW.totalIntegralPos_kWh() / 1000;
        v_totalEnergyExport_MWh = -v_rapidRunData.am_totalBalanceAccumulators_kW.totalIntegralNeg_kWh() / 1000;
        v_totalEnergyCurtailed_MWh = v_rapidRunData.getTotalEnergyCurtailed_MWh();
        // Electricity self consumption
        v_individualSelfSufficiency_fr = sum(c_gridConnections, gc -> gc.v_rapidRunData.getTotalElectricitySelfConsumed_MWh()) / v_totalElectricityConsumed_MWh;
        v_individualSelfConsumption_fr = sum(c_gridConnections, gc -> gc.v_rapidRunData.getTotalElectricitySelfConsumed_MWh()) / v_totalElectricityProduced_MWh;
        v_totalElectricitySelfConsumed_MWh = v_rapidRunData.getTotalElectricitySelfConsumed_MWh();
        v_collectiveSelfConsumption_fr = v_totalElectricitySelfConsumed_MWh / v_totalElectricityProduced_MWh;

        traceln("");
        traceln("__--** Totals **--__");
        traceln("Energy consumed: " + v_totalEnergyConsumed_MWh + " MWh");
        traceln("Energy produced: " + v_totalEnergyProduced_MWh + " MWh");
        traceln("Energy import: " + v_totalEnergyImport_MWh + " MWh");
        traceln("Energy export: " + v_totalEnergyExport_MWh + " MWh");
    }

    public void f_resetAnnualValues() {
        v_rapidRunData.resetAccumulators(
                v_liveData.activeEnergyCarriers,
                v_liveData.activeConsumptionEnergyCarriers,
                // f_initializeAccumulators();
                v_liveData.activeProductionEnergyCarriers
        );
        // Others
        // acc_totalDLRfactor_f.reset();
    }

    public void f_runTimestep() {
        if (p_timeVariables.getAnyLogicTime_h() != 0.0
                && p_timeVariables.getAnyLogicTime_h() % (p_timeParameters.getRunEndTime_h() - p_timeParameters.getRunStartTime_h()) == 0.0) {
            f_loopSimulation();
        }
        // The very first step is to update time variables
        p_timeVariables.updateTimeVariables(v_timeStepsElapsed, p_timeParameters);
        // Update tijdreeksen in leesbare variabelen
        f_updateTimeseries();
        // Operate assets on each gridConnection
        f_calculateGridConnectionFlows();
        // Calculate grid node flows
        f_calculateGridnodeFlows();
        // Financial accounting of energy flows
        f_calculateActorFlows();
        // Update elektriciteitsprijzen
        f_updatePricesForNextTimestep();
        // Update live data
        f_updateLiveData();

        v_timeStepsElapsed++;
    }

    private void f_buildGridNodeTree() {
        // Initialize top level grid values
        double topLevelElectricGridCapacity_kW = 0;
        boolean topLevelGridCapacitiesKnown = true;
        // First make all links between GridNodes
        for (GridNode GN : pop_gridNodes) {
            GN.f_connectToParentNode();
        }
        // First clear lists (needed after deserialisation)
        c_gridNodeExecutionList.clear();
        c_gridNodeExecutionListReverse.clear();
        // Then build execution order list
        for (GridNode GN : pop_gridNodes) {
            GridNode parentNode = findFirst(
                    // Works as long as p_gridNodeID is not null.
                    pop_gridNodes,
                    p -> p.p_gridNodeID
                        // Works as long as p_gridNodeID is not null.
                        .equals(GN.p_parentNodeID)
            );
            // p_parentNodeID can be null no problemo.
            // if (GN.p_parentNodeID == null) {
            if (parentNode == null) {
                f_gridNodeRecursiveAdd(GN);
                if (GN.p_energyCarrier == OL_EnergyCarriers.ELECTRICITY) {
                    topLevelElectricGridCapacity_kW += GN.p_capacity_kW;
                    if (!GN.p_realCapacityAvailable) {
                        topLevelGridCapacitiesKnown = false;
                    }
                }
            } else {
                if (GN.p_gridNodeID.equals(parentNode.p_parentNodeID)) {
                    traceln(
                            "Throwing exception because of circular dependency between gridNodes! GridNode %s and parentNode %s",
                            GN.p_gridNodeID,
                            parentNode.p_gridNodeID
                    );
                    throw new RuntimeException("Exception: circular GridNode dependency, only tree-topology supported");
                }
            }
        }
        c_gridNodeExecutionListReverse = c_gridNodeExecutionList;
        Collections.reverse(c_gridNodeExecutionList);
        // Set cumulative toplevel grid values as energyModel values
        v_liveConnectionMetaData.setCapacities_kW(
                topLevelElectricGridCapacity_kW,
                topLevelElectricGridCapacity_kW,
                topLevelElectricGridCapacity_kW
        );
        v_liveConnectionMetaData.setCapacitiesKnown(
                topLevelGridCapacitiesKnown,
                topLevelGridCapacitiesKnown,
                topLevelGridCapacitiesKnown
        );
        // traceln("Grid Node execution list: %s", c_gridNodeExecutionList );
    }

    public void f_gridNodeRecursiveAdd(GridNode GN) {
        c_gridNodeExecutionList.add(GN);
        for (GridNode GNchild : GN.f_getConnectedGridNodes()) {
            f_gridNodeRecursiveAdd(GNchild);
        }
    }

    public ArrayList<GridConnection> f_getActiveGridConnections() {
        ArrayList<GridConnection> copyOfGridConnectionList = new ArrayList<>(c_gridConnections);
        copyOfGridConnectionList.removeAll(Arrays.asList(
                // Remove all default gridconnections (no flex control, only used
                pop_gridConnections
        ));
        // for gridnode profile)
        return copyOfGridConnectionList;
    }

    public void f_initializeEngine() {
        // What if this function is accidently called twice? Need to start with a clean sheet?
        if (b_isInitialized) {
            throw new RuntimeException("Error: Engine was initalized a second time.");
        }
        /*
    Date startDate = date();
    p_year = startDate.getYear() + 1900;

    LocalDate localDate = LocalDate.of(p_year, 1, 1);
    v_dayOfWeek1jan = DayOfWeek.from(localDate).getValue();
    p_startOfWinterWeek_h = roundToInt(24 * (p_winterWeekNumber * 7 + (8-v_dayOfWeek1jan)%7)); // Week 49 is winterweek.
    p_startOfSummerWeek_h = roundToInt(24 * (p_summerWeekNumber * 7 + (8-v_dayOfWeek1jan)%7)); // Week 18 is summerweek.

    int monthIdx = 0;
    while ( t_h > hourOfYearPerMonth[monthIdx] ) {
    	monthIdx++;
    	if (monthIdx==hourOfYearPerMonth.length){
    		break;
    	}
    }

    int dayOfMonth = 1+(int)((t_h - hourOfYearPerMonth[monthIdx])/24.0);
    traceln("Day of month start: %s", dayOfMonth);
    traceln("Month of year start: %s", monthIdx);
    startDate.setMonth(monthIdx);
    startDate.setDate(dayOfMonth);
    startDate.setHours(0);
    startDate.setMinutes(0);
    traceln("Startdate: %s", startDate);
    //startDate.set
    getEngine().setStartDate(startDate);
    */
        // traceln("Day of the week on january 1st %s: %s, int value: %s", p_year,
        // DayOfWeek.from(localDate).name(), v_dayOfWeek1jan);
        // Initialize all agents in the correct order, creating all connections. What about setting
        // initial values? And how about repeated simulations?
        f_buildGridNodeTree();
        c_gridConnections.forEach(GC -> GC.f_initialize(p_timeParameters, p_timeVariables));
        // Only relevant for deserialisation:
        c_pausedGridConnections.forEach(GC -> GC.f_initialize(p_timeParameters, p_timeVariables));

        pop_connectionOwners.forEach(CO -> CO.f_initialize());
        pop_energyCoops.forEach(EC -> EC.f_initialize(
                // Not yet robust when there is no supplier initialized!
                p_timeParameters
        ));
        // Initializing Live Data Class
        v_liveAssetsMetaData.updateActiveAssetData(c_gridConnections);
        for (GridConnection GC : c_gridConnections) {
            v_liveData.activeEnergyCarriers.addAll(GC.v_liveData.activeEnergyCarriers);
            v_liveData.activeConsumptionEnergyCarriers.addAll(GC.v_liveData.activeConsumptionEnergyCarriers);
            v_liveData.activeProductionEnergyCarriers.addAll(GC.v_liveData.activeProductionEnergyCarriers);
        }
        // Loop over populations to check v_ispaused
        f_initializePause();

        for (GridNode GN : c_gridNodeExecutionList) {
            GN.f_initializeGridnode();
        }

        v_liveData.connectionMetaData.setContractedDeliveryCapacityKnown(false);
        v_liveData.connectionMetaData.setContractedFeedinCapacityKnown(false);
        v_liveData.connectionMetaData.setPhysicalCapacityKnown(false);

        f_initializeForecasts();

        f_initializeLiveDataSets();
        // f_initializeAccumulators();
        // Use parallelisation?
        if (c_gridConnections.size() > 100) {
            b_parallelizeGridConnections = true;
        }
        if (pop_connectionOwners.size() > 500 && b_parallelizeGridConnections) {
            b_parallelizeConnectionOwners = true;
        }

        b_isInitialized = true;
    }

    public ArrayList<ConnectionOwner> f_getConnectionOwners() {
        return c_connectionOwners;
    }

    public double f_getTopLevelGridCapacity_kW() {
        return v_liveConnectionMetaData.getPhysicalCapacity_kW();
    }

    public ArrayList<J_EA> f_getEnergyAssets() {
        return c_energyAssets;
    }

    /**
     * f_ensureVehicleCollectionsInitialized — builds {@link #c_orderedVehicles} + {@link
     * #c_additionalVehicles} ONCE. SINCE 2026-07-14 the primary path is EAGER, driven by {@code
     * loader.InterfaceStartup} in the SOURCE order of f_initialAssetOrdering (Zero_Interface
     * Functions.java:550-563): f_initialElectricVehiclesOrder (:552) runs BEFORE the parking-cars
     * removal (:558) — so c_orderedVehicles keeps stale references to the removed petrol cars,
     * exactly like AnyLogic — and f_initializeAdditionalVehicles (:559) runs AFTER it. (The earlier
     * lazy-equivalence claim — "first scenario apply sees the same model state" — was true before the
     * removal loop was ported and is RETRACTED for RESIDENTIAL; the lazy wrapper below remains only
     * as an idempotent safety net for callers that run before/without InterfaceStartup.) Idempotent
     * (guard flag).
     */
    public void f_ensureVehicleCollectionsInitialized() {
        if (c_vehicleCollectionsInitialized) {
            return;
        }
        f_ensureAvgcVehicleBridges();
        f_initialElectricVehiclesOrder();
        f_initializeAdditionalVehicles();
        c_vehicleCollectionsInitialized = true;
    }

    private void f_ensureAvgcVehicleBridges() {
        // PORT-GAP BRIDGE (avgc EV van/truck defaults) — belongs in Loader's f_setAVGC_data
        // reconstruction
        // (next to the CAR block at Loader.java:460-462), but that file is owned/frozen for
        // this milestone,
        // so it is bridged here (an ALLOWED file) at first scenario apply. The loader only hardcoded
        // the CAR EV
        // params (Milestone A never created EV vans/trucks); creating an EV van/truck in a Future
        // scenario reads
        // p_avgEV*Van/Truck* which were Java-default 0.0 -> J_EAEV rejects a 0-capacity vehicle. Values
        // are the exact
        // AVGC_data/Variables.xml defaults (Van 11 kW / 200 kWh / 0.269 kWh/km; Truck 200 kW / 500 kWh
        // / 1.3 kWh/km).
        // Guarded on ==0 so it is inert once the loader owner adds them. Runs POST-load / only on BP
        // scenario apply,
        // so it cannot change the byte-identical Huidige baseline (Huidige creates no EV vans/trucks)
        // and is never
        // reached by the residential path. TODO(owner): move these six assignments into Loader.
        if (avgc_data.p_avgEVMaxChargePowerVan_kW == 0) {
            avgc_data.p_avgEVMaxChargePowerVan_kW = 11.0;
        }
        if (avgc_data.p_avgEVStorageVan_kWh == 0) {
            avgc_data.p_avgEVStorageVan_kWh = 200.0;
        }
        if (avgc_data.p_avgEVEnergyConsumptionVan_kWhpkm == 0) {
            avgc_data.p_avgEVEnergyConsumptionVan_kWhpkm = 0.269;
        }
        if (avgc_data.p_avgEVMaxChargePowerTruck_kW == 0) {
            avgc_data.p_avgEVMaxChargePowerTruck_kW = 200.0;
        }
        if (avgc_data.p_avgEVStorageTruck_kWh == 0) {
            avgc_data.p_avgEVStorageTruck_kWh = 500.0;
        }
        if (avgc_data.p_avgEVEnergyConsumptionTruck_kWhpkm == 0) {
            avgc_data.p_avgEVEnergyConsumptionTruck_kWhpkm = 1.3;
        }
        // PORT-GAP BRIDGE (avgc HYDROGEN vehicle-consumption defaults) - Milestone C twin of the EV
        // bridge above.
        // The Waterstof truck loop (LUX_Demo_Bedrijventerrein.alp:1418-1438) converts planned EV trucks
        // to H2, which
        // calls f_createVehicle for a HYDROGEN TRUCK -> reads
        // avgc_data.p_avgHydrogenConsumptionTruck_kWhpkm.
        // Loader.f_setAVGC_data never set the three hydrogen-consumption fields (no H2 vehicle
        // was created in
        // Milestones A/B) -> Java-default 0.0. Unlike J_EAEV (which rejects a 0-capacity vehicle),
        // J_EAFuelVehicle
        // does NOT reject a 0-consumption vehicle, so a 0 here would SILENTLY produce zero hydrogen
        // mobility energy
        // (progressTrip = dist*scaling*0) - not faithful. Values are the exact AVGC_data/Variables.xml
        // defaults
        // (Car 0.29, Van 0.47, Truck 2.22 kWh/km). Only TRUCK is exercised by the current fixture
        // (planned H2 cars/
        // vans stay 0); Car/Van are bridged for the same robustness/faithfulness as the EV van/truck
        // block. Guarded
        // on ==0 so it is inert once the loader owner adds them; runs POST-load / only on BP scenario
        // apply, so it
        // cannot change the byte-identical Huidige baseline (Huidige creates no H2 vehicle) and is
        // never reached by
        // the residential path. TODO(owner): move these three assignments into
        // Loader.f_setAVGC_data.
        if (avgc_data.p_avgHydrogenConsumptionCar_kWhpkm == 0) {
            avgc_data.p_avgHydrogenConsumptionCar_kWhpkm = 0.29;
        }
        if (avgc_data.p_avgHydrogenConsumptionVan_kWhpkm == 0) {
            avgc_data.p_avgHydrogenConsumptionVan_kWhpkm = 0.47;
        }
        if (avgc_data.p_avgHydrogenConsumptionTruck_kWhpkm == 0) {
            avgc_data.p_avgHydrogenConsumptionTruck_kWhpkm = 2.22;
        }
    }

    /**
     * Eager split of {@link #f_ensureVehicleCollectionsInitialized} in SOURCE order, for
     * loader.InterfaceStartup: part 1 (f_initialElectricVehiclesOrder + the avgc bridges) runs BEFORE
     * the parking-cars removal.
     */
    public void f_initialVehicleOrdering_preRemoval() {
        if (c_vehicleCollectionsInitialized) {
            return;
        }
        f_ensureAvgcVehicleBridges();
        f_initialElectricVehiclesOrder();
    }

    /**
     * Part 2: f_initializeAdditionalVehicles (source :559) runs AFTER the removal; seals the guard
     * flag.
     */
    public void f_initialVehicleOrdering_postRemoval() {
        if (c_vehicleCollectionsInitialized) {
            return;
        }
        f_initializeAdditionalVehicles();
        c_vehicleCollectionsInitialized = true;
    }

    /**
     * f_initialElectricVehiclesOrder (Zero_Interface Functions.java:503-524) — VERBATIM. Orders the
     * vehicle energy assets for the slider setters: all fuel (petroleum/hydrogen) vehicles FIRST (in
     * energy-asset order), then every EV NOT owned by a company (GCUtility) appended — company EVs
     * are DELIBERATELY excluded ("Companies can not get lower EV then current situation").
     * Public-charger-owned vehicles are excluded entirely.
     */
    private void f_initialElectricVehiclesOrder() {
        // First we make a copy of all the vehicle energy assets
        List<J_EA> EAs =
                new ArrayList<>(findAll(f_getEnergyAssets(), ea -> !(ea.getOwner() instanceof GCPublicCharger)));
        EAs = EAs
            .stream()
            .filter(ea -> ea instanceof I_Vehicle)
            .collect(Collectors.toList());
        // Find all the EVs at the start of the simulation
        ArrayList<J_EA> otherEAs =
                EAs
            .stream()
            .filter(ea -> !(ea instanceof J_EAEV))
            .collect(Collectors.toCollection(ArrayList::new));
        // We make sure that the EVs at the start of the simulation are the last in the list
        for (J_EA vehicle : EAs) {
            if (vehicle instanceof J_EAEV && !(vehicle.getOwner() instanceof GCUtility)) {
                // Companies can not get lower EV then current situation
                otherEAs.add((J_EAEV) vehicle);
            }
        }
        ArrayList<I_Vehicle> orderedVehicleList = new ArrayList<>();
        for (J_EA vehicle : otherEAs) {
            orderedVehicleList.add((I_Vehicle) vehicle);
        }
        c_orderedVehicles = orderedVehicleList;
    }

    /**
     * f_initializeAdditionalVehicles (Zero_Interface Functions.java:3044-3049) — VERBATIM. One empty
     * additional- vehicle list per company GC, keyed by {@code p_uid}.
     */
    private void f_initializeAdditionalVehicles() {
        for (GridConnection GC : UtilityConnections) {
            c_additionalVehicles.put(GC.p_uid, new ArrayList<I_Vehicle>());
        }
    }

    public List<GridNode> f_getNonRootGridNodes() {
        var topGridNodes = new ArrayList<GridNode>();

        for (var gridNode : this.pop_gridNodes) {
            if (gridNode.p_parentNodeID != null) {
                topGridNodes.add(gridNode);
            }
        }

        return Collections.unmodifiableList(topGridNodes);
    }

    void f_initializePause() {
        for (GridConnection GC : UtilityConnections) {
            if (!GC.v_isActive) {
                GC.f_setActive(false, p_timeParameters, p_timeVariables);
            }
        }
        for (GridConnection GC : EnergyProductionSites) {
            if (!GC.v_isActive) {
                GC.f_setActive(false, p_timeParameters, p_timeVariables);
            }
        }
        for (GridConnection GC : EnergyConversionSites) {
            if (!GC.v_isActive) {
                GC.f_setActive(false, p_timeParameters, p_timeVariables);
            }
        }
        for (GridConnection GC : GridBatteries) {
            if (!GC.v_isActive) {
                GC.f_setActive(false, p_timeParameters, p_timeVariables);
            }
        }
        for (GridConnection GC : PublicChargers) {
            if (!GC.v_isActive) {
                GC.f_setActive(false, p_timeParameters, p_timeVariables);
            }
        }
    }

    public void f_addProfile(J_ProfilePointer profile) {
        c_profiles.add(profile);
    }

    public ArrayList<GridConnection> f_getPausedGridConnections() {
        return c_pausedGridConnections;
    }

    public J_ProfilePointer f_findProfile(String assetName) {
        J_ProfilePointer profilePointer = findFirst(c_profiles, p -> p.getName().equals(assetName));
        // traceln("J_EAConsumption with name %s found profile asset: %s", assetName, profilePointer);
        if (profilePointer == null) {
            traceln("No profilePointer with name %s found", assetName);
            throw new RuntimeException(String.format("Consumption or production asset without valid profile!"));
        }
        return profilePointer;
    }

    void f_updateLiveData() {
        // Current timestep
        double currentTime_h = p_timeVariables.getAnyLogicTime_h();

        v_liveData.addTimeStep(
                currentTime_h,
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

    void f_initializeLiveDataSets() {
        v_liveData.dsm_liveDemand_kW.createEmptyDataSets(
                v_liveData.activeEnergyCarriers,
                roundToInt(168 / p_timeParameters.getTimeStep_h())
        );
        v_liveData.dsm_liveSupply_kW.createEmptyDataSets(
                v_liveData.activeEnergyCarriers,
                roundToInt(168 / p_timeParameters.getTimeStep_h())
        );
        v_liveData.dsm_liveAssetFlows_kW.createEmptyDataSets(
                v_liveData.assetsMetaData.activeAssetFlows,
                roundToInt(168 / p_timeParameters.getTimeStep_h())
        );
    }

    /**
     * f_createGridConnectionDuringRuntime (zero_engine EnergyModel/Code/Functions.java:1270) - the ONE way a
     * GridConnection comes into being after the model is loaded. Everything else in this engine toggles
     * connections the loader already built ({@code f_setActive}); this genuinely instantiates one.
     *
     * <p>Its only callers are the custom-GC flows of the remake's {@code tabElectricity} - the user drawing a
     * solar park, wind park or neighbourhood battery onto the map - which is why it sat unported until issue
     * #156. Ported verbatim: dispatch to the population that belongs to {@code gcClassType}, set the four ids,
     * zero the capacities and mark all three UNKNOWN (the caller sets the real ones straight after), then
     * initialize.
     *
     * <p>TWO THINGS THE SOURCE GETS FOR FREE and this port has to say out loud:
     * <ul>
     *   <li>{@code energyModel} + {@code onCreate()} - AnyLogic's {@code add_*} wires the agent to its owner
     *       and fires {@code onCreate} itself. Here the loader's own builders do it by hand
     *       ({@link energy.lux.loader.gridconnectionbuilders.SolarParkBuilder}), and so does this. Without it
     *       {@code f_initialize} dereferences a null {@code energyModel}.</li>
     *   <li>{@code f_initialize} adds this connection's production capacity to its parent node's
     *       {@code v_totalInstalledPVPower_kW}. The source initializes BEFORE the caller creates the energy
     *       asset, so that sum is 0 here and the node total never sees it. Kept: moving the call would change
     *       grid-node numbers that nothing else in the port disagrees about.</li>
     * </ul>
     *
     * @param gcClassType          which GridConnection subtype to create; must be one of the eight populations
     * @param id                   {@code p_gridConnectionID}
     * @param ownerID              {@code p_ownerID}; {@code f_connectToParents} resolves it against
     *                             {@code pop_connectionOwners} and leaves {@code p_owner} null when none matches
     * @param parentNodeElectricID the transformer to hang off
     * @param parentNodeHeatID     heat-side parent, or null
     */
    public GridConnection f_createGridConnectionDuringRuntime(
            Class<? extends GridConnection> gcClassType,
            String id,
            String ownerID,
            String parentNodeElectricID,
            String parentNodeHeatID
    ) {
        GridConnection gc;
        if (gcClassType == GCDistrictHeating.class) {
            gc = add_DistrictHeatingSystems();
        } else if (gcClassType == GCEnergyConversion.class) {
            gc = add_EnergyConversionSites();
        } else if (gcClassType == GCEnergyProduction.class) {
            gc = add_EnergyProductionSites();
        } else if (gcClassType == GCGridBattery.class) {
            gc = add_GridBatteries();
        } else if (gcClassType == GCHouse.class) {
            gc = add_Houses();
        } else if (gcClassType == GCNeighborhood.class) {
            gc = add_Neighborhoods();
        } else if (gcClassType == GCPublicCharger.class) {
            gc = add_PublicChargers();
        } else if (gcClassType == GCUtility.class) {
            gc = add_UtilityConnections();
        } else {
            throw new RuntimeException("gcClassType needs to be a child of the abstract GridConnection");
        }

        gc.energyModel = this;
        gc.onCreate();

        gc.p_gridConnectionID = id;
        gc.p_ownerID = ownerID;

        gc.p_parentNodeElectricID = parentNodeElectricID;
        gc.p_parentNodeHeatID = parentNodeHeatID;

        gc.v_liveConnectionMetaData.setCapacities_kW(0, 0, 0);
        gc.v_liveConnectionMetaData.setCapacitiesKnown(false, false, false);

        gc.f_initialize(p_timeParameters, p_timeVariables);

        return gc;
    }

    public EnergyCoop f_addEnergyCoop(ArrayList<GridConnection> gcList, J_TimeParameters timeParameters) {
        // Add energyCoop
        EnergyCoop energyCoop = add_pop_energyCoops();
        energyCoop.p_actorID = "Custom Coop for filtered GC list";
        // Connect GCs, connectionOwners and energyCoop and gather data
        /*for(GridConnection gc : gcList) {
    	if(gc.p_owner == null) {
    		throw new RuntimeException("Can't add gridConnection without a connectionOwner to EnergyCoop!");
    	} else {
    		gc.p_owner.p_actorGroup = "member";
    		gc.p_owner.p_coopParent = energyCoop;
    		gc.p_owner.f_initialize();
    	}
    }*/
        // Initialisation, collecting data and calculating KPIs.
        energyCoop.f_initializeCustomCoop(gcList, timeParameters);
        // Adding this coop to the list of coops in the GC
        gcList.forEach(gc -> gc.c_parentCoops.add(energyCoop));
        // Return energyCoop to caller
        return energyCoop;
    }

    public void f_removeEnergyCoop(
            EnergyCoop energyCoop,
            J_TimeParameters timeParameters,
            J_TimeVariables timeVariables
    ) {
        // Connect GCs, connectionOwners and energyCoop and gather data
        for (Agent CO : energyCoop.c_coopCustomers) {
            if (CO instanceof ConnectionOwner) {
                ((ConnectionOwner) CO).p_coopParent = null;
                ((ConnectionOwner) CO).f_initialize();
            }
        }

        for (Agent CO : energyCoop.c_coopMembers) {
            if (CO instanceof ConnectionOwner) {
                ((ConnectionOwner) CO).p_coopParent = null;
                ((ConnectionOwner) CO).f_initialize();
            }
        }
        // Removing this coop from the list of coops in the GC
        for (GridConnection GC : energyCoop.f_getAllChildMemberGridConnections()) {
            GC.c_parentCoops.remove(energyCoop);
            if (GC instanceof GCGridBattery
                    && GC.f_getBatteryManagement() instanceof J_BatteryManagementPeakShaving
                    && ((J_BatteryManagementPeakShaving) GC.f_getBatteryManagement()).getTargetType() == OL_ResultScope.ENERGYCOOP) {
                ((J_BatteryManagementPeakShaving) GC.f_getBatteryManagement()).setTarget(null);
                ((J_BatteryManagementPeakShaving) GC.f_getBatteryManagement()).setTargetType(OL_ResultScope.ENERGYCOOP);
                GC.f_setActive(false, timeParameters, timeVariables);
            }
        }
        // Remove energyCoop from pop_energyCoops.
        remove_pop_energyCoops(energyCoop);
    }

    public void f_updateActiveAssetsMetaData() {
        // Update main area
        v_liveAssetsMetaData.updateActiveAssetData(f_getAllGridConnections());
        // Update coop
        if (pop_energyCoops.size() > 0) {
            pop_energyCoops.get(pop_energyCoops.size() - 1).v_liveAssetsMetaData.updateActiveAssetData(pop_energyCoops
                .get(pop_energyCoops.size() - 1)
                .f_getAllChildMemberGridConnections()
            );
        }
        // Update grid connection active asset data
        for (GridConnection GC : f_getAllGridConnections()) {
            GC.v_liveAssetsMetaData.updateActiveAssetData(new ArrayList<>(List.of(GC)));
        }
    }

    void f_updateAmbientDependentAssets() {
        // Update environmental conditions for relevant energy assets
        for (J_EA e : c_ambientDependentAssets) {
            if (e instanceof J_EAStorageHeat) {
                // includes J_EABuilding
                switch (((J_EAStorageHeat) e).getAmbientTempType()) {
                    case FIXED:
                        // Do nothing, use preset ambient temp
                        break;
                    case AMBIENT_AIR:
                        ((J_EAStorageHeat) e).updateAmbientTemperature(pp_ambientTemperature_degC.getCurrentValue());
                        break;
                    case BUILDING:
                        throw new RuntimeException(
                                "AmbientTempType 'BUILDING' is not supported yet for J_EAStorageHeat!"
                        );
                    /*
          GridConnection parentGC = (GridConnection)e.getParentAgent();
          if(parentGC.p_BuildingThermalAsset == null){
          	new RuntimeException("GC has heat storage with AmbientTempType 'Building', with no J_EABuilding present");
          }
          else{
          	((J_EAStorageHeat)e).updateAmbientTemperature(parentGC.p_BuildingThermalAsset.getCurrentTemperature());
          }
          */
                    case HEAT_GRID:
                        // Do Nothing, keep fixed temp for now
                        // throw new RuntimeException("AmbientTempType 'HEAT_GRID' is not supported yet for
                        // J_EAStorageHeat!");
                        break;
                    case HEAT_STORAGE:
                        throw new RuntimeException(
                                "AmbientTempType 'HEAT_STORAGE' is not supported yet for J_EAStorageHeat!"
                        );
                }
            }
            if (e instanceof J_EAConversionHeatPump hp) {
                switch (((J_EAConversionHeatPump) e).getAmbientTempType()) {
                    case FIXED:
                        // Do nothing, use preset ambient temp
                        break;
                    case AMBIENT_AIR:
                        ((J_EAConversionHeatPump) e).updateAmbientTemperature(pp_ambientTemperature_degC.getCurrentValue()
                        );
                        break;
                    case BUILDING:
                        throw new RuntimeException(
                                "AmbientTempType 'BUILDING' is not supported yet for J_EAConversionHeatPump!"
                        );
                    /*
          GridConnection parentGC = (GridConnection)e.getParentAgent();
          if(parentGC.p_BuildingThermalAsset == null){
          	new RuntimeException("GC has heatpump with AmbientTempType 'Building', with no J_EABuilding present");
          }
          else{
          	((J_EAConversionHeatPump)e).updateAmbientTemperature(parentGC.p_BuildingThermalAsset.getCurrentTemperature());
          }
          */
                    case HEAT_GRID:
                        // Do Nothing, keep fixed temp for now
                        // throw new RuntimeException("AmbientTempType 'HEAT_GRID' is not supported yet for
                        // J_EAConversionHeatPump!");
                        break;
                    case HEAT_STORAGE:
                        throw new RuntimeException(
                                "AmbientTempType 'HEAT_STORAGE' is not supported yet for J_EAConversionHeatPump!"
                        );
                }
            }
            if (e instanceof J_EABuilding) {
                // traceln("v_currentSolarPowerNormalized_r: %s", v_currentSolarPowerNormalized_r);
                ((J_EABuilding) e).updateSolarRadiation(pp_PVProduction35DegSouth_fr.getCurrentValue() * 1000);
            }
        }
    }

    void f_performEnergyBalanceCheck() {
        // Get battery energy use for balance check
        f_sumBatteryUse();
        // *** Total energy balance ***
        double deltaThermalEnergySinceStart_MWh = 0;
        double totalAmbientHeating_MWh = 0;
        double totalEnergyCurtailed_MWh = 0;
        double totalEnergyProduced_MWh = 0;
        double totalEnergyUsed_MWh = 0;
        double totalEnergyChargedOutsideModel_MWh = 0;
        double totalHeatProduced_MWh = 0;
        for (J_EA e : c_energyAssets) {
            if (e.ownerIsActive()) {
                double EnergyUsed_kWh = e.getEnergyUsed_kWh();
                if (EnergyUsed_kWh > 0) {
                    if (e instanceof J_EAConversionGasCHP) {
                        totalEnergyUsed_MWh += EnergyUsed_kWh / 1000;
                        // electricityProduced_kWh = ((J_EAConversionGasCHP)e).getElectricityProduced_kWh();
                        // electricityProduced_MWh += electricityProduced_kWh/1000;
                    } else {
                        totalEnergyUsed_MWh += EnergyUsed_kWh / 1000;
                    }
                } else {
                    totalEnergyProduced_MWh -= EnergyUsed_kWh / 1000;
                    if (e instanceof J_EABuilding) {
                        traceln("Building has produced more energy than it has used?? Is lossfactor too low?");
                        traceln("Lossfactor: %s", ((J_EABuilding) e).getLossFactor_WpK());
                    }
                }
                if (e instanceof J_EAStorageHeat) {
                    // includes J_EABuilding
                    totalAmbientHeating_MWh += ((J_EAStorageHeat) e).getAmbientEnergyAbsorbed_kWh() / 1000;
                    totalHeatProduced_MWh += ((J_EAStorageHeat) e).getAmbientEnergyAbsorbed_kWh() / 1000;
                    totalEnergyProduced_MWh += ((J_EAStorageHeat) e).getAmbientEnergyAbsorbed_kWh() / 1000;
                    deltaThermalEnergySinceStart_MWh += (((J_EAStorageHeat) e).getRemainingHeatStorageHeat_kWh() - ((J_EAStorageHeat) e)
                        .getStartingHeatStorageHeat_kWh()) / 1000;
                }
                if (e instanceof J_EAEV) {
                    totalEnergyChargedOutsideModel_MWh += ((J_EAEV) e).getEnergyChargedOutsideModelArea_kWh() / 1000;
                }
                if (e instanceof J_EAConversionHeatPump) {
                    totalHeatProduced_MWh -= EnergyUsed_kWh / 1000;
                }
            }
        }
        // (field, not local — see decl above)
        v_totalDeltaStoredEnergy_MWh = v_batteryStoredEnergyDeltaSinceStart_MWh
                + deltaThermalEnergySinceStart_MWh // Positive number means more energy stored at the
        ;
        // end of the simulation.
        // Total selfconsumption, selfsufficiency
        v_totalEnergySelfConsumed_MWh = v_totalEnergyConsumed_MWh - (v_totalEnergyImport_MWh
                + max(
                // Putting positive delta-stored energy here
        0,
                -v_totalDeltaStoredEnergy_MWh));
        // assumes this energy was imported as opposed
        // to self-produced. Putting negative
        // delta-stored energy here assumes this energy
        // was self-consumed, as opposed to exported.
        // v_totalSelfConsumedEnergy_MWh = totalEnergyUsed_MWh - (v_totalImportedEnergy_MWh +
        // max(0,-v_totalDeltaStoredEnergy_MWh)); // Putting positive delta-stored energy here assumes
        // this energy was imported as opposed to self-produced. Putting negative delta-stored energy
        // here assumes this energy was self-consumed, as opposed to exported.
        // Export and production-based selfconsumption
        if (v_totalEnergyProduced_MWh > 0) {
            v_modelSelfConsumption_fr = v_totalEnergySelfConsumed_MWh / v_totalEnergyProduced_MWh;
        }
        traceln("");
        traceln("Total energy absorbed from environment by buildings: %s MWh", totalAmbientHeating_MWh);
        traceln("Delta thermal stored energy since start: %s MWh", deltaThermalEnergySinceStart_MWh);
        traceln(
                "Total energy from vehicles charging outside the model scope: %s MWh",
                totalEnergyChargedOutsideModel_MWh
        );

        traceln("Energy selfconsumption: " + v_modelSelfConsumption_fr * 100 + "%");
        double totalElectricitySelfConsumption_fr = 0;
        /*if ( v_totalElectricityProduced_MWh > 0 ){
    	totalElectricitySelfConsumption_fr = 1 - fm_totalExports_MWh.get(OL_EnergyCarriers.ELECTRICITY)/v_totalElectricityProduced_MWh;
    }*/
        // v_modelSelfSufficiency_fr = 1 - (v_totalElectricityImport_MWh +
        // max(0,v_totalMethaneImport_MWh - v_totalMethaneExport_MWh) + max(0,v_totalHydrogenImport_MWh
        // - v_totalHydrogenExport_MWh) + v_totalPetroleumFuelImport_MWh -
        // v_batteryStoredEnergyDeltaSinceStart_MWh - deltaThermalEnergySinceStart_MWh) /
        // v_totalEnergyUsed_MWh;
        // Calculation based on (total_consumption - total_import)
        v_modelSelfSufficiency_fr = v_totalEnergySelfConsumed_MWh / v_totalEnergyConsumed_MWh;
        // / total_consumption. Positive delta-stored energy is
        // contained in v_totalSelfConsumedEnergy_MWh.
        // v_modelSelfSufficiency_fr = v_totalSelfConsumedEnergy_MWh / totalEnergyUsed_MWh; //
        // Calculation based on (total_consumption - total_import) / total_consumption. Positive
        // delta-stored energy is contained in v_totalSelfConsumedEnergy_MWh.
        traceln("Energy selfsufficiency (via import calc): %s %%", v_modelSelfSufficiency_fr * 100);
        // double totalSelfSufficiency_fr_check = (v_totalEnergyProduced_MWh -
        // (v_totalElectricityExport_MWh + max(0,v_totalMethaneExport_MWh-v_totalMethaneImport_MWh) +
        // max(0,v_totalHydrogenExport_MWh-v_totalHydrogenImport_MWh)))/v_totalEnergyUsed_MWh; //
        // Calculation based on (total_production - total_export) / total_consumption
        // double totalSelfSufficiency_fr_check = v_totalSelfConsumedEnergyCheck_MWh /
        // totalEnergyUsed_MWh; // Calculation based on (total_production - total_export) /
        // total_consumption. Negative delta-stored energy is contained in
        // v_totalSelfConsumedEnergy_MWh.
        // Remaining difference due to different temps of houses start vs end?
        traceln("");
        for (OL_EnergyCarriers EC : v_liveData.activeEnergyCarriers) {
            traceln("Import " + EC.toString() + ": " + v_rapidRunData.getTotalImport_MWh(EC) + " MWh");
            traceln("Export " + EC.toString() + ": " + v_rapidRunData.getTotalExport_MWh(EC) + " MWh");
        }

        traceln("");
        traceln("__--** Checks **--__");

        traceln(
                "Check energy used from array and from energy assets: %s MWh",
                (v_totalEnergyConsumed_MWh - totalEnergyUsed_MWh)
        );
        traceln(
                "Check energy produced from array and from energy assets: %s MWh",
                (v_totalEnergyProduced_MWh - totalEnergyProduced_MWh)
        );

        double energyBalanceCheck_MWh = v_totalEnergyImport_MWh + v_totalEnergyProduced_MWh - (v_totalEnergyExport_MWh
                + v_totalEnergyConsumed_MWh
                + v_totalDeltaStoredEnergy_MWh);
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

    public void f_startAfterDeserialisation() {
        // Reconstruct the LiveData class
        /*v_liveData = new J_LiveData(this);
    v_liveData.activeEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
    v_liveData.activeProductionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);
    v_liveData.activeConsumptionEnergyCarriers = EnumSet.of(OL_EnergyCarriers.ELECTRICITY);

    //v_liveConnectionMetaData = new J_ConnectionMetaData(this);
    //v_liveAssetsMetaData = new J_AssetsMetaData(this);
    v_liveData.connectionMetaData = v_liveConnectionMetaData;
    v_liveData.assetsMetaData = v_liveAssetsMetaData;*/
        v_liveData.createNewLiveDataSets(p_timeParameters, p_timeVariables);

        fm_currentProductionFlows_kW = new J_FlowsMap();
        fm_currentConsumptionFlows_kW = new J_FlowsMap();
        fm_currentBalanceFlows_kW = new J_FlowsMap();
        fm_currentAssetFlows_kW = new J_ValueMap(OL_AssetFlowCategories.class);
        fm_heatFromEnergyCarrier_kW = new J_FlowsMap();
        fm_consumptionForHeating_kW = new J_FlowsMap();
        // Reconstruct the LiveData class in the EnergyCoops
        pop_energyCoops.forEach(ec -> ec.f_startAfterDeserialisation(p_timeParameters));
        // Reconstruct the LiveData class in the GridConnections and add EnergyCarriers
        List<GridConnection> allGridConnections = new ArrayList<>(c_gridConnections);
        allGridConnections.addAll(c_pausedGridConnections);

        allGridConnections.forEach(gc -> gc.f_startAfterDeserialisation(p_timeParameters, p_timeVariables));
        // Initialize time and date
        // v_hourOfYearStart=hourOfYearPerMonth[getMonth()] + (getDayOfMonth()-1)*24;
        v_timeStepsElapsed = 0;
        p_timeVariables.updateTimeVariables(v_timeStepsElapsed, p_timeParameters);
        /*
    Date startDate = date();
    p_year = startDate.getYear() + 1900;

    LocalDate localDate = LocalDate.of(p_year, 1, 1);
    //v_dayOfWeek1jan = DayOfWeek.from(localDate).getValue();
    p_startOfWinterWeek_h = roundToInt(24 * (p_winterWeekNumber * 7 + (8-v_dayOfWeek1jan)%7)); // Week 49 is winterweek.
    p_startOfSummerWeek_h = roundToInt(24 * (p_summerWeekNumber * 7 + (8-v_dayOfWeek1jan)%7)); // Week 18 is summerweek.

    int monthIdx = 0;
    while ( t_h > hourOfYearPerMonth[monthIdx] ) {
    	monthIdx++;
    	if (monthIdx==hourOfYearPerMonth.length){
    		break;
    	}
    }

    int dayOfMonth = 1+(int)((t_h - hourOfYearPerMonth[monthIdx])/24.0);
    traceln("Day of month start: %s", dayOfMonth);
    traceln("Month of year start: %s", monthIdx);
    startDate.setMonth(monthIdx);
    startDate.setDate(dayOfMonth);
    startDate.setHours(0);
    startDate.setMinutes(0);
    traceln("Startdate: %s", startDate);
    //startDate.set
    getEngine().setStartDate(startDate);
    */
        f_initializeForecasts();

        f_initializeLiveDataSets();

        b_isDeserialised = true;
    }

    public Pair<J_DataSetMap, J_DataSetMap> f_getPeakWeekDataSets() {
        double[] elecBalance_kW =
                v_rapidRunData.am_totalBalanceAccumulators_kW.get(OL_EnergyCarriers.ELECTRICITY).getTimeSeries_kW();
        // index with peak import
        int maxIndex = 0;
        for (int i = 1; i < elecBalance_kW.length; i++) {
            if (elecBalance_kW[i] > elecBalance_kW[maxIndex]) {
                maxIndex = i;
            }
        }
        // index with peak export
        int minIndex = 0;
        for (int i = 1; i < elecBalance_kW.length; i++) {
            if (elecBalance_kW[i] < elecBalance_kW[minIndex]) {
                minIndex = i;
            }
        }

        int startIdx = max(0, maxIndex - 7 * 48);
        int endIdx = max(startIdx + 7 * 96, maxIndex + 7 * 48);
        J_DataSetMap peakImportWeekAssetFlows = new J_DataSetMap(OL_AssetFlowCategories.class);
        for (OL_AssetFlowCategories AC : v_rapidRunData.am_assetFlowsAccumulators_kW.keySet()) {
            double[] assetFlowArray_kW = v_rapidRunData.am_assetFlowsAccumulators_kW.get(AC).getTimeSeries_kW();
            for (int i = startIdx; i < endIdx; i++) {
                peakImportWeekAssetFlows.get(AC).add(p_timeParameters.getTimeStep_h() * i, assetFlowArray_kW[i]);
            }
        }

        startIdx = max(0, minIndex - 7 * 48);
        endIdx = max(startIdx + 7 * 96, minIndex + 7 * 48);
        J_DataSetMap peakExportWeekAssetFlows = new J_DataSetMap(OL_AssetFlowCategories.class);
        for (OL_AssetFlowCategories AC : v_rapidRunData.am_assetFlowsAccumulators_kW.keySet()) {
            double[] assetFlowArray_kW = v_rapidRunData.am_assetFlowsAccumulators_kW.get(AC).getTimeSeries_kW();
            for (int i = startIdx; i < endIdx; i++) {
                peakExportWeekAssetFlows.get(AC).add(p_timeParameters.getTimeStep_h() * i, assetFlowArray_kW[i]);
            }
        }

        return new Pair<>(peakImportWeekAssetFlows, peakExportWeekAssetFlows);
    }

    public List<GridConnection> f_getGridConnectionsCollectionPointer() {
        return this.c_gridConnections;
    }

    public List<GridConnection> f_getPausedGridConnectionsCollectionPointer() {
        return this.c_pausedGridConnections;
    }

    void f_runAggregators() {
        // Function used to perform central management functions (like setpoint battery steering)
        // Run energy coop aggrator
        for (EnergyCoop EC : pop_energyCoops) {
            EC.f_operateAggregatorEnergyManagement(p_timeVariables);
        }
    }

    public Date f_getDate() {
        Date startDate = getEngine().getStartDate();
        long startDateUnixTime_ms = startDate.getTime();
        long runtime_ms = (long) (v_timeStepsElapsed * p_timeParameters.getTimeStep_h() * 60 * 60 * 1000);
        Date date = new Date();
        date.setTime(startDateUnixTime_ms + runtime_ms);
        return date;
    }

    void f_loopSimulation() {
        v_liveSimLoopCount++;
        v_timeStepsElapsed = 0;
        f_clearAllLiveDatasets();
        traceln("The simulation has been looped.");
    }

    void f_clearAllLiveDatasets() {
        // Note: We don't call createNewLiveDataSets on the LiveData, that creates new references which
        // would require the results UI to reload.
        // Energy Model
        v_liveData.resetLiveDatasets();
        // Energy Coops
        pop_energyCoops.forEach(EC -> EC.v_liveData.resetLiveDatasets());
        // GridConnections
        c_gridConnections.forEach(GC -> GC.v_liveData.resetLiveDatasets());
        c_pausedGridConnections.forEach(GC -> GC.v_liveData.resetLiveDatasets());
    }

    public ArrayList<GridConnection> f_getAllGridConnections() {
        ArrayList<GridConnection> copyOfGridConnectionList = new ArrayList<>(c_gridConnections);
        copyOfGridConnectionList.addAll(c_pausedGridConnections);
        copyOfGridConnectionList.removeAll(Arrays.asList(
                // Remove all default gridconnections (no flex control, only used
                pop_gridConnections
        ));
        // for gridnode profile)
        return copyOfGridConnectionList;
    }

    public void f_checkConfiguration() {
        c_gridConnections.forEach(gc -> gc.f_checkConfiguration());
    }

    public List<GridNode> f_getRootGridNodes() {
        var topGridNodes = new ArrayList<GridNode>();

        for (var gridNode : this.pop_gridNodes) {
            if (gridNode.p_parentNodeID == null) {
                topGridNodes.add(gridNode);
            }
        }

        return Collections.unmodifiableList(topGridNodes);
    }
}
