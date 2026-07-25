package energy.lux.loader;

import energy.lux.model.*;

import com.anylogic.engine.TextFile;
import com.anylogic.engine.Utilities;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static com.anylogic.engine.UtilitiesCollection.findAll;

import com.zenmo.zummon.companysurvey.Survey;
import com.zenmo.zummon.companysurvey.Address;
import com.zenmo.zummon.companysurvey.PandID;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

import energy.lux.model.*;
import org.apache.commons.lang3.tuple.Triple;

/**
 * PHASE 2: headless port of the Zero loader's build path (Zero_Loader.f_startUpLoader_default ->
 * f_configureEngine_default). Reads the demo dataset, builds the {@link EnergyModel} populations in
 * CREATION ORDER (== execution order, FABLE §4), and calls {@code f_initializeEngine()}. A separate call to
 * {@code energyModel.f_runRapidSimulation()} then runs the year.
 *
 * <p><b>Scope of this cut (Stage A):</b> electricity production topology — grid nodes + solar parks + wind
 * farms + the single grid operator + the model-wide reference profiles + the national energy market. Battery
 * (GB1) and electrolyser (Electrolyser1) are {@code initially_active=false} in the DB and forced inactive by
 * "Huidige situatie", so they are skipped here. Charging stations, generic companies and houses (the bulk of
 * the electricity DEMAND) are deferred to Stage B (they require the pinned-randomness manifest and the
 * heat/mobility/cooking short-circuit); each is marked with a TODO(PHASE2B). GIS / zero_Interface /
 * presentation calls are intentionally omitted — the map is client-side (FABLE §3/§11).
 *
 * <p>Lifecycle: AnyLogic auto-calls {@code onCreate()} when an agent enters a population; the ported
 * {@code add_*} helpers do not, so this loader sets the {@code energyModel} container link and calls
 * {@code onCreate()} explicitly (recon: gc-init-flex) — critically for GridConnections, whose onCreate
 * self-registers into {@code c_gridConnections} (the balance-loop order).
 */
public final class HeadlessLoader {

    public final EnergyModel energyModel = new EnergyModel();
    private final String dbBasePath;
    final ProjectConfig project;
    /** Hour of year per month (not leap year) --> Houdt dit rekening met zomer/winter tijd? */
    private static final double[] MONTH_START_HOURS_NON_LEAP =
            {0, 744, 1416, 2160, 2880, 3624, 4344, 5088, 5832, 6552, 7296, 8016, 8760};

    final Set<String> c_gridNodeIDsInScope = new LinkedHashSet<>();
    J_AVGC_data avgc_data;
    ZeroDatabase db;

    // Stage B: RemainingTotals distribution of the project company totals + the project/user value objects +
    // the injectable loader RNG (only CS1 charging draws it for BUSINESSPARK; see LoaderRandom).
    J_RemainingTotalsManager p_remainingTotals;
    private final Project_data project_data;
    final User user;
    final LoaderRandom random;

    // f_calculateProbabilitiesForAdditionalCar outputs (Zero_Loader.Variables): the per-house leftover-car
    // probabilities, precomputed once over all house buildings, then read per-house by f_addCarsToHouses.
    private double v_probabilityForAdditionalCar_privateParking;
    private double v_probabilityForAdditionalCar_publicParking;

    // f_addHeatAssetsToHouses accumulator (Zero_Loader.Variables p_totalSpaceHeatDemand_kwhpa): summed
    // space-heat demand across houses, used only for AVGC PBL-lossfactor calibration (no run/results impact).
    private double totalSpaceHeatDemand_kwhpa;

    // Honest counters for the documented input-data gaps (reported by the app entry): house cars skipped
    // (household-trips CSV absent) and charging sessions/default-EVs skipped (CHARGERPROFILES absent).
    private int houseCarSkips;
    int chargingSessionSkips;

    // f_createSurveyCompanies_Zorm counter (Zero_Loader.Variables v_numberOfSurveyCompanyGC): survey-company GCs
    // actually created (post skip-guard), decremented on NBH-access failure. 0 unless a survey fixture is loaded.
    int v_numberOfSurveyCompanyGC;

    // Track F (issue #10): the loader split into thematic classes, one per AnyLogic-era function group
    // (Zero_Loader canvas). They hold nothing but a back-reference to this loader, so construction
    // order carries no state and no randomness.
    final SetAVGCData avgcData = new SetAVGCData(this);
    final CreateChargingStations chargingStations = new CreateChargingStations(this);
    final CreateCompanies companies = new CreateCompanies(this);
    final CreateSurveyCompanies surveyCompanies = new CreateSurveyCompanies(this);

    /** Survey (ZORM) company GridConnections created (P3). 0 for Woonwijk / fixture-less BUSINESSPARK. */
    public int surveyCompanyGCCount() { return v_numberOfSurveyCompanyGC; }

    /** House car-chain builds skipped for want of the household-trips CSV (input-data gap; see f_addEnergyAssetsToHouses). */
    public int houseCarSkips() { return houseCarSkips; }
    /** Charging-session (or default-EV) builds skipped for want of the CHARGERPROFILES pool (input-data gap). */
    public int chargingSessionSkips() { return chargingSessionSkips; }

    public HeadlessLoader(String dbBasePath, ProjectConfig project) {
        this(dbBasePath, project,
                project.residential() ? Project_data.woonwijk() : Project_data.businesspark(),
                project.residential() ? User.woonwijk() : User.businesspark(),
                new LoaderRandom.Seeded());
    }

    /**
     * Parity/golden entry point: as the 2-arg ctor, but the company-electricity pool
     * ({@code total_electricity_consumption_companies_kWh_p_yr}) is taken from
     * {@code companyElectricityPoolOverride_kWh} when non-null — the value the parity harness READS from a
     * self-documenting golden's {@code inputs.projectData} block. This turns the single committed demo-fit
     * (17_023_789 kWh in {@link Project_data#businesspark()}) into a faithful data-read: a golden that records
     * its own input pool drives the headless loader with the SAME pool. {@code null} -> the committed demo
     * default (so the pre-self-documenting Huidige goldens, which carry no inputs block, stay byte-identical).
     */
    public HeadlessLoader(String dbBasePath, ProjectConfig project, Double companyElectricityPoolOverride_kWh) {
        this(dbBasePath, project,
                buildProjectData(project, companyElectricityPoolOverride_kWh),
                project.residential() ? User.woonwijk() : User.businesspark(),
                new LoaderRandom.Seeded());
    }

    /** Base {@code Project_data} for the project, with only the company-electricity pool replaced by a
     *  golden-sourced value when supplied (faithful data-read; see the 3-arg ctor). Gas/vehicle totals are
     *  untouched — they inherit the project's committed .alp defaults. */
    private static Project_data buildProjectData(ProjectConfig project, Double poolOverride_kWh) {
        Project_data base = project.residential() ? Project_data.woonwijk() : Project_data.businesspark();
        if (poolOverride_kWh == null) return base;
        return new Project_data(poolOverride_kWh,
                base.total_gas_consumption_companies_m3_p_yr(),
                base.total_cars_companies(), base.total_vans_companies(), base.total_trucks_companies());
    }

    public HeadlessLoader(String dbBasePath, ProjectConfig project, Project_data projectData, User user, LoaderRandom random) {
        this.dbBasePath = dbBasePath;
        this.project = project;
        this.project_data = projectData;
        this.user = user;
        this.random = random;
    }

    /** Mirrors f_startUpLoader_default up to (not including) the rapid run. Returns the initialized model. */
    public EnergyModel loadAndBuild() {
        // --- RNG reset per model load (2026-07-25) -------------------------------------------------------
        // The compat stub's engine RNG (com.anylogic.engine.Agent) is ONE process-wide stream that used to run
        // on across model loads, so a model built second in a JVM got different draws — and different totals —
        // than the same model built first. Measured before this line, BUSINESSPARK consumed_MWh: 47786.55129723124
        // first in a fresh JVM / 47665.876366483215 after an earlier BUSINESSPARK build / 47954.4487810076 after
        // an earlier WOONWIJK build (0.35 % from execution order alone). Resetting HERE — the single choke point
        // every model build goes through — makes every load start from the pinned seed, so load N reproduces
        // load 1 bit for bit. Proof: energy.lux.parity.RngResetOrderIndependenceTest builds BP, WW, BP in ONE
        // JVM and all three hit their anchors. The loader-side RNG (this.random, a LoaderRandom.Seeded) was
        // already fresh per loader and needs nothing.
        //
        // ROLLBACK (either one, both exact): flip Agent.RESET_RNG_PER_MODEL_LOAD to false, or comment out the
        // next line and uncomment the one below it — that IS the pre-2026-07-25 code.
        com.anylogic.engine.Agent.resetRandomStream();
        // (pre-2026-07-25: no reset — the stream continued where the previous load in this JVM left it)

        // --- model + time + generic config ---
        energyModel.onCreate();
        // Map that contains data, with key per year, and value a pair where pair.getFirst() ==
        // summertimeStartHour and pair.getSecond() == winterTimeStartHour.
        // (original comment on AVGC_data.map_yearlySummerWinterTimeStartHour; the daylight-saving correction it
        //  fed - Zero_Loader Functions.java:4552 - is not ported, the headless run takes its window straight
        //  from ProjectConfig.runStartTime_h/runEndTime_h.)
        double[] monthStartHours = (project.startYear() % 4 == 0)
                ? leapYearMonthStartHours() : MONTH_START_HOURS_NON_LEAP;
        energyModel.p_timeParameters = new J_TimeParameters(
                project.timeStep_h(), project.startYear(), monthStartHours,
                project.runStartTime_h(), project.runEndTime_h(),
                project.summerWeekNumber(), project.winterWeekNumber());
        energyModel.p_timeVariables = new J_TimeVariables();

        // avgc_data: the model-wide generic averages (f_setAVGC_data). Populated with the demand-relevant
        // subset of the AVGC_data agent params (data_Generic); see populateAvgcData().
        avgcData.populateAvgcData();

        // f_setDefaultHeatingStrategies (Functions.java:1887, right after f_setAVGC_data): populate the
        // (heatingType, hasThermalBuilding, hasHeatBuffer) -> heating-strategy-class dispatch map that
        // GridConnection.f_addHeatManagement looks up. Inert while electricity-only (no GC attaches a heat
        // asset), load-bearing the moment the heat path is un-short-circuited.
        setDefaultHeatingStrategies();

        // national energy market (single embedded agent AnyLogic auto-instantiates; wire it headless)
        energyModel.nationalEnergyMarket = new NationalEnergyMarket();
        energyModel.nationalEnergyMarket.energyModel = energyModel;

        // --- read dataset (reloadDatabase=false: db.script authoritative) ---
        db = new ZeroDatabase(dbBasePath, project);
        db.readDatabase();

        // Remaining-totals manager + project company totals (f_startUpLoader_default:1896). Must precede the
        // company creators; seeds the "Remaining model total" backup from project_data
        // (total_electricity_consumption_companies_kWh_p_yr = 1e7) when User.NBHAccessType == FULL.
        p_remainingTotals = new J_RemainingTotalsManager(avgc_data);
        p_remainingTotals.initializeModelTotals(project_data, user);

        // --- input pattern files (f_configureEngine_default:44-46: energyModel.p_*Csv = inputCSV*). The AnyLogic
        // embedded TextFile resources point at data_Generic/*.csv (a git submodule; fetched by
        // spike/tools/fetch_data_generic.ps1). Wiring p_householdTripsCsv flips vehicleMobilityAvailable() true so
        // the house car chain + engine-side EV trip trackers run (reading AlbatrossProcessedVehicleTrips.csv via
        // the real compat TextFile). textFileIfPresent() keeps the gate graceful — stays off, no crash — if the
        // data_Generic files were never fetched. ---
        java.nio.file.Path dataGeneric = java.nio.file.Path.of(dbBasePath).getParent().getParent().resolve("data_Generic");
        energyModel.p_truckTripsCsv     = textFileIfPresent(dataGeneric.resolve("inputTruckTripPatterns.csv"));
        energyModel.p_householdTripsCsv = textFileIfPresent(dataGeneric.resolve("AlbatrossProcessedVehicleTrips.csv"));
        energyModel.p_cookingPatternCsv = textFileIfPresent(dataGeneric.resolve("inputECookerPatterns.csv"));

        // --- configure engine (f_configureEngine_default order) ---
        setEngineProfiles();       // pp_* reference profiles (hourly -> 0.25h upsample)
        createEnergyActors();      // 1 GridOperator (coop/supplier null)
        createGISRegions();        // f_createGISRegions: addNBH per neighbourhood (GIS drawing stripped)
        initializeSpecificSliderGC(); // f_initializeSpecificSliderGC (order: after GISRegions, before gridNodes)
        createGridNodes();         // pop_gridNodes (must precede GCs; fills c_gridNodeIDsInScope)
        // f_createGridConnections order (Functions.java:25-39): SolarParks -> WindFarms -> Chargers ->
        // Electrolysers -> Batteries -> Companies -> Houses. Creation order == c_gridConnections order ==
        // balance-loop order, so this sequence is load-bearing for parity.
        createSolarParks();
        createWindFarms();
        chargingStations.createChargingStations();  // CS1 (active): 40 sockets, charging sessions (the only loader RNG consumer)
        createElectrolysers();     // Electrolyser1 (initially_active=false)
        createBatteries();         // GB1 (initially_active=false)
        companies.createCompanies();         // 219 GCUtility: the bulk of the electricity DEMAND (two-phase)
        createHouses();            // NO-OP for BUSINESSPARK: c_houseBuilding_data is empty (see createHouses)

        // GB1 + Electrolyser1 are initially_active=false in the DB; f_initializeEngine -> f_initializePause()
        // pauses every GC whose v_isActive is false (moves it to c_pausedGridConnections and unwinds its
        // installed totals). That is the faithful "Huidige situatie" inactive mechanism — no explicit
        // load-time f_setActive is needed (Stage A's applyHuidigeSituatieScenario hook is now removed).
        energyModel.f_initializeEngine();

        // Zero_Interface f_UIStartup asset-ordering equivalent (AFTER f_initializeEngine, like the AnyLogic
        // flow: loader -> engine init -> UI startup). Builds the ordered charger/parking collections and
        // performs the ONE physics side-effect the goldens carry: petrol cars of publiek-parkeerders mapped to
        // ACTIVE chargers are removed (Zero_Interface Functions.java:2834-2839). BP: 1 charger, 0 houses ->
        // 0 RNG draws, no removal (anchors bit-identical).
        InterfaceStartup.initialAssetOrdering(energyModel);

        db.close();
        return energyModel;
    }

    // ------------------------------------------------------------------ heating-strategy dispatch map

    /**
     * Verbatim port of Zero_Loader.f_setDefaultHeatingStrategies (Functions.java:4310-4356), called at
     * f_startUpLoader_default:1887 (after f_setAVGC_data, before f_readDatabase). Populates the
     * (heatingType, hasThermalBuilding, hasHeatBuffer) -> I_HeatingManagement-class map that
     * GridConnection.f_addHeatManagement (GridConnection:712) looks up by reflection. Return type rewritten
     * double -> void: the AnyLogic source declares {@code double} but has NO {@code return} (a VOID function;
     * the extractor's <ReturnModificator> double->void rewrite). Every triple maps to one of the 4 PORTED
     * strategies; NONE of the 5 ExcludeFromBuild building strategies are referenced (verified). CUSTOM is not
     * mapped here (routed to f_addCustomHeatingSetup upstream, which throws unless overridden).
     */
    private void setDefaultHeatingStrategies() {
        // Triples ( heatingType, hasThermalBuilding, hasHeatBuffer )
        Triple<OL_GridConnectionHeatingType, Boolean, Boolean> triple = null;

        triple = Triple.of(OL_GridConnectionHeatingType.GAS_BURNER, false, false);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );
        triple = Triple.of(OL_GridConnectionHeatingType.GAS_BURNER, true, false);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );
        triple = Triple.of(OL_GridConnectionHeatingType.GAS_BURNER, true, true);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );

        triple = Triple.of(OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP, false, false);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );
        triple = Triple.of(OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP, true, false);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementPIcontrol.class );
        triple = Triple.of(OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP, true, true);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementPIcontrol.class );

        triple = Triple.of(OL_GridConnectionHeatingType.HYBRID_HEATPUMP, false, false);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementProfileHybridHeatPump.class );
        triple = Triple.of(OL_GridConnectionHeatingType.HYBRID_HEATPUMP, true, false);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementPIcontrolHybridHeatpump.class );
        triple = Triple.of(OL_GridConnectionHeatingType.HYBRID_HEATPUMP, true, true);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementPIcontrolHybridHeatpump.class );

        triple = Triple.of(OL_GridConnectionHeatingType.DISTRICTHEAT, false, false);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );
        triple = Triple.of(OL_GridConnectionHeatingType.DISTRICTHEAT, true, false);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );
        triple = Triple.of(OL_GridConnectionHeatingType.DISTRICTHEAT, true, true);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );

        triple = Triple.of(OL_GridConnectionHeatingType.LT_DISTRICTHEAT, false, false);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );
        triple = Triple.of(OL_GridConnectionHeatingType.LT_DISTRICTHEAT, true, false);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );
        triple = Triple.of(OL_GridConnectionHeatingType.LT_DISTRICTHEAT, true, true);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );

        triple = Triple.of(OL_GridConnectionHeatingType.HYDROGENBURNER, false, false);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );
        triple = Triple.of(OL_GridConnectionHeatingType.HYDROGENBURNER, true, false);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );
        triple = Triple.of(OL_GridConnectionHeatingType.HYDROGENBURNER, true, true);
        energyModel.c_defaultHeatingStrategies.put( triple, J_HeatingManagementSimple.class );
    }

    // ------------------------------------------------------------------ profiles

    /** f_setEngineProfiles (Functions.java:3041): build the six pp_* pointers + register the demand profiles. */
    private void setEngineProfiles() {
        DefaultProfiles_data d = db.defaultProfiles_data;
        double[] args = toArr(d.arguments_hr());
        energyModel.pp_ambientTemperature_degC = createEngineProfile("ambient_temperature_degC", args, toArr(d.ambientTemperatureProfile_degC()), OL_ProfileUnits.TEMPERATURE_DEGC);
        energyModel.pp_PVProduction35DegSouth_fr = createEngineProfile("pv_production_35degsouth_fr", args, toArr(d.PVProductionProfile35DegSouth_fr()), OL_ProfileUnits.NORMALIZEDPOWER);
        energyModel.pp_PVProduction15DegEastWest_fr = createEngineProfile("pv_production_15degeastwest_fr", args, toArr(d.PVProductionProfile15DegEastWest_fr()), OL_ProfileUnits.NORMALIZEDPOWER);
        energyModel.pp_windProduction_fr = createEngineProfile("wind_production_fr", args, toArr(d.windProductionProfile_fr()), OL_ProfileUnits.NORMALIZEDPOWER);
        energyModel.pp_dayAheadElectricityPricing_eurpMWh = createEngineProfile("epex_price_eurpMWh", args, toArr(d.epexProfile_eurpMWh()), OL_ProfileUnits.PRICE_EURPMWH);
        energyModel.pp_CO2EmissionFactorElectricityImport_kgpkWh = createEngineProfile("CO2EmissionFactorElectricityImport_kgpkWh", args, toArr(d.CO2EmissionFactorElectricityImport_kgpkWh()), OL_ProfileUnits.CO2EMISSION_KGPKWH);
        // Demand reference profiles: registered by name into c_profiles (assets look them up), unused by production-only.
        createEngineProfile("default_house_electricity_demand_fr", args, toArr(d.defaultHouseElectricityDemandProfile_fr()), OL_ProfileUnits.YEARLYTOTALFRACTION);
        createEngineProfile("default_house_hot_water_demand_fr", args, toArr(d.defaultHouseHotWaterDemandProfile_fr()), OL_ProfileUnits.YEARLYTOTALFRACTION);
        createEngineProfile("default_house_cooking_demand_fr", args, toArr(d.defaultHouseCookingDemandProfile_fr()), OL_ProfileUnits.YEARLYTOTALFRACTION);
        createEngineProfile("default_office_electricity_demand_fr", args, toArr(d.defaultOfficeElectricityDemandProfile_fr()), OL_ProfileUnits.YEARLYTOTALFRACTION);
        createEngineProfile("default_building_heat_demand_fr", args, toArr(d.defaultBuildingHeatDemandProfile_fr()), OL_ProfileUnits.YEARLYTOTALFRACTION);
        // Custom engine profiles (source Functions.java:3090-3092; data from the Woonwijk-only
        // f_setCustomProfiles_data, .alp:801-811): the school's MEASURED quarter-hourly demand (kWh/quarter,
        // 35 040 rows — upsampling is identity at the 0.25 h step). The Woonwijk f_addElectricityDemandProfile
        // override routes gc.school onto this profile; sum = 132 766.5999625921 kWh == the golden bit-exactly.
        if (db.customProfileSchool_kWh != null) {
            createEngineProfile("school", toArr(db.customProfileArguments_h), toArr(db.customProfileSchool_kWh),
                    OL_ProfileUnits.KWHPQUARTERHOUR);
        }
    }

    /** f_createEngineProfile: upsample to the sim step, then register into c_profiles via f_addProfile. */
    J_ProfilePointer createEngineProfile(String id, double[] args, double[] vals, OL_ProfileUnits units) {
        J_ProfilePointer pp = ProfileUpsampler.createProfilePointer(id, args, vals, units, null, project.timeStep_h());
        energyModel.f_addProfile(pp);
        return pp;
    }

    // ------------------------------------------------------------------ actors

    /** f_createEnergyActors (Functions.java:746): one GridOperator; coop/supplier only if configured (null here). */
    private void createEnergyActors() {
        GridOperator go = energyModel.add_pop_gridOperators();
        go.energyModel = energyModel;
        go.onCreate();
        go.p_actorID = project.gridOperator().toString();
        go.p_hasCongestionPricing = project.hasCongestionPricing();
    }

    // ------------------------------------------------------------------ grid nodes

    /** f_createGridNodes (Functions.java:75): pop_gridNodes in creation order; fills c_gridNodeIDsInScope. */
    private void createGridNodes() {
        GridOperator gridOperator = findGridOperator();
        for (GridNode_data gnd : db.c_gridNode_data) {
            if (!inSubscope(gnd)) continue;
            if (!gnd.status()) continue;
            GridNode GN = energyModel.add_pop_gridNodes();
            GN.energyModel = energyModel;
            GN.p_gridNodeID = gnd.gridnode_id();
            c_gridNodeIDsInScope.add(GN.p_gridNodeID);
            GN.p_capacity_kW = gnd.capacity_kw();
            GN.p_originalCapacity_kW = GN.p_capacity_kW;
            GN.p_realCapacityAvailable = gnd.is_capacity_available();
            GN.p_description = gnd.description();
            GN.p_parentNodeID = gnd.parent_node_id();
            GN.p_ownerGridOperator = gridOperator;
            GN.p_nodeType = gnd.type();
            switch (gnd.type()) {
                case LVLV: case MVLV: case SUBMV: case MVMV: case HVMV:
                    GN.p_energyCarrier = OL_EnergyCarriers.ELECTRICITY;
                    break;
                default:
                    // "There is a gridnode in your input file with an incorrect node type" (faithful traceln)
                    break;
            }
            GN.p_latitude = gnd.latitude();
            GN.p_longitude = gnd.longitude();
            GN.setLatLon(GN.p_latitude, GN.p_longitude);   // faithful to loader Functions.java:122 (stores position for nearest-trafo)
            gridOperator.c_electricityGridNodes.add(GN);
            // GIS region / service area / gridnode profile: omitted headless (client-side / null in this dataset)
        }
    }

    // ------------------------------------------------------------------ grid connections (production)

    /** f_createSolarParks (Functions.java:251): EnergyProductionSites, dedupe by gc_id, PV asset attach. */
    private void createSolarParks() {
        List<String> existing_actors = new ArrayList<>();
        List<String> existing_solarFields = new ArrayList<>();
        for (Solarfarm_data d : solarfarmsInSubScope(db.c_solarfarm_data)) {
            if (existing_solarFields.contains(d.gc_id())) continue; // else-branch is GIS-only (omitted)
            GCEnergyProduction solarpark = energyModel.add_EnergyProductionSites();
            solarpark.energyModel = energyModel;
            solarpark.onCreate();  // registers into c_gridConnections + sets ELECTRICITY carriers
            solarpark.p_gridConnectionID = d.gc_id();
            solarpark.p_address = new J_Address(d.streetname(), d.house_number(), d.house_letter(),
                    d.house_addition(), d.postalcode(), d.city());
            solarpark.p_isSliderGC = d.isSliderGC();
            setProductionCapacities(solarpark, d.connection_capacity_kw(),
                    d.contracted_feed_in_capacity_kw(), d.contracted_delivery_capacity_kw());
            solarpark.p_ownerID = d.owner_id();
            solarpark.p_parentNodeElectricID = d.gridnode_id();
            solarpark.v_isActive = d.initially_active();
            // Node-profile guard in source is `!= INCLUDE_PV || != NET_LOAD` which is ALWAYS true (faithful):
            // PV is always attached. Orientation falls back to the AVGC default when the row's is null.
            OL_PVOrientation pvOrientation = d.orientation() != null ? d.orientation() : avgc_data.p_defaultPVOrientation;
            addPVProductionAsset(solarpark, "Solar farm", d.capacity_electric_kw(), pvOrientation);
            solarpark.p_owner = resolveOwner(d.owner_id(), existing_actors);
            existing_solarFields.add(solarpark.p_gridConnectionID);
        }
    }

    /** f_createWindFarms (Functions.java:559): EnergyProductionSites, dedupe by gc_id, wind asset attach. */
    private void createWindFarms() {
        List<String> existing_actors = new ArrayList<>();
        List<String> existing_windFarms = new ArrayList<>();
        for (Windfarm_data d : windfarmsInSubScope(db.c_windfarm_data)) {
            if (existing_windFarms.contains(d.gc_id())) continue; // extra rows for same gc_id are GIS-only
            GCEnergyProduction windfarm = energyModel.add_EnergyProductionSites();
            windfarm.energyModel = energyModel;
            windfarm.onCreate();
            windfarm.p_gridConnectionID = d.gc_id();
            windfarm.p_address = new J_Address(d.streetname(), d.house_number(), d.house_letter(),
                    d.house_addition(), d.postalcode(), d.city());
            windfarm.p_isSliderGC = d.isSliderGC();
            setProductionCapacities(windfarm, d.connection_capacity_kw(),
                    d.contracted_feed_in_capacity_kw(), d.contracted_delivery_capacity_kw());
            windfarm.p_ownerID = d.owner_id();
            windfarm.p_parentNodeElectricID = d.gridnode_id();
            windfarm.v_isActive = d.initially_active();
            addWindProductionAsset(windfarm, "Windmill onshore", d.capacity_electric_kw());
            windfarm.p_owner = resolveOwner(d.owner_id(), existing_actors);
            existing_windFarms.add(windfarm.p_gridConnectionID);
        }
    }

    /** Capacity convention shared by production/infra creators (feedin ?? physical; delivery ?? 0). */
    private void setProductionCapacities(GridConnection gc, double connectionCapacity_kW,
                                         Double contractedFeedin, Double contractedDelivery) {
        double physicalCapacity_kW = connectionCapacity_kW;
        double contractedFeedinCapacity_kW = contractedFeedin != null ? contractedFeedin : physicalCapacity_kW;
        double contractedDeliveryCapacity_kW = contractedDelivery != null ? contractedDelivery : 0;
        gc.v_liveConnectionMetaData.setCapacities_kW(contractedDeliveryCapacity_kW, contractedFeedinCapacity_kW, physicalCapacity_kW);
        gc.v_liveConnectionMetaData.setCapacitiesKnown(contractedDelivery != null, contractedFeedin != null, physicalCapacity_kW > 0);
    }

    /** Owner dedupe used by solar/wind/battery/electrolyser (create-on-first-sight by actorID). */
    private ConnectionOwner resolveOwner(String ownerId, List<String> existingActors) {
        if (!existingActors.contains(ownerId)) {
            ConnectionOwner owner = energyModel.add_pop_connectionOwners();
            owner.energyModel = energyModel;
            owner.onCreate();
            owner.p_actorID = ownerId;
            owner.b_dataSharingAgreed = true;
            existingActors.add(ownerId);
            return owner;
        }
        return energyModel.f_getConnectionOwners().stream()
                .filter(p -> p.p_actorID.equals(ownerId)).findFirst().orElse(null);
    }

    // ------------------------------------------------------------------ asset-attach helpers

    /** f_addPVProductionAsset (Functions.java:5158). The EA self-attaches via the parentGC ctor arg. */
    void addPVProductionAsset(GridConnection parentGC, String name, double installedPower_kW, OL_PVOrientation orientation) {
        new J_EAProduction(parentGC, OL_EnergyAssetType.PHOTOVOLTAIC, name, OL_EnergyCarriers.ELECTRICITY,
                installedPower_kW, energyModel.p_timeParameters, getPVTProfilePointer(orientation));
    }

    /** f_addWindProductionAsset (Functions.java:5184). */
    void addWindProductionAsset(GridConnection parentGC, String name, double installedPower_kW) {
        new J_EAProduction(parentGC, OL_EnergyAssetType.WINDMILL, name, OL_EnergyCarriers.ELECTRICITY,
                installedPower_kW, energyModel.p_timeParameters, energyModel.pp_windProduction_fr);
    }

    /**
     * f_getPVTProfilePointer (Functions.java:5167). FAITHFUL BUG: the switch has no {@code break} after
     * EASTWEST, so EASTWEST falls through and always resolves to the 35deg-South profile. Replicated.
     */
    private J_ProfilePointer getPVTProfilePointer(OL_PVOrientation orientation) {
        if (orientation == null) {
            throw new RuntimeException("Trying to get a pvt profile pointer without specifying the orientation. Not allowed!");
        }
        J_ProfilePointer profilePointer = null;
        switch (orientation) {
            case EASTWEST:
                profilePointer = energyModel.pp_PVProduction15DegEastWest_fr;
                // falls through (no break) -- AnyLogic bug, faithfully replicated
            case SOUTH:
                profilePointer = energyModel.pp_PVProduction35DegSouth_fr;
                break;
            default:
                break;
        }
        return profilePointer;
    }

    // ------------------------------------------------------------------ neighbourhoods (f_createGISRegions)

    /**
     * f_createGISRegions (Functions.java:1): headless keeps only the {@code p_remainingTotals.addNBH(NBH)}
     * energy-total bookkeeping; the GIS drawing/styling and the REGION GIS_Object creation are client-side and
     * stripped. Every NBH energy-total column is null in the demo, so these buckets never carry a company total
     * and (with no REGION objects) every company falls back to the "Remaining model total" backup. The
     * electricity distribution is GIS-invariant under these conditions (verified), so this is faithful.
     */
    private void createGISRegions() {
        for (Neighbourhood_data NBH : db.c_neighbourhood_data) {
            p_remainingTotals.addNBH(NBH);
        }
    }

    // ------------------------------------------------------------------ slider GCs (f_initializeSpecificSliderGC)

    // The default slider-GC names (zero_Interface params, kept as plain constants; the zero_Interface
    // dependency is client-side and stripped). These GCs are the interactive-slider placeholders.
    private static final String SLIDER_MAIN_SOLAR = "Main solarfarm slider";
    private static final String SLIDER_MAIN_WIND = "Main windfarm slider";
    private static final String SLIDER_MAIN_BATTERY = "Main battery slider";
    private static final String SLIDER_EHUB_SOLAR = "EnergyHub solarfarm slider";
    private static final String SLIDER_EHUB_WIND = "EnergyHub windfarm slider";
    private static final String SLIDER_EHUB_BATTERY = "EnergyHub battery slider";

    /**
     * f_initializeSpecificSliderGC (Functions.java:3000): prepends 0-capacity, initially_active=false "slider"
     * solar/wind/battery data packages (for the interactive UI sliders) to the DTO collections, so the normal
     * production/battery creators materialise them as GCs in creation order. They carry no energy (0 capacity)
     * and are paused at init (f_initializePause), so they are excluded from the serialized/golden-master
     * results — but they DO occupy c_gridConnections + c_pausedGridConnections and create owners, which is why
     * they are ported for full object-graph faithfulness (the review flagged their omission). Runs after
     * f_createGISRegions and before f_createGridNodes (Functions.java:59). The main+e-hub slider packages are
     * both added (the findFirst nulls are captured before the e-hub inserts, so the main branch still fires).
     */
    private void initializeSpecificSliderGC() {
        Solarfarm_data sliderSolarfarm_data = findFirst(db.c_solarfarm_data, sf -> sf.isSliderGC());
        Windfarm_data sliderWindfarm_data = findFirst(db.c_windfarm_data, wf -> wf.isSliderGC());
        Battery_data sliderBattery_data = findFirst(db.c_battery_data, bat -> bat.isSliderGC());

        GridNode_data topGridNode = findFirst(db.c_gridNode_data, node -> node.type() == OL_GridNodeType.HVMV);
        if (topGridNode == null) {
            throw new RuntimeException("Unable to find top GridNode of type HVMV to create slider assets.");
        }
        String topGridNodeID = topGridNode.gridnode_id();

        // e-hub dashboard slider GCs
        if (db.c_companyBuilding_data.size() > 1) {
            addSliderSolarfarm(SLIDER_EHUB_SOLAR, topGridNodeID);
            addSliderWindfarm(SLIDER_EHUB_WIND, topGridNodeID);
            addSliderBattery(SLIDER_EHUB_BATTERY, topGridNodeID);
        }
        // main slider GCs (only if none was present yet — the captured nulls above)
        if (sliderSolarfarm_data == null) addSliderSolarfarm(SLIDER_MAIN_SOLAR, topGridNodeID);
        if (sliderWindfarm_data == null) addSliderWindfarm(SLIDER_MAIN_WIND, topGridNodeID);
        if (sliderBattery_data == null) addSliderBattery(SLIDER_MAIN_BATTERY, topGridNodeID);
    }

    /** f_addSliderSolarfarm (Functions.java:2911): prepend a 0-capacity, inactive slider solarfarm package. */
    private void addSliderSolarfarm(String sliderGCID, String gridNodeID) {
        db.c_solarfarm_data.add(0, new Solarfarm_data(
                sliderGCID, "Slider solarfarm", "Slider solarfarm owner", null, null, null, null, null, null,
                gridNodeID, false, OL_PVOrientation.SOUTH, true, 0.0, 0.0, 0.0, 0.0, 0, 0, null));
    }

    /** f_addSliderWindfarm (Functions.java:2941): prepend a 0-capacity, inactive slider windfarm package. */
    private void addSliderWindfarm(String sliderGCID, String gridNodeID) {
        db.c_windfarm_data.add(0, new Windfarm_data(
                sliderGCID, "Slider windfarm", "Slider windfarm owner", null, null, null, null, null, null,
                gridNodeID, false, true, 0.0, 0.0, 0.0, 0.0, 0, 0, null));
    }

    /** f_addSliderBattery (Functions.java:2970): prepend a 0-capacity, inactive slider battery package. */
    private void addSliderBattery(String sliderGCID, String gridNodeID) {
        db.c_battery_data.add(0, new Battery_data(
                sliderGCID, "Slider battery", "Slider battery owner", null, null, null, null, null, null,
                gridNodeID, false, true, 0.0, 0.0, 0.0, 0.0, 0.0,
                OL_BatteryOperationMode.PEAK_SHAVING_PARENT_NODE, 0, 0, null));
    }

    // ------------------------------------------------------------------ electrolysers (f_createElectrolysers)

    /** f_createElectrolysers (Functions.java:465). Electrolyser1 is initially_active=false (paused at init);
     *  NO dedupe by gc_id (only owner is deduped). GIS stripped. */
    private void createElectrolysers() {
        List<String> existing_actors = new ArrayList<>();
        for (Electrolyser_data dataElectrolyser : electrolysersInSubScope(db.c_electrolyser_data)) {
            GCEnergyConversion H2Electrolyser = energyModel.add_EnergyConversionSites();
            H2Electrolyser.energyModel = energyModel;
            H2Electrolyser.onCreate();
            H2Electrolyser.p_gridConnectionID = dataElectrolyser.gc_id();
            H2Electrolyser.p_ownerID = dataElectrolyser.owner_id();
            H2Electrolyser.p_parentNodeElectricID = dataElectrolyser.gridnode_id();
            H2Electrolyser.p_address = new J_Address(dataElectrolyser.streetname(), dataElectrolyser.house_number(),
                    dataElectrolyser.house_letter(), dataElectrolyser.house_addition(),
                    dataElectrolyser.postalcode(), dataElectrolyser.city());
            double physicalCapacity_kW = dataElectrolyser.connection_capacity_kw();
            double contractedFeedinCapacity_kW = dataElectrolyser.contracted_feed_in_capacity_kw() != null ? dataElectrolyser.contracted_feed_in_capacity_kw() : physicalCapacity_kW;
            double contractedDeliveryCapacity_kW = dataElectrolyser.contracted_delivery_capacity_kw() != null ? dataElectrolyser.contracted_delivery_capacity_kw() : 0;
            H2Electrolyser.v_liveConnectionMetaData.setCapacities_kW(contractedDeliveryCapacity_kW, contractedFeedinCapacity_kW, physicalCapacity_kW);
            boolean physicalCapacityKnown = physicalCapacity_kW > 0;
            boolean contractedFeedinCapacityKnown = dataElectrolyser.contracted_feed_in_capacity_kw() != null;
            boolean contractedDeliveryCapacityKnown = dataElectrolyser.contracted_delivery_capacity_kw() != null;
            H2Electrolyser.v_liveConnectionMetaData.setCapacitiesKnown(contractedDeliveryCapacityKnown, contractedFeedinCapacityKnown, physicalCapacityKnown);

            H2Electrolyser.v_isActive = dataElectrolyser.initially_active();

            // EMS wiring order is load-bearing: set the electrolyser EMS FIRST so f_setExternalAssetManagement
            // delegates to it (rather than lazily creating a J_EnergyManagementDefault).
            H2Electrolyser.f_setEnergyManagement(new J_EnergyManagementElectrolyser(H2Electrolyser, energyModel.p_timeParameters));
            I_ElectrolyserManagement electrolyserManagement;
            switch (dataElectrolyser.default_operation_mode()) {
                case PRICE:
                    double maxElectricityPriceForProfit_eurp_kWh = dataElectrolyser.conversion_efficiency()
                            * energyModel.avgc_data.economicAVGC.getAvgCostOfEnergyCarrier_eurpkWh(OL_EnergyCarriers.HYDROGEN);
                    electrolyserManagement = new J_ElectrolyserManagementPrice(H2Electrolyser, maxElectricityPriceForProfit_eurp_kWh, energyModel.p_timeParameters);
                    break;
                case POWER_SURPLUS:
                    GridNode targetGN = findFirst(energyModel.pop_gridNodes, gn -> gn.p_gridNodeID.equals(H2Electrolyser.p_parentNodeElectricID));
                    electrolyserManagement = new J_ElectrolyserManagementPowerSurplus(H2Electrolyser, targetGN, energyModel.p_timeParameters);
                    break;
                default:
                    electrolyserManagement = new J_ElectrolyserManagementPowerSurplus(H2Electrolyser, energyModel.p_timeParameters);
            }
            H2Electrolyser.f_setExternalAssetManagement(electrolyserManagement);

            if (dataElectrolyser.detailedElectrolyserModel()) {
                new J_EAConversionElectrolyser(H2Electrolyser, dataElectrolyser.capacity_electric_kw(), dataElectrolyser.conversion_efficiency(),
                        energyModel.p_timeParameters, OL_ElectrolyserState.STANDBY, dataElectrolyser.idle_consumption_power_ratio(),
                        dataElectrolyser.min_production_ratio(), dataElectrolyser.load_change_time_h(), dataElectrolyser.start_up_time_shutdown_h(),
                        dataElectrolyser.start_up_time_standby_h(), dataElectrolyser.start_up_time_idle_h());
            } else {
                new J_EAConversionElectrolyser(H2Electrolyser, dataElectrolyser.capacity_electric_kw(), dataElectrolyser.conversion_efficiency(), energyModel.p_timeParameters);
            }

            ConnectionOwner owner;
            if (!existing_actors.contains(H2Electrolyser.p_ownerID)) {
                owner = energyModel.add_pop_connectionOwners();
                owner.energyModel = energyModel;
                owner.onCreate();
                owner.p_actorID = H2Electrolyser.p_ownerID;
                owner.b_dataSharingAgreed = true;
                existing_actors.add(H2Electrolyser.p_ownerID);
            } else {
                owner = findFirst(energyModel.f_getConnectionOwners(), p -> p.p_actorID.equals(dataElectrolyser.owner_id()));
            }
            H2Electrolyser.p_owner = owner;
            // GIS object (polygon/styling) stripped.
        }
    }

    // ------------------------------------------------------------------ batteries (f_createBatteries)

    /** f_createBatteries (Functions.java:347). GB1 is initially_active=false (paused at init); dedupe by gc_id.
     *  GIS stripped. */
    private void createBatteries() {
        List<String> existing_actors = new ArrayList<>();
        List<String> existing_gridbatteries = new ArrayList<>();
        for (Battery_data dataBattery : batteriesInSubScope(db.c_battery_data)) {
            GCGridBattery gridbattery;
            if (!existing_gridbatteries.contains(dataBattery.gc_id())) {
                gridbattery = energyModel.add_GridBatteries();
                gridbattery.energyModel = energyModel;
                gridbattery.onCreate();
                gridbattery.p_gridConnectionID = dataBattery.gc_id();
                gridbattery.p_ownerID = dataBattery.owner_id();
                gridbattery.p_address = new J_Address(dataBattery.streetname(), dataBattery.house_number(),
                        dataBattery.house_letter(), dataBattery.house_addition(), dataBattery.postalcode(), dataBattery.city());
                gridbattery.p_isSliderGC = dataBattery.isSliderGC();
                double physicalCapacity_kW = dataBattery.connection_capacity_kw();
                double contractedFeedinCapacity_kW = dataBattery.contracted_feed_in_capacity_kw() != null ? dataBattery.contracted_feed_in_capacity_kw() : physicalCapacity_kW;
                double contractedDeliveryCapacity_kW = dataBattery.contracted_delivery_capacity_kw() != null ? dataBattery.contracted_delivery_capacity_kw() : 0;
                gridbattery.v_liveConnectionMetaData.setCapacities_kW(contractedDeliveryCapacity_kW, contractedFeedinCapacity_kW, physicalCapacity_kW);
                boolean physicalCapacityKnown = physicalCapacity_kW > 0;
                boolean contractedFeedinCapacityKnown = dataBattery.contracted_feed_in_capacity_kw() != null;
                boolean contractedDeliveryCapacityKnown = dataBattery.contracted_delivery_capacity_kw() != null;
                gridbattery.v_liveConnectionMetaData.setCapacitiesKnown(contractedDeliveryCapacityKnown, contractedFeedinCapacityKnown, physicalCapacityKnown);
                gridbattery.p_parentNodeElectricID = dataBattery.gridnode_id();

                I_BatteryManagement batteryAlgorithm;
                switch (dataBattery.operation_mode()) {
                    case PRICE:
                        batteryAlgorithm = new J_BatteryManagementPrice(gridbattery, energyModel.p_timeParameters);
                        break;
                    case PEAK_SHAVING_PARENT_NODE:
                        batteryAlgorithm = new J_BatteryManagementPeakShaving(gridbattery, energyModel.p_timeParameters);
                        GridNode gn = findFirst(energyModel.pop_gridNodes, x -> x.p_gridNodeID.equals(dataBattery.gridnode_id()));
                        if (gn == null) {
                            throw new RuntimeException("Could not find GridNode with ID: " + gridbattery.p_parentNodeElectricID + " for GCGridBattery");
                        }
                        ((J_BatteryManagementPeakShaving) batteryAlgorithm).setTarget(gn);
                        break;
                    case SELF_CONSUMPTION_PARENT_NODE:
                        batteryAlgorithm = new J_BatteryManagementSelfConsumptionGridNode(gridbattery, energyModel.p_timeParameters);
                        break;
                    case PEAK_SHAVING_COOP:
                        batteryAlgorithm = new J_BatteryManagementPeakShaving(gridbattery, energyModel.p_timeParameters);
                        ((J_BatteryManagementPeakShaving) batteryAlgorithm).setTargetType(OL_ResultScope.ENERGYCOOP);
                        break;
                    default:
                        throw new RuntimeException("Battery Operation Mode: " + dataBattery.operation_mode() + " is not supported for GCGridBattery.");
                }
                gridbattery.f_setBatteryManagement(batteryAlgorithm);
                gridbattery.v_isActive = dataBattery.initially_active();
                f_addStorage(gridbattery, dataBattery.capacity_electric_kw(), dataBattery.storage_capacity_kwh(), OL_EnergyAssetType.STORAGE_ELECTRIC);

                ConnectionOwner owner;
                if (!existing_actors.contains(gridbattery.p_ownerID)) {
                    owner = energyModel.add_pop_connectionOwners();
                    owner.energyModel = energyModel;
                    owner.onCreate();
                    owner.p_actorID = gridbattery.p_ownerID;
                    owner.b_dataSharingAgreed = true;
                    existing_actors.add(gridbattery.p_ownerID);
                } else {
                    owner = findFirst(energyModel.f_getConnectionOwners(), p -> p.p_actorID.equals(dataBattery.owner_id()));
                }
                gridbattery.p_owner = owner;
                existing_gridbatteries.add(gridbattery.p_gridConnectionID);
            } else {
                gridbattery = findFirst(energyModel.GridBatteries, p -> p.p_gridConnectionID.equals(dataBattery.gc_id()));
            }
            // GIS object (polygon/styling) stripped.
        }
    }

    /** f_addStorage (Functions.java:1391), STORAGE_ELECTRIC branch only (the only type the battery path uses);
     *  the STORAGE_HEAT/GAS branches are unreachable here and omitted. The J_EAStorageElectric ctor self-attaches
     *  the asset to the parent GC (initial SOC 0.5). */
    void f_addStorage(GridConnection parentGC, double storagePower_kw, double storageCapacity_kWh, OL_EnergyAssetType storageType) {
        switch (storageType) {
            case STORAGE_ELECTRIC:
                double initialStateOfCharge_fr = 0.5;
                new J_EAStorageElectric(parentGC, storagePower_kw, storageCapacity_kWh, initialStateOfCharge_fr, energyModel.p_timeParameters);
                break;
            default:
                return;
        }
    }

    /**
     * f_createGISObjectTokens (Functions.java:152) — VERBATIM port. Parses a WKT polygon/line string into a flat
     * {@code double[]} of {@code [lat1, lon1, lat2, lon2, ...]}: the reorder loop (i%2==0 -> tokens[i+1]) swaps
     * WKT's "lon lat" pair order into AnyLogic's lat-first {@code getPoints()} convention. This IS the exact value
     * {@code gisRegion.getPoints()} returns; only the first vertex is consumed here ({@link #f_buildingLatLon}).
     * Faithful incl. the multi-ring "take first ring" ({@code split("\\)")[0]}) and ANTI_LAYER branches; a
     * malformed odd-token string throws exactly as AnyLogic does (bug-compatible).
     */
    // G3-U5: widened from private to public static (pure function, no instance state) so the /geo endpoint can
    // parse the stored p_GISRegion_coords with the SAME verbatim parser the loader uses - one parser, one
    // convention, no second implementation to drift.
    public static double[] f_createGISObjectTokens(String RegionCoords, OL_GISObjectType GISObjectType) {
        if (RegionCoords.startsWith("MultiPolygon")) {
            RegionCoords = RegionCoords.replace("MultiPolygon (((", "");
            RegionCoords = RegionCoords.replace(",", " ");
            RegionCoords = RegionCoords.replace(")))", "");
        } else if (RegionCoords.startsWith("MULTIPOLYGON")) {
            RegionCoords = RegionCoords.replace("MULTIPOLYGON (((", "");
            RegionCoords = RegionCoords.replace(",", " ");
            RegionCoords = RegionCoords.replace(")))", "");
        } else if (RegionCoords.startsWith("Poly")) {
            RegionCoords = RegionCoords.replace("Polygon ((", "");
            RegionCoords = RegionCoords.replace(",", " ");
            RegionCoords = RegionCoords.replace("))", "");
        } else if (RegionCoords.startsWith("POLYGON")) {
            RegionCoords = RegionCoords.replace("POLYGON ((", "");
            RegionCoords = RegionCoords.replace(",", " ");
            RegionCoords = RegionCoords.replace("))", "");
        } else if (RegionCoords.startsWith("MultiLineString")) {
            RegionCoords = RegionCoords.replace("MultiLineString ((", "");
            RegionCoords = RegionCoords.replace(",", " ");
            RegionCoords = RegionCoords.replace("))", "");
        } else if (RegionCoords.startsWith("LineString")) {
            RegionCoords = RegionCoords.replace("LineString (", "");
            RegionCoords = RegionCoords.replace(",", " ");
            RegionCoords = RegionCoords.replace(")", "");
        } else {
            Utilities.traceln("GIS coordinaten in de excel data die niet starten met Multi of Poly");
        }

        if (RegionCoords.contains(")(") || RegionCoords.contains(") (") || RegionCoords.contains(")  (")) {
            if (GISObjectType == OL_GISObjectType.ANTI_LAYER) {
                RegionCoords = RegionCoords.replace(")(", " "); // Combine all polies into one!
                RegionCoords = RegionCoords.replace(") (", " "); // Combine all polies into one!
            } else {
                RegionCoords = RegionCoords.split("\\)")[0];
            }
        }

        RegionCoords = RegionCoords.replace("  ", " ");
        String delims = " ";
        String[] tokens;
        tokens = RegionCoords.split(delims);

        int nbCoords = tokens.length;
        double[] GISCoords = new double[nbCoords];

        for (int i = 0; i < nbCoords; i++) {
            if (i % 2 == 0) { // latitudes
                GISCoords[i] = Double.parseDouble(tokens[i + 1]);
            } else { // longitudes
                GISCoords[i] = Double.parseDouble(tokens[i - 1]);
            }
        }
        return GISCoords;
    }

    // ============================================================= P5: survey heat/gas carrier =============

    /**
     * f_heatingSurveyCompany (Functions.java:3848) — NEW. Dispatcher for the survey heat carrier: resolve the
     * heating type, then either the CUSTOM guard (throws) or build heat/gas profiles + a heat asset. Mirrors the
     * source exactly incl. the thermal-storage no-op TODO and the ghost flag.
     */
    OL_GridConnectionHeatingType f_heatingSurveyCompany(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC) {
        OL_GridConnectionHeatingType heatingType = f_getHeatingTypeSurvey(engineGC, surveyGC);
        if (heatingType == OL_GridConnectionHeatingType.CUSTOM) {
            f_addCustomHeatingSetup(engineGC, surveyGC);
        } else {
            Double peakHeatConsumption_kW = f_createSurveyHeatProfiles(engineGC, surveyGC, heatingType);
            if (peakHeatConsumption_kW != null) {
                f_addHeatAsset(engineGC, heatingType, peakHeatConsumption_kW);
            }
            if (surveyGC.getStorage() != null && surveyGC.getStorage().getHasThermalStorage() != null) {
                // TODO thermal storage (commented out in source, no-op)
            }
            boolean isGhost = heatingType != OL_GridConnectionHeatingType.NONE && peakHeatConsumption_kW == null;
            engineGC.f_addHeatManagement(heatingType, isGhost);
        }
        return heatingType;
    }

    /**
     * f_getHeatingTypeSurvey (Functions.java:1235) — NEW. Maps the survey {@code HeatingType} list to the engine
     * {@link OL_GridConnectionHeatingType}. Verbatim: size&gt;1 only recognises GAS_BOILER + (HYBRID|ELECTRIC)
     * heatpump -&gt; HYBRID_HEATPUMP; size==1 switches the single type; size==0 with gas -&gt; GAS_BURNER else NONE;
     * an unresolved value falls through to CUSTOM. Keeps the default-throw on an unknown single type.
     */
    private OL_GridConnectionHeatingType f_getHeatingTypeSurvey(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC) {
        OL_GridConnectionHeatingType heatingType = null;
        if (surveyGC.getHeat().getHeatingTypes().size() > 1) {
            if (surveyGC.getHeat().getHeatingTypes().size() == 2) {
                if (surveyGC.getHeat().getHeatingTypes().contains(com.zenmo.zummon.companysurvey.HeatingType.GAS_BOILER)) {
                    if (surveyGC.getHeat().getHeatingTypes().contains(com.zenmo.zummon.companysurvey.HeatingType.HYBRID_HEATPUMP)
                            || surveyGC.getHeat().getHeatingTypes().contains(com.zenmo.zummon.companysurvey.HeatingType.ELECTRIC_HEATPUMP)) {
                        heatingType = OL_GridConnectionHeatingType.HYBRID_HEATPUMP;
                    }
                }
            }
        } else if (surveyGC.getHeat().getHeatingTypes().size() == 1) {
            switch (surveyGC.getHeat().getHeatingTypes().get(0)) {
                case GAS_BOILER:
                    heatingType = OL_GridConnectionHeatingType.GAS_BURNER;
                    break;
                case HYBRID_HEATPUMP:
                    heatingType = OL_GridConnectionHeatingType.HYBRID_HEATPUMP;
                    break;
                case ELECTRIC_HEATPUMP:
                    heatingType = OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP;
                    break;
                case DISTRICT_HEATING:
                    heatingType = OL_GridConnectionHeatingType.DISTRICTHEAT;
                    break;
                case COMBINED_HEAT_AND_POWER:
                    heatingType = OL_GridConnectionHeatingType.GAS_CHP;
                    break;
                case OTHER:
                    heatingType = OL_GridConnectionHeatingType.CUSTOM;
                    break;
                default:
                    throw new RuntimeException("Incorrect heating: " + surveyGC.getHeat().getHeatingTypes().get(0) + " detected for '" + engineGC.p_ownerID + "'");
            }
        } else if (surveyGC.getHeat().getHeatingTypes().size() == 0) {
            if ((surveyGC.getNaturalGas().getAnnualDelivery_m3() != null && surveyGC.getNaturalGas().getAnnualDelivery_m3() > 0)
                    || (surveyGC.getNaturalGas().getHourlyDelivery_m3() != null && surveyGC.getNaturalGas().getHourlyDelivery_m3().hasNumberOfValuesForOneYear())) {
                heatingType = OL_GridConnectionHeatingType.GAS_BURNER;
            } else {
                heatingType = OL_GridConnectionHeatingType.NONE;
            }
        }
        if (heatingType == null) {
            heatingType = OL_GridConnectionHeatingType.CUSTOM;
        }
        return heatingType;
    }

    /**
     * f_createSurveyHeatProfiles (Functions.java:3883) — NEW. Verbatim switch on gas-connection presence and
     * heating type. Returns the peak heat power (kW) sizing the heat asset, or null when no heat asset is created
     * (pure gas-demand profile, NONE, or a ghost). The {@code getEan().equals("123456789012345678")} sentinel is
     * kept. Uses the RECONSTRUCTED {@link #f_createCurrentElectricityEA()} gate (see that method).
     */
    private Double f_createSurveyHeatProfiles(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC, OL_GridConnectionHeatingType heatingType) {
        if (surveyGC.getNaturalGas().checkHasConnection()) {
            switch (heatingType) {
                case HYBRID_HEATPUMP:
                    if (!surveyCompanies.f_createCurrentElectricityEA() && (engineGC.v_hasQuarterHourlyValues || f_surveyHasGasData(surveyGC))) {
                        f_createGasProfileFromSurvey(engineGC, surveyGC);
                        return null;
                    } else {
                        return f_createHeatProfileFromEstimates(engineGC);
                    }
                case GAS_BURNER:
                case GAS_CHP:
                    return f_createHeatProfileFromGasSurvey(engineGC, surveyGC, heatingType);
                default:
                    if (surveyGC.getNaturalGas().getPercentageUsedForHeating() != null && surveyGC.getNaturalGas().getPercentageUsedForHeating() != 0.0) {
                        if (surveyGC.getNaturalGas().getEan().equals("123456789012345678")) {
                            return null;
                        }
                        throw new RuntimeException("Gas data used for heating in survey, but no corresponding heating type");
                    } else {
                        f_createGasProfileFromSurvey(engineGC, surveyGC);
                        return null;
                    }
            }
        } else if (heatingType == OL_GridConnectionHeatingType.DISTRICTHEAT || heatingType == OL_GridConnectionHeatingType.LT_DISTRICTHEAT) {
            return f_createHeatProfileFromSurvey(engineGC, surveyGC);
        } else if (heatingType == OL_GridConnectionHeatingType.NONE) {
            return null;
        } else {
            if (!surveyCompanies.f_createCurrentElectricityEA() && engineGC.v_hasQuarterHourlyValues) {
                if (heatingType == OL_GridConnectionHeatingType.HYBRID_HEATPUMP) {
                    return null;
                }
                if (heatingType == OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP) {
                    return null;
                }
            }
            return f_createHeatProfileFromEstimates(engineGC);
        }
    }

    /** f_surveyHasGasData (Functions.java:3935) — NEW. True when the survey carries an annual gas total &gt; 0 or a
     *  full-year hourly gas TimeSeries. */
    private boolean f_surveyHasGasData(com.zenmo.zummon.companysurvey.GridConnection surveyGC) {
        if (surveyGC.getNaturalGas().getAnnualDelivery_m3() != null && surveyGC.getNaturalGas().getAnnualDelivery_m3() > 0) {
            return true;
        } else if (surveyGC.getNaturalGas().getHourlyDelivery_m3() != null && surveyGC.getNaturalGas().getHourlyDelivery_m3().hasNumberOfValuesForOneYear()) {
            return true;
        } else {
            return false;
        }
    }

    // ------------------------------------------------------------------ P5 gas (METHANE) leaves

    /**
     * f_createGasProfileFromSurvey (Functions.java:4065) — NEW. METHANE. Dispatch: hourly gas TS -&gt; from TS;
     * else annual gas total &gt; 0 -&gt; from annual; else from floor-area estimate.
     */
    private void f_createGasProfileFromSurvey(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC) {
        if (surveyGC.getNaturalGas().getHourlyDelivery_m3() != null && surveyGC.getNaturalGas().getHourlyDelivery_m3().hasNumberOfValuesForOneYear()) {
            f_createGasProfileFromGasTS(engineGC, surveyGC);
        } else if (surveyGC.getNaturalGas().getAnnualDelivery_m3() != null && surveyGC.getNaturalGas().getAnnualDelivery_m3() > 0) {
            double yearlyGasDelivery_m3 = surveyGC.getNaturalGas().getAnnualDelivery_m3();
            f_createGasProfileFromAnnualGasTotal(engineGC, yearlyGasDelivery_m3);
        } else {
            f_createGasProfileFromEstimates(engineGC);
        }
    }

    /**
     * f_createGasProfileFromGasTS (Functions.java:3948) — NEW. METHANE. Builds a per-GC METHANE {@link J_EAProfile}
     * from the hourly gas TimeSeries. Bug-faithful: {@code profile_kW} is computed then DISCARDED, and the RAW
     * m3 array (not the kW array) is what is passed to the engine profile.
     */
    private void f_createGasProfileFromGasTS(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC) {
        double[] profile_m3pqh = surveyCompanies.f_timeSeriesToQuarterHourlyDoubleArray(surveyGC.getNaturalGas().getHourlyDelivery_m3());
        Utilities.traceln("Gas data array length: %s", profile_m3pqh.length);
        double dataTimeStep_h = 0.25;
        double[] a_arguments_hr = new double[profile_m3pqh.length];
        for (int i = 0; i < profile_m3pqh.length; i++) {
            a_arguments_hr[i] = i * dataTimeStep_h;
        }
        double yearlyGasDelivery_m3pa = Arrays.stream(profile_m3pqh).sum();
        String energyAssetName = engineGC.p_ownerID + " custom gas profile";
        @SuppressWarnings("unused")
        double[] profile_kW = LUXMath.multiplyArray(profile_m3pqh, avgc_data.p_gas_kWhpm3); // computed then DISCARDED (bug, keep faithful)
        J_ProfilePointer profilePointer = createEngineProfile(energyAssetName, a_arguments_hr, profile_m3pqh, OL_ProfileUnits.KWHPQUARTERHOUR); // passes RAW m3 array, not profile_kW (bug)
        J_EAProfile j_ea = new J_EAProfile(engineGC, OL_EnergyCarriers.METHANE, profilePointer, null, energyModel.p_timeParameters);
        j_ea.setEnergyAssetName(energyAssetName);
        if (engineGC.p_owner.p_detailedCompany) {
            p_remainingTotals.adjustRemainingGasDeliveryCompanies_m3(engineGC, -yearlyGasDelivery_m3pa);
        }
    }

    /**
     * f_createGasProfileFromAnnualGasTotal (Functions.java:4027) — NEW. METHANE. Annual gas m3 -&gt; METHANE_DEMAND
     * consumption on the default building-heat profile. Distinct from the HEAT-carrier
     * {@link #f_createHeatProfileFromAnnualGasTotal} (overloaded name in source, split here by arity).
     */
    private void f_createGasProfileFromAnnualGasTotal(GridConnection engineGC, double yearlyGasDelivery_m3) {
        double yearlyGasConsumption_kWh = yearlyGasDelivery_m3 * avgc_data.p_gas_kWhpm3;
        String profileName = "default_building_heat_demand_fr";
        J_ProfilePointer buildingHeatConsumptionProfile = energyModel.f_findProfile(profileName);
        new J_EAConsumption(engineGC, OL_EnergyAssetType.METHANE_DEMAND, profileName, yearlyGasConsumption_kWh, OL_EnergyCarriers.METHANE, energyModel.p_timeParameters, buildingHeatConsumptionProfile);
        if (engineGC.p_owner.p_detailedCompany) {
            p_remainingTotals.adjustRemainingGasDeliveryCompanies_m3(engineGC, -yearlyGasDelivery_m3);
        }
    }

    /**
     * f_createGasProfileFromEstimates (Functions.java:4184) — NEW. METHANE. Floor-area * avg gas intensity, then
     * annual-total. Bug-faithful: this subtracts from the gas pool AND the delegate
     * {@link #f_createGasProfileFromAnnualGasTotal} subtracts AGAIN -&gt; DOUBLE subtraction (keep faithful).
     */
    private void f_createGasProfileFromEstimates(GridConnection engineGC) {
        double yearlyGasDelivery_m3 = engineGC.p_floorSurfaceArea_m2 * avgc_data.p_avgCompanyGasConsumption_m3pm2;
        f_createGasProfileFromAnnualGasTotal(engineGC, yearlyGasDelivery_m3); // also adjusts the pool ...
        if (engineGC.p_owner.p_detailedCompany) {
            p_remainingTotals.adjustRemainingGasDeliveryCompanies_m3(engineGC, -yearlyGasDelivery_m3); // ... and this adjusts AGAIN -> DOUBLE subtraction (bug, keep faithful)
        }
    }

    // ------------------------------------------------------------------ P5 heat (HEAT) leaves

    /**
     * f_createHeatProfileFromGasSurvey (Functions.java:4079) — NEW. HEAT. Dispatch on gas data shape: hourly gas
     * TS -&gt; heat-from-TS; annual gas total -&gt; heat-from-annual (with the gas-used-for-heating ratio); else
     * floor-area estimate. Returns peak heat power (kW).
     */
    private double f_createHeatProfileFromGasSurvey(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC, OL_GridConnectionHeatingType heatingType) {
        if (surveyGC.getNaturalGas().getHourlyDelivery_m3() != null && surveyGC.getNaturalGas().getHourlyDelivery_m3().hasNumberOfValuesForOneYear()) {
            return f_createHeatProfileFromGasTS(engineGC, surveyGC, heatingType);
        } else if (surveyGC.getNaturalGas().getAnnualDelivery_m3() != null && surveyGC.getNaturalGas().getAnnualDelivery_m3() > 0) {
            double yearlyGasDelivery_m3 = surveyGC.getNaturalGas().getAnnualDelivery_m3();
            double ratioGasUsedForHeating = f_getRatioGasUsedForHeating(surveyGC);
            return surveyCompanies.f_createHeatProfileFromAnnualGasTotal(engineGC, heatingType, yearlyGasDelivery_m3, ratioGasUsedForHeating);
        } else {
            return f_createHeatProfileFromEstimates(engineGC);
        }
    }

    /**
     * f_createHeatProfileFromGasTS (Functions.java:4094) — NEW. HEAT. Builds a per-GC HEAT {@link J_EAProfile} from
     * the hourly gas TS scaled by gas-to-heat efficiency and the gas-used-for-heating ratio. Bug-faithful: the
     * return is {@code max(profile_m3pqh)/0.25} — the RAW m3 peak, NOT the kWh heat peak (keep faithful).
     */
    private double f_createHeatProfileFromGasTS(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC, OL_GridConnectionHeatingType heatingType) {
        double[] profile_m3pqh = surveyCompanies.f_timeSeriesToQuarterHourlyDoubleArray(surveyGC.getNaturalGas().getHourlyDelivery_m3());
        double dataTimeStep_h = 0.25;
        double[] a_arguments_hr = new double[profile_m3pqh.length];
        for (int i = 0; i < profile_m3pqh.length; i++) {
            a_arguments_hr[i] = i * dataTimeStep_h;
        }
        double yearlyGasDelivery_m3pa = Arrays.stream(profile_m3pqh).sum();
        String energyAssetName = engineGC.p_ownerID + " custom building heat profile";
        double gasToHeatEfficiency = surveyCompanies.f_getGasToHeatEfficiency(heatingType);
        double ratioGasUsedForHeating = f_getRatioGasUsedForHeating(surveyGC);
        double[] profile_kWhpqh = LUXMath.multiplyArray(profile_m3pqh, avgc_data.p_gas_kWhpm3 * gasToHeatEfficiency * ratioGasUsedForHeating);
        J_ProfilePointer profilePointer = createEngineProfile(energyAssetName, a_arguments_hr, profile_kWhpqh, OL_ProfileUnits.KWHPQUARTERHOUR);
        J_EAProfile j_ea = new J_EAProfile(engineGC, OL_EnergyCarriers.HEAT, profilePointer, null, energyModel.p_timeParameters);
        j_ea.setEnergyAssetName(energyAssetName);
        if (engineGC.p_owner.p_detailedCompany) {
            p_remainingTotals.adjustRemainingGasDeliveryCompanies_m3(engineGC, -yearlyGasDelivery_m3pa);
        }
        return com.anylogic.engine.UtilitiesArray.max(profile_m3pqh) / dataTimeStep_h; // RAW m3 peak/0.25, NOT the kWh heat peak (bug, keep faithful)
    }

    /**
     * f_createHeatProfileFromSurvey (Functions.java:4295) — NEW. HEAT (district-heat path). Dispatch: heat delivery
     * TS -&gt; heat-from-TS; else annual district-heat GJ -&gt; kWh (*277.777778) * DH efficiency -&gt; annual-total;
     * else floor-area estimate.
     */
    private double f_createHeatProfileFromSurvey(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC) {
        if (surveyGC.getHeat() != null && surveyGC.getHeat().getHeatDeliveryTimeSeries_kWh() != null) {
            return f_createHeatProfileFromHeatTS(engineGC, surveyGC);
        } else if (surveyGC.getHeat() != null && surveyGC.getHeat().getAnnualDistrictHeatingDelivery_GJ() != null) {
            double yearlyHeatDelivery_kWh = surveyGC.getHeat().getAnnualDistrictHeatingDelivery_GJ() * 277.777778;
            double yearlyHeatConsumption_kWh = yearlyHeatDelivery_kWh * avgc_data.p_avgEfficiencyDistrictHeatingDeliverySet_fr;
            return f_createHeatProfileFromAnnualHeatTotal(engineGC, yearlyHeatConsumption_kWh);
        } else {
            return f_createHeatProfileFromEstimates(engineGC);
        }
    }

    /**
     * f_createHeatProfileFromHeatTS (Functions.java:4201) — NEW. HEAT. Builds a per-GC HEAT {@link J_EAProfile}
     * from the quarter-hourly heat-delivery TS scaled by the DH efficiency. Verbatim: a series with &lt; 10_000
     * points throws (the &gt;10000 branch is the only assumed-quarter-hourly path).
     */
    private double f_createHeatProfileFromHeatTS(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC) {
        String energyAssetName = engineGC.p_ownerID + " custom heat profile";
        double[] profile_kWhpqh = surveyCompanies.f_timeSeriesToQuarterHourlyDoubleArray(surveyGC.getHeat().getHeatDeliveryTimeSeries_kWh());
        double[] a_arguments_hr;
        double dataTimeStep_h;
        if (profile_kWhpqh.length > 10000) {
            dataTimeStep_h = 0.25;
            a_arguments_hr = new double[profile_kWhpqh.length];
            for (int i = 0; i < profile_kWhpqh.length; i++) {
                a_arguments_hr[i] = i * dataTimeStep_h;
            }
        } else {
            throw new RuntimeException("Assumed heatprofile was quarter-hourly, but it has less than 10_000 datapoints!");
        }
        profile_kWhpqh = LUXMath.multiplyArray(profile_kWhpqh, avgc_data.p_avgEfficiencyDistrictHeatingDeliverySet_fr);
        J_ProfilePointer profilePointer = createEngineProfile(energyAssetName, a_arguments_hr, profile_kWhpqh, OL_ProfileUnits.KWHPQUARTERHOUR);
        J_EAProfile j_ea = new J_EAProfile(engineGC, OL_EnergyCarriers.HEAT, profilePointer, null, energyModel.p_timeParameters);
        j_ea.setEnergyAssetName(energyAssetName);
        return com.anylogic.engine.UtilitiesArray.max(profile_kWhpqh) / dataTimeStep_h;
    }

    /**
     * f_createHeatProfileFromAnnualHeatTotal (Functions.java:4285) — NEW. HEAT. Annual heat kWh -&gt; HEAT_DEMAND
     * consumption on the default building-heat profile. Returns peak heat power (kW).
     */
    private double f_createHeatProfileFromAnnualHeatTotal(GridConnection engineGC, double yearlyConsumptionHeat_kWh) {
        String profileName = "default_building_heat_demand_fr";
        J_ProfilePointer profilePointer = energyModel.f_findProfile(profileName);
        new J_EAConsumption(engineGC, OL_EnergyAssetType.HEAT_DEMAND, profileName, yearlyConsumptionHeat_kWh, OL_EnergyCarriers.HEAT, energyModel.p_timeParameters, profilePointer);
        return yearlyConsumptionHeat_kWh * com.anylogic.engine.UtilitiesArray.max(profilePointer.getAllValues()) / energyModel.p_timeParameters.getTimeStep_h();
    }

    /**
     * f_createHeatProfileFromEstimates (Functions.java:4194) — NEW. HEAT. Floor-area * avg gas intensity -&gt; kWh
     * heat, then annual-heat-total. Returns peak heat power (kW).
     */
    private double f_createHeatProfileFromEstimates(GridConnection engineGC) {
        double yearlyGasConsumption_m3 = engineGC.p_floorSurfaceArea_m2 * avgc_data.p_avgCompanyGasConsumption_m3pm2;
        double yearlyHeatConsumption_kWh = yearlyGasConsumption_m3 * avgc_data.p_gas_kWhpm3;
        return f_createHeatProfileFromAnnualHeatTotal(engineGC, yearlyHeatConsumption_kWh);
    }

    /** f_getRatioGasUsedForHeating (Functions.java:4174) — NEW. percentageUsedForHeating/100.0, or 1.0 when null. */
    private double f_getRatioGasUsedForHeating(com.zenmo.zummon.companysurvey.GridConnection surveyGC) {
        if (surveyGC.getNaturalGas().getPercentageUsedForHeating() != null) {
            return surveyGC.getNaturalGas().getPercentageUsedForHeating() / 100.0;
        } else {
            return 1.0;
        }
    }

    /** f_addCustomHeatingSetup (Functions.java:4359) — NEW. Real guard: CUSTOM heating must be overridden by a
     *  model-specific subclass; headless has none, so it throws (verbatim). */
    private double f_addCustomHeatingSetup(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC) {
        throw new RuntimeException("HeatingType is CUSTOM. You must override the function: f_addCustomHeatingSetup!");
    }

    // ------------------------------------------------------------------ houses (f_createHouses)

    /**
     * f_createHouses (Functions.java:3378), electricity-only. Iterates c_houseBuilding_data (empty for
     * BUSINESSPARK's 2-way split -> faithful no-op there; filled for Demo_Woonwijk's 3-way woonfunctie split).
     * Per house: build the GCHouse + owner ("Woonhuis"+i), the pand/PBL/label/connection/address/location/PV
     * metadata, then attach the electricity + PV + car assets via {@link #f_addEnergyAssetsToHouses}. A post-loop
     * PV-potential backfill fills the slider metadata from roof surface. GIS building creation/styling and the
     * zero_Interface legend are stripped (client-side); the {@code p_roofSurfaceArea_m2 = polygon_area_m2}
     * assignment is KEPT (the backfill needs it) — headless has no pop_GIS_Buildings so the source's
     * new-building branch always fires, making the assignment unconditional here (equivalent).
     */
    private void createHouses() {
        List<Building_data> buildingDataHouses = buildingsInSubScope(db.c_houseBuilding_data);
        int i = 0;

        if (buildingDataHouses.size() > 0) {
            // zero_Interface legend add stripped (client-side).
            f_calculateProbabilitiesForAdditionalCar(buildingDataHouses);   // precompute leftover-car probs
        }

        for (Building_data houseBuildingData : buildingDataHouses) {
            GCHouse GCH = energyModel.add_Houses();
            GCH.energyModel = energyModel;
            GCH.onCreate();                                                 // self-registers into c_gridConnections
            ConnectionOwner COH = energyModel.add_pop_connectionOwners();
            COH.energyModel = energyModel;
            COH.onCreate();

            GCH.p_gridConnectionID = houseBuildingData.address_id();
            GCH.p_ownerID = "Woonhuis" + Integer.toString(i);              // aanname: huiseigenaar is eigenbaas
            GCH.p_purposeBAG = houseBuildingData.purpose();

            // pand gegevens
            GCH.p_buildYear = houseBuildingData.build_year();
            GCH.p_eigenOprit = houseBuildingData.has_private_parking() != null ? houseBuildingData.has_private_parking() : false;

            // PBL heating: use_pbl_data is hardcoded false in the Woonwijk builder, so this never fires; kept
            // for structure fidelity. It feeds ONLY the (skipped) heat path — no electricity impact.
            boolean dataAvailablePBL = houseBuildingData.dwelling_type() != OL_PBL_DwellingType.UNKNOWN
                    && houseBuildingData.ownership_type() != OL_PBL_OwnershipType.UNKNOWN
                    && houseBuildingData.local_factor() != null
                    && houseBuildingData.regional_climate_correction_factor() != null;
            if (houseBuildingData.use_pbl_data() && dataAvailablePBL) {
                GCH.p_PBLParameters = new J_PBLParameters(houseBuildingData.dwelling_type(),
                        houseBuildingData.ownership_type(), houseBuildingData.insulation_label(),
                        houseBuildingData.local_factor(), houseBuildingData.regional_climate_correction_factor());
            }

            // Energy/insulation label. For Woonwijk energy_label + insulation_label are left null in the ingest
            // (heat-only fields; the J_PBLUtil enum-map is deferred with the heat run), so the else-branch fires:
            // f_estimateEnergyLabel(buildYear). Labels feed ONLY the skipped heat assets -> zero electricity
            // impact (a faithful-for-electricity reconstruction).
            if (houseBuildingData.energy_label() != null) {
                GCH.p_energyLabel = houseBuildingData.energy_label();
                GCH.p_insulationLabel = houseBuildingData.insulation_label() != null
                        ? houseBuildingData.insulation_label()
                        : OL_GridConnectionInsulationLabel.valueOf(GCH.p_energyLabel.toString());
            } else if (houseBuildingData.insulation_label() != null) {
                GCH.p_insulationLabel = houseBuildingData.insulation_label();
                GCH.p_energyLabel = OL_GridConnectionEnergyLabel.valueOf(GCH.p_insulationLabel.toString());
            } else {
                GCH.p_energyLabel = f_estimateEnergyLabel(GCH.p_buildYear);
                GCH.p_insulationLabel = OL_GridConnectionInsulationLabel.valueOf(GCH.p_energyLabel.toString());
            }

            // Connection data (contracted_capacity_kw null for Woonwijk -> fallback to avg house capacity 17.25).
            boolean gridConnectionCapacityKnown = houseBuildingData.contracted_capacity_kw() != null && houseBuildingData.contracted_capacity_kw() > 0;
            double gridConnectionCapacity_kW = gridConnectionCapacityKnown ? houseBuildingData.contracted_capacity_kw() : avgc_data.p_avgHouseConnectionCapacity_kW;
            GCH.v_liveConnectionMetaData.setCapacities_kW(gridConnectionCapacity_kW, gridConnectionCapacity_kW, gridConnectionCapacity_kW);
            GCH.v_liveConnectionMetaData.setCapacitiesKnown(gridConnectionCapacityKnown, gridConnectionCapacityKnown, gridConnectionCapacityKnown);

            // Address + location (setLatLon is a compat no-op headless; GIS positioning is client-side).
            GCH.p_address = new J_Address(houseBuildingData.streetname(), houseBuildingData.house_number(),
                    houseBuildingData.house_letter(), houseBuildingData.house_addition(),
                    houseBuildingData.postalcode(), houseBuildingData.city());
            GCH.p_longitude = houseBuildingData.longitude();
            GCH.p_latitude = houseBuildingData.latitude();
            GCH.setLatLon(GCH.p_latitude, GCH.p_longitude);

            GCH.p_parentNodeElectricID = houseBuildingData.gridnode_id();

            COH.p_actorID = GCH.p_ownerID;
            COH.p_detailedCompany = false;
            GCH.p_owner = COH;

            // GIS building branch per source f_createHouses (Functions.java:3469-3483): first house in a pand
            // creates the GIS_Building and takes the full roof; every next house in the SAME pand routes through
            // f_connectGCToExistingBuilding, which redistributes the pand roof to roof/n over all its GCs. The
            // earlier headless strip ("no pop_GIS_Buildings") gave every shared-pand house the FULL roof ->
            // exactly n x too much PV after the backfill (+735.084945 MWh on Woonwijk-Huidige, 13 houses in 5
            // panden). Styling (source :3476-3479) stays stripped — presentation only.
            GIS_Building existingHouseBuilding = findFirst(energyModel.pop_GIS_Buildings,
                    gisBuilding -> gisBuilding.p_id != null && gisBuilding.p_id.equals(houseBuildingData.building_id()));
            if (existingHouseBuilding == null) {
                surveyCompanies.f_createGISBuilding(houseBuildingData, GCH);
                GCH.p_roofSurfaceArea_m2 = houseBuildingData.polygon_area_m2();
            } else {
                surveyCompanies.f_connectGCToExistingBuilding(GCH, existingHouseBuilding, houseBuildingData);
            }

            GCH.p_floorSurfaceArea_m2 = houseBuildingData.address_floor_surface_m2();

            // PV metadata. Woonwijk leaves pv_installed_kwp/pv_potential_kwp null (builder comments them out) ->
            // initialPV_kW = 0, PVPotential_kW = null (backfilled below). No house PV asset is created.
            GCH.v_liveAssetsMetaData.initialPV_kW = houseBuildingData.pv_installed_kwp() != null ? houseBuildingData.pv_installed_kwp() : 0;
            GCH.v_liveAssetsMetaData.PVPotential_kW = GCH.v_liveAssetsMetaData.initialPV_kW > 0
                    ? GCH.v_liveAssetsMetaData.initialPV_kW : houseBuildingData.pv_potential_kwp();
            GCH.v_liveAssetsMetaData.PVOrientation = houseBuildingData.pv_orientation() != null
                    ? houseBuildingData.pv_orientation() : avgc_data.p_defaultPVOrientation;

            f_addEnergyAssetsToHouses(GCH, houseBuildingData.electricity_consumption_kwhpa(),
                    houseBuildingData.gas_consumption_m3pa(), houseBuildingData.heating_type(), houseBuildingData.cooking_type());

            i++;
        }

        // PV-potential backfill (after all houses built, so roof surface is distributed correctly).
        for (GCHouse GCH : energyModel.Houses) {
            if (GCH.v_liveAssetsMetaData.PVPotential_kW == null) {
                GCH.v_liveAssetsMetaData.PVPotential_kW =
                        GCH.p_roofSurfaceArea_m2 * avgc_data.p_avgRatioRoofPotentialPV * avgc_data.p_avgPVPower_kWpm2;
            }
        }
    }

    /**
     * f_addEnergyAssetsToHouses (Functions.java:3504), full source order elec -&gt; heat -&gt; PV -&gt; cars.
     * Adds the base electricity demand profile (when the parent grid node has NO_PROFILE — true for all Woonwijk
     * nodes, HAS_PROFILE=false), then the heat/DHW/cooking attach (f_addHeatAssetsToHouses — Phase 2b), then PV
     * (KEEP), then cars (KEEP, gated on the household-trips CSV). For Woonwijk electricityDemand_kwhpa is
     * populated per-house from the DB, so the uniform(2479±1000) fallback is not hit (but is ported faithfully).
     */
    private void f_addEnergyAssetsToHouses(GCHouse house, Double electricityDemand_kwhpa, Double gasDemand_m3pa,
                                           OL_GridConnectionHeatingType heatingType, OL_HouseholdCookingMethod cookingType) {
        GridNode gn = findFirst(energyModel.pop_gridNodes, x -> x.p_gridNodeID.equals(house.p_parentNodeElectricID));
        if (gn.p_profileType == OL_GridNodeProfileLoaderType.NO_PROFILE) {
            if (electricityDemand_kwhpa == null) {
                electricityDemand_kwhpa = random.uniform(
                        avgc_data.p_avgHouseElectricityConsumption_kWh_yr - avgc_data.p_maxAvgHouseElectricityConsumptionOffset_kWhpa,
                        avgc_data.p_avgHouseElectricityConsumption_kWh_yr + avgc_data.p_maxAvgHouseElectricityConsumptionOffset_kWhpa);
            }
            surveyCompanies.f_addElectricityDemandProfile(house, electricityDemand_kwhpa, null, false, "default_house_electricity_demand_fr");
        }

        // Add heating assets: spaceheating, DHW and cooking (Phase 2b — un-short-circuited). This draws MANY
        // LoaderRandom values (residents + heating preferences, plus conditional cooking/insulation) BEFORE the
        // car chain, in the RNG-correct source position (elec -> heat -> PV -> cars, Functions.java:3506-3526),
        // which shifts the seeded EV/car allocation vs the old electricity-only run: self-consistent + balance-
        // closing, but not yet AnyLogic-bit-equal (manifest replay waits on the golden master).
        f_addHeatAssetsToHouses(house, gasDemand_m3pa, heatingType, cookingType);

        f_addPVToHouses(house, gn);

        if (vehicleMobilityAvailable()) {
            f_addCarsToHouses(house);
        } else {
            // INPUT-DATA GAP (documented): the car chain creates per-vehicle trip trackers from the
            // household-trips CSV (data_Generic/AlbatrossProcessedVehicleTrips.csv), which is NOT in the
            // extracted repo (empty data_Generic; the compat TextFile is a stub). Without it the engine trip
            // tracker throws on empty trips, so vehicle creation is skipped for now: the house carries its base
            // electricity + PV load, but NO EV charging / petroleum mobility. See vehicleMobilityAvailable.
            houseCarSkips++;
        }
    }

    /** f_addPVToHouses (Functions.java:5144). Woonwijk houses have initialPV_kW = 0 (no installed PV), so no PV
     *  asset is created; ported faithfully (the INCLUDE_PV/NET_LOAD zero-out never bites — NO_PROFILE nodes). */
    private void f_addPVToHouses(GCHouse house, GridNode gn) {
        double installedRooftopSolar_kW = house.v_liveAssetsMetaData.initialPV_kW != null ? house.v_liveAssetsMetaData.initialPV_kW : 0;
        OL_PVOrientation pvOrientation = house.v_liveAssetsMetaData.PVOrientation;
        if (gn.p_profileType == OL_GridNodeProfileLoaderType.INCLUDE_PV || gn.p_profileType == OL_GridNodeProfileLoaderType.NET_LOAD) {
            installedRooftopSolar_kW = 0;
        }
        if (installedRooftopSolar_kW > 0) {
            addPVProductionAsset(house, "Residential Solar", installedRooftopSolar_kW, pvOrientation);
        }
    }

    /**
     * f_addCarsToHouses (Functions.java:4419). amountOfOwnedCars = floor(avgCars=1.1) + leftover-car Bernoulli;
     * per car, EV iff (private parking AND randomTrue(p_ratioEVHousePersonalCars=0.05)) else petroleum. EVs get
     * SIMPLE charging management. Both car types create an engine-side trip tracker (uniform_discr(0,200) +
     * rejection loop) from the household-trips CSV. Only reached when {@link #vehicleMobilityAvailable()} — see
     * the gap note in f_addEnergyAssetsToHouses. Petroleum cars add NO electric load (PETROLEUM carrier).
     */
    private void f_addCarsToHouses(GCHouse house) {
        double probabilityForLeftOverCar = house.p_eigenOprit ? v_probabilityForAdditionalCar_privateParking : v_probabilityForAdditionalCar_publicParking;
        int amountOfOwnedCars = (int) Math.floor(avgc_data.p_avgNrOfCarsPerHouse) + (random.randomTrue(probabilityForLeftOverCar) ? 1 : 0);

        for (int i = 0; i < amountOfOwnedCars; i++) {
            double tripTrackerScaling = 1;
            if (i > 0) {                                                    // 2+ cars: smaller avg travel distance
                tripTrackerScaling *= avgc_data.p_avgAnnualTravelDistanceSecondVSFirstCar_fr;
            }
            if (house.p_eigenOprit) {                                      // oprit -> chance to start with EV
                if (random.randomTrue(avgc_data.p_ratioEVHousePersonalCars)) { // = agent p_shareOfElectricVehicleOwnership
                    J_EAEV ev = chargingStations.f_addElectricVehicle(house, OL_VehicleType.CAR, true, 0, 0);
                    ev.getTripTracker().setAnnualDistance_km(ev.getTripTracker().getAnnualDistance_km() * tripTrackerScaling);
                    if (house.f_getCurrentChargingType() == OL_ChargingAttitude.NONE) {
                        house.f_addChargingManagement(OL_ChargingAttitude.SIMPLE);
                    }
                } else {
                    J_EAFuelVehicle petroleumFuelVehicle = f_addPetroleumFuelVehicle(house, OL_VehicleType.CAR, true, 0);
                    petroleumFuelVehicle.getTripTracker().setAnnualDistance_km(petroleumFuelVehicle.getTripTracker().getAnnualDistance_km() * tripTrackerScaling);
                }
            } else {
                J_EAFuelVehicle petroleumFuelVehicle = f_addPetroleumFuelVehicle(house, OL_VehicleType.CAR, true, 0);
                petroleumFuelVehicle.getTripTracker().setAnnualDistance_km(petroleumFuelVehicle.getTripTracker().getAnnualDistance_km() * tripTrackerScaling);
            }
        }
    }

    /** f_addPetroleumFuelVehicle (Functions.java:1352) -> J_EAFuelVehicle (PETROLEUM_FUEL carrier, no electric
     *  load). CAR consumption = roundToDecimal(uniform(0.7,1.3),2) * p_avgGasolineConsumptionCar_kWhpkm. */
    J_EAFuelVehicle f_addPetroleumFuelVehicle(GridConnection parentGC, OL_VehicleType vehicleType,
                                                      Boolean isDefaultVehicle, double annualTravelDistance_km) {
        double energyConsumption_kWhpkm = 0;
        double vehicleScaling = 1.0;
        switch (vehicleType) {
            case CAR:
                energyConsumption_kWhpkm = Utilities.roundToDecimal(random.uniform(0.7, 1.3), 2) * avgc_data.p_avgGasolineConsumptionCar_kWhpkm;
                break;
            case VAN:
                energyConsumption_kWhpkm = avgc_data.p_avgDieselConsumptionVan_kWhpkm;
                break;
            case TRUCK:
                energyConsumption_kWhpkm = avgc_data.p_avgDieselConsumptionTruck_kWhpkm;
                break;
            default:
                break;
        }
        J_EAFuelVehicle petroleumFuelVehicle = new J_EAFuelVehicle(parentGC, energyConsumption_kWhpkm,
                energyModel.p_timeParameters, vehicleScaling, vehicleType, null, OL_EnergyCarriers.PETROLEUM_FUEL);
        if (!isDefaultVehicle && annualTravelDistance_km > avgc_data.p_minAnnualTravelDistanceSurveyVehicle_km) {
            petroleumFuelVehicle.getTripTracker().setAnnualDistance_km(annualTravelDistance_km);
        } else if (vehicleType == OL_VehicleType.VAN) {
            petroleumFuelVehicle.getTripTracker().setAnnualDistance_km(avgc_data.p_avgAnnualTravelDistanceVan_km);
        }
        return petroleumFuelVehicle;
    }

    /**
     * f_calculateProbabilitiesForAdditionalCar (Functions.java:4453): the two leftover-car probabilities
     * (private/public parking), precomputed once over all house buildings. FAITHFUL BUG kept: on an empty
     * private- or public-parking category the division is by zero -> NaN (not guarded). For Woonwijk both
     * categories are non-empty (mixed PRIVATE_PARKING), so the NaN case does not arise here.
     */
    private void f_calculateProbabilitiesForAdditionalCar(List<Building_data> buildingDataHouses) {
        int totalNumberOfHouses = 0;
        int numberOfHousesPrivateParking = 0;
        for (Building_data houseBuildingData : buildingDataHouses) {
            totalNumberOfHouses++;
            if (houseBuildingData.has_private_parking() != null && houseBuildingData.has_private_parking()) {
                numberOfHousesPrivateParking++;
            }
        }
        int totalCars = Utilities.roundToInt(avgc_data.p_avgNrOfCarsPerHouse * totalNumberOfHouses);
        int numberOfHousesPublicParking = totalNumberOfHouses - numberOfHousesPrivateParking;
        int baseCars = (int) Math.floor(avgc_data.p_avgNrOfCarsPerHouse);
        int leftOverCars = totalCars - baseCars * totalNumberOfHouses;
        int leftOverForPrivateParking = Math.min(leftOverCars, numberOfHousesPrivateParking);
        int leftOverForPublicParking = Math.max(0, leftOverCars - leftOverForPrivateParking);
        v_probabilityForAdditionalCar_privateParking = ((double) leftOverForPrivateParking) / numberOfHousesPrivateParking;
        v_probabilityForAdditionalCar_publicParking = ((double) leftOverForPublicParking) / numberOfHousesPublicParking;
    }

    /** f_estimateEnergyLabel (Functions.java:4976): buildYear -> label (&lt;1980 D, &lt;1996 C, &lt;2008 B, else A). */
    private OL_GridConnectionEnergyLabel f_estimateEnergyLabel(int constructionYear) {
        if (constructionYear < 1980) return OL_GridConnectionEnergyLabel.D;
        else if (constructionYear < 1996) return OL_GridConnectionEnergyLabel.C;
        else if (constructionYear < 2008) return OL_GridConnectionEnergyLabel.B;
        else return OL_GridConnectionEnergyLabel.A;
    }

    // ------------------------------------------------------------------ residential HEAT (Phase 2b)

    /**
     * f_addHeatAssetsToHouses (Functions.java:5006): the residential spaceheating/DHW/cooking attach. NON-PBL
     * branch only — Woonwijk hardcodes {@code use_pbl_data=false}, so {@code house.p_PBLParameters} is always
     * null (the PBL demand-lookup path is deferred with the PBL run; BUSINESSPARK has no houses). Draw order on
     * the shared LoaderRandom stream, BEFORE PV + the car chain (the documented RNG shift): gas
     * [{@code uniform}, only if gasDemand==null] -&gt; residents [{@code uniform_discr(1,5)}] -&gt; cooking
     * [{@code uniform_discr(70,130)}, only if the gas-derived cooking share &le; 0] -&gt; heating prefs
     * [{@code randomTrue}+3-7 draws] -&gt; building model [0-2 {@code uniform}, only on NONE/UNKNOWN insulation]
     * -&gt; DHW [0 draws for Woonwijk, empty pool]. VOID in the source (double return, no return statement).
     * For Woonwijk (all houses HR/GAS + gas non-null) this adds METHANE (gas burner input + gas hob) + HEAT
     * (space heating + hot water), NO electricity.
     */
    private void f_addHeatAssetsToHouses(GCHouse house, Double gasDemand_m3pa, OL_GridConnectionHeatingType heatingType, OL_HouseholdCookingMethod cookingType) {
        // Add building heat model and asset
        double annualNaturalGasConsumption_kwhpa;
        if (gasDemand_m3pa != null) {
            annualNaturalGasConsumption_kwhpa = gasDemand_m3pa * avgc_data.p_gas_kWhpm3;
        } else {
            annualNaturalGasConsumption_kwhpa = random.uniform(avgc_data.p_avgHouseGasConsumption_m3_yr - avgc_data.p_maxAvgHouseGasConsumptionOffset_m3pa,
                    avgc_data.p_avgHouseGasConsumption_m3_yr + avgc_data.p_maxAvgHouseGasConsumptionOffset_m3pa)
                    * avgc_data.p_gas_kWhpm3;
        }

        double spaceHeatingDemand_kwhpa;
        double hotWaterDemand_kWhpa;
        double cookingDemand_kWhpa;
        int numberOfResidents = 0;
        if (house.p_PBLParameters != null) {
            // PBL demand path (f_getPBLObject_* / f_getSpaceHeatingDemand_PBL_kWh / f_getNumberOfResidents_PBL)
            // NOT ported: Woonwijk use_pbl_data=false -> p_PBLParameters always null -> unreachable. Deferred
            // with the PBL run. Fail loudly if a PBL house ever appears.
            throw new UnsupportedOperationException("PBL residential heat path not ported (use_pbl_data=false; p_PBLParameters should be null)");
        } else {
            numberOfResidents = f_estimateHouseNmbrResidents();

            spaceHeatingDemand_kwhpa = annualNaturalGasConsumption_kwhpa * avgc_data.p_avgSpaceHeatingTotalGasConsumptionShare_fr;
            hotWaterDemand_kWhpa = annualNaturalGasConsumption_kwhpa * avgc_data.p_avgDHWTotalGasConsumptionShare_fr;
            cookingDemand_kWhpa = annualNaturalGasConsumption_kwhpa * avgc_data.p_avgCookingTotalGasConsumptionShare_fr;

            if (cookingDemand_kWhpa <= 0) { // If still 0 -> no gas consumption in house, make estimation for cooking
                cookingDemand_kWhpa = f_estimateHouseCookingDemand_kWh();
            }
        }

        // Get the house heating preferences
        J_HeatingPreferences heatingPreferences = f_getHouseHeatingPreferences();

        f_addBuildingHeatModel(house, house.p_floorSurfaceArea_m2, spaceHeatingDemand_kwhpa, heatingPreferences);

        // Add hot water demand
        double maxHotWaterDemand_kW = 0;
        if (hotWaterDemand_kWhpa > 0) {
            maxHotWaterDemand_kW = f_addHotWaterDemand(house, hotWaterDemand_kWhpa, numberOfResidents);
        }

        // Add cooking demand
        if (cookingType == null || cookingType == OL_HouseholdCookingMethod.UNKNOWN) {
            cookingType = avgc_data.p_avgHouseCookingMethod;
        }
        f_addCookingAsset(house, cookingType, cookingDemand_kWhpa);

        // Determine required heating capacity for the heating asset
        double maximalTemperatureDifference_K = 30.0; // Approximation
        double maxHeatOutputPower_kW = house.p_BuildingThermalAsset.getLossFactor_WpK() * maximalTemperatureDifference_K / 1000 + maxHotWaterDemand_kW;

        // Check if heating type is known: Else: take avgc
        if (heatingType == null || heatingType == OL_GridConnectionHeatingType.UNKNOWN) {
            heatingType = avgc_data.p_avgHouseHeatingMethod;
        }

        // Add heating asset
        f_addHeatAsset(house, heatingType, maxHeatOutputPower_kW);

        // Add heating management and set the heating preferences
        house.f_addHeatManagement(heatingType, false);
        house.f_setHeatingPreferences(heatingPreferences);

        // For calibrating AVG data PBL loss factor
        totalSpaceHeatDemand_kwhpa += spaceHeatingDemand_kwhpa;
    }

    /** f_estimateHouseNmbrResidents (Functions.java:5088): uniform_discr(1,5). */
    private int f_estimateHouseNmbrResidents() {
        return random.uniformDiscr(1, 5);
    }

    /** f_estimateHouseCookingDemand_kWh (Functions.java:5094): uniform_discr(70,130) kWh (only when the
     *  gas-derived cooking share is &le; 0 — not hit for Woonwijk, gas is non-null). */
    private double f_estimateHouseCookingDemand_kWh() {
        return random.uniformDiscr(70, 130);
    }

    /**
     * f_getHouseHeatingPreferences (Functions.java:3530): draws {@code randomTrue(0.5)} then 3-7
     * {@code uniform_discr} setpoints across three regimes (morning 50% / all-day 25% / afternoon-evening 25%).
     * Left-to-right operand evaluation preserves the two-draw order of {@code uniform_discr(a,b) +
     * uniform_discr(0,4)/4.0}.
     */
    private J_HeatingPreferences f_getHouseHeatingPreferences() {
        double nightTimeSetPoint_degC = 18;
        double dayTimeSetPoint_degC = 20;
        double startOfDayTime_h = 8;
        double startOfNightTime_h = 23;

        if (random.randomTrue(0.5)) { // 50% kans op ochtend ritme
            nightTimeSetPoint_degC = random.uniformDiscr(12, 18);
            dayTimeSetPoint_degC = random.uniformDiscr(18, 24);
            startOfDayTime_h = random.uniformDiscr(5, 10) + random.uniformDiscr(0, 4) / 4.0;
            startOfNightTime_h = random.uniformDiscr(21, 23);
        } else if (random.randomTrue(0.5)) { // 25% kans op hele dag aan
            nightTimeSetPoint_degC = random.uniformDiscr(18, 21);
            dayTimeSetPoint_degC = nightTimeSetPoint_degC;
            startOfDayTime_h = -1;
            startOfNightTime_h = 25;
        } else { // 25% kans op smiddags/savonds aan
            nightTimeSetPoint_degC = random.uniformDiscr(14, 18);
            dayTimeSetPoint_degC = random.uniformDiscr(18, 24);
            startOfDayTime_h = random.uniformDiscr(14, 16) + random.uniformDiscr(0, 4) / 4.0;
            startOfNightTime_h = random.uniformDiscr(21, 23);
        }

        double maxComfortTemperature_degC = dayTimeSetPoint_degC + 2;
        double windowOpenSetpoint_degC = maxComfortTemperature_degC + 1; // Hardcoded offset of +1, prevents OffPeakHeating extra ventilation
        double minComfortTemperature_degC = dayTimeSetPoint_degC - 2;

        return new J_HeatingPreferences(startOfDayTime_h, startOfNightTime_h, dayTimeSetPoint_degC, nightTimeSetPoint_degC, maxComfortTemperature_degC, minComfortTemperature_degC, windowOpenSetpoint_degC);
    }

    /**
     * f_addBuildingHeatModel (Functions.java:3295): builds {@code parentGC.p_BuildingThermalAsset} (J_EABuilding).
     * Loss factor from heatDemand (when &gt;0, the Woonwijk path — gas non-null) else an insulation-label lookup
     * (NONE/UNKNOWN -&gt; {@code uniform(B,G)}*area); cooldown period from the label (NONE/UNKNOWN -&gt;
     * {@code uniform(B,G)} — hit for the 307/705 UNKNOWN-insulation houses). VOID in the source.
     */
    private void f_addBuildingHeatModel(GridConnection parentGC, double floorArea_m2, Double heatDemand_kwhpa, J_HeatingPreferences heatingPreferences) {
        double maxPowerHeat_kW = 1000;              // high enough not to limit heat transfer; only used in ratio-of-capacity step
        double lossFactor_WpK;
        double initialTemp_degC = heatingPreferences.getCurrentPreferedTemperatureSetpoint_degC(0);
        double buildingCooldownPeriod_hr;
        double heatCapacity_JpK;
        double solarAbsorptionFactor_m2;

        // Determine the heat loss factor based on yearly energy consumption for heating or energyLabel
        if (heatDemand_kwhpa != null && heatDemand_kwhpa > 0) {
            lossFactor_WpK = heatDemand_kwhpa / avgc_data.p_PBL_HeatingLossFactor_fr;
        } else {
            switch (parentGC.p_insulationLabel) {
                case NONE:
                case UNKNOWN:
                    lossFactor_WpK = random.uniform(avgc_data.map_insulationLabel_lossfactorPerFloorSurface_WpKm2.get(OL_GridConnectionInsulationLabel.B), avgc_data.map_insulationLabel_lossfactorPerFloorSurface_WpKm2.get(OL_GridConnectionInsulationLabel.G)) * floorArea_m2;
                    break;
                default:
                    lossFactor_WpK = avgc_data.map_insulationLabel_lossfactorPerFloorSurface_WpKm2.get(parentGC.p_insulationLabel) * floorArea_m2;
            }
        }

        // Determine the solar absorption factor_m2 based on floor surface.
        solarAbsorptionFactor_m2 = floorArea_m2 * avgc_data.p_solarAbsorptionFloorSurfaceScalingFactor_fr;

        // Determine the heat capacity of the building based on a cooldown period
        // Cooldown timescale as approximately 'measured' on an energy label A, free-standing, wooden house.
        // Modern, terraced and stone houses might have longer cooldown timescale. (meaning it can more
        // effectively buffer heat)
        // (original comment on AVGC_data.p_buildingDefaultCooldownTimescale_hr, an agent parameter no AnyLogic
        //  code ever reads - map_insulationLabel_cooldownPeriod_hr below is what the model actually uses.)
        switch (parentGC.p_insulationLabel) {
            case NONE:
            case UNKNOWN:
                buildingCooldownPeriod_hr = random.uniform(avgc_data.map_insulationLabel_cooldownPeriod_hr.get(OL_GridConnectionInsulationLabel.B), avgc_data.map_insulationLabel_cooldownPeriod_hr.get(OL_GridConnectionInsulationLabel.G));
                break;
            default:
                buildingCooldownPeriod_hr = avgc_data.map_insulationLabel_cooldownPeriod_hr.get(parentGC.p_insulationLabel);
        }

        double secondsPerHour = 3600;
        heatCapacity_JpK = lossFactor_WpK * secondsPerHour * buildingCooldownPeriod_hr; // as a function of LossFactor_WpK and cooldownTimescale_h
        parentGC.p_BuildingThermalAsset = new J_EABuilding(parentGC, maxPowerHeat_kW, lossFactor_WpK, energyModel.p_timeParameters, initialTemp_degC, heatCapacity_JpK, solarAbsorptionFactor_m2);
        // Interior/exterior heat buffers left off (source has them commented out).
    }

    /** f_addHotWaterDemand (Functions.java:3278): DHW as a HEAT demand. Pool profile via f_getDHWProfile (null
     *  for Woonwijk -&gt; empty pool) -&gt; the default_house_hot_water_demand_fr J_EAConsumption (HEAT). Returns
     *  peak consumption kW (fed into the heating-asset sizing). double return in the source. */
    private double f_addHotWaterDemand(GridConnection GC, double yearlyHWD_kWh, int numberOfResidents) {
        if (yearlyHWD_kWh <= 0) {
            throw new RuntimeException("Trying to create a DHW asset, without specifying the yearly energy consumption");
        }
        J_ProfilePointer pp = f_getDHWProfile(numberOfResidents);
        if (pp == null) {
            pp = energyModel.f_findProfile("default_house_hot_water_demand_fr");
            J_EAConsumption profile = new J_EAConsumption(GC, OL_EnergyAssetType.HOT_WATER_CONSUMPTION, "default_house_hot_water_demand_fr", yearlyHWD_kWh, OL_EnergyCarriers.HEAT, energyModel.p_timeParameters, pp);
            return profile.getPeakConsumptionPower_kW();
        } else {
            J_EAProfile profile = new J_EAProfile(GC, OL_EnergyCarriers.HEAT, pp, OL_AssetFlowCategories.hotWaterConsumption_kW, energyModel.p_timeParameters);
            return profile.getPeakConsumptionPower_kW();
        }
    }

    /** f_addCookingAsset (Functions.java:3251): GAS -&gt; GAS_HOB/METHANE, ELECTRIC -&gt; ELECTRIC_HOB/ELECTRICITY,
     *  NONE -&gt; no asset. Uses the default_house_cooking_demand_fr profile. VOID in the source. Woonwijk is all
     *  GAS -&gt; METHANE cooking load. */
    private void f_addCookingAsset(GCHouse GC, OL_HouseholdCookingMethod cookingType, double yearlyCookingDemand_kWh) {
        if (cookingType != OL_HouseholdCookingMethod.NONE) {
            if (yearlyCookingDemand_kWh <= 0) {
                throw new RuntimeException("Trying to create a cooking asset, without specifying the yearly energy consumption");
            }

            OL_EnergyAssetType energyAssetType;
            OL_EnergyCarriers energyCarrier;
            if (cookingType == OL_HouseholdCookingMethod.GAS) {
                energyAssetType = OL_EnergyAssetType.GAS_HOB;
                energyCarrier = OL_EnergyCarriers.METHANE;
            } else if (cookingType == OL_HouseholdCookingMethod.ELECTRIC) {
                energyAssetType = OL_EnergyAssetType.ELECTRIC_HOB;
                energyCarrier = OL_EnergyCarriers.ELECTRICITY;
            } else {
                throw new RuntimeException("Unsupported cookingtype found! ( " + cookingType + " )");
            }

            J_ProfilePointer pp = energyModel.f_findProfile("default_house_cooking_demand_fr");
            new J_EAConsumption(GC, energyAssetType, "default_house_cooking_demand_fr", yearlyCookingDemand_kWh, energyCarrier, energyModel.p_timeParameters, pp);
            GC.p_cookingMethod = cookingType;
        }
    }

    /**
     * f_addHeatAsset (Functions.java:2784): the heating conversion asset. Woonwijk is all GAS_BURNER (METHANE
     * -&gt; HEAT). HYBRID/ELECTRIC heat pump + CHP ported verbatim (unexercised in the demos). DISTRICTHEAT and
     * CUSTOM are documented deferrals (need f_createHeatGridNode / f_addCustomHeatAsset — no demo GC uses them).
     * The ctors self-register on the owner GC, so discarded references are faithful. VOID in the source.
     */
    void f_addHeatAsset(GridConnection parentGC, OL_GridConnectionHeatingType heatAssetType, double maxHeatOutputPower_kW) {
        double heatOutputCapacityGasBurner_kW;
        double inputCapacityElectric_kW;
        double efficiency;
        double baseTemperature_degC;
        double outputTemperature_degC;
        OL_AmbientTempType ambientTempType;
        double sourceAssetHeatPower_kW;
        double belowZeroHeatpumpEtaReductionFactor;
        if (parentGC.p_BuildingThermalAsset == null) {
            maxHeatOutputPower_kW = maxHeatOutputPower_kW * 2; // asset capacity twice as high to handle load in other scenarios
        }

        switch (heatAssetType) { // There is always only one heatingType; if there are many assets the type is CUSTOM
            case GAS_BURNER:
                heatOutputCapacityGasBurner_kW = Math.max(avgc_data.p_minGasBurnerOutputCapacity_kW, maxHeatOutputPower_kW);
                new J_EAConversionGasBurner(parentGC, heatOutputCapacityGasBurner_kW, avgc_data.p_avgEfficiencyGasBurner_fr, energyModel.p_timeParameters, 90);
                break;

            case HYBRID_HEATPUMP:
                // Primary heating asset (heat pump)
                inputCapacityElectric_kW = Math.max(avgc_data.p_minHeatpumpElectricCapacity_kW, maxHeatOutputPower_kW / 3);
                efficiency = avgc_data.p_avgEfficiencyHeatpump_fr;
                baseTemperature_degC = energyModel.pp_ambientTemperature_degC.getCurrentValue();
                outputTemperature_degC = avgc_data.p_avgOutputTemperatureHybridHeatpump_degC;
                ambientTempType = OL_AmbientTempType.AMBIENT_AIR;
                sourceAssetHeatPower_kW = 0;
                belowZeroHeatpumpEtaReductionFactor = 1;

                J_EAConversionHeatPump heatPumpHybrid = new J_EAConversionHeatPump(parentGC, inputCapacityElectric_kW, efficiency, energyModel.p_timeParameters, outputTemperature_degC, baseTemperature_degC, sourceAssetHeatPower_kW, belowZeroHeatpumpEtaReductionFactor, ambientTempType);
                energyModel.c_ambientDependentAssets.add(heatPumpHybrid);

                // Secondary heating asset (gas burner)
                heatOutputCapacityGasBurner_kW = Math.max(avgc_data.p_minGasBurnerOutputCapacity_kW, maxHeatOutputPower_kW);
                efficiency = avgc_data.p_avgEfficiencyGasBurner_fr;
                outputTemperature_degC = avgc_data.p_avgOutputTemperatureGasBurner_degC;
                new J_EAConversionGasBurner(parentGC, heatOutputCapacityGasBurner_kW, efficiency, energyModel.p_timeParameters, outputTemperature_degC);
                break;

            case ELECTRIC_HEATPUMP:
                inputCapacityElectric_kW = Math.max(avgc_data.p_minHeatpumpElectricCapacity_kW, maxHeatOutputPower_kW); // could be smaller due to high cop
                efficiency = avgc_data.p_avgEfficiencyHeatpump_fr;
                baseTemperature_degC = energyModel.pp_ambientTemperature_degC.getCurrentValue();
                outputTemperature_degC = avgc_data.p_avgOutputTemperatureElectricHeatpump_degC;
                ambientTempType = OL_AmbientTempType.AMBIENT_AIR;
                sourceAssetHeatPower_kW = 0;
                belowZeroHeatpumpEtaReductionFactor = 1;

                new J_EAConversionHeatPump(parentGC, inputCapacityElectric_kW, efficiency, energyModel.p_timeParameters, outputTemperature_degC, baseTemperature_degC, sourceAssetHeatPower_kW, belowZeroHeatpumpEtaReductionFactor, ambientTempType);
                break;

            case GAS_CHP:
                double outputCapacityElectric_kW = (maxHeatOutputPower_kW / avgc_data.p_avgEfficiencyCHP_thermal_fr) * avgc_data.p_avgEfficiencyCHP_electric_fr;
                outputTemperature_degC = avgc_data.p_avgOutputTemperatureCHP_degC;
                efficiency = avgc_data.p_avgEfficiencyCHP_thermal_fr + avgc_data.p_avgEfficiencyCHP_electric_fr;
                new J_EAConversionGasCHP(parentGC, outputCapacityElectric_kW, maxHeatOutputPower_kW, efficiency, energyModel.p_timeParameters, outputTemperature_degC);
                break;

            case DISTRICTHEAT:
                // Ported-but-unreached: needs f_createHeatGridNode (heat grid-node creation). Deferred (no demo
                // GC uses DISTRICTHEAT). Fail loudly rather than silently mis-model.
                throw new UnsupportedOperationException("DISTRICTHEAT heat asset not ported (f_createHeatGridNode deferred; unreached in both demos)");

            case CUSTOM:
                // Ported-but-unreached: needs f_addCustomHeatAsset (multi-asset custom heating). Deferred.
                throw new UnsupportedOperationException("CUSTOM heat asset not ported (f_addCustomHeatAsset deferred; unreached in both demos)");

            default:
                com.anylogic.engine.Utilities.traceln("HEATING TYPE NOT FOUND FOR GC: " + parentGC);
        }
    }

    /**
     * f_getDHWProfile (Functions.java:5221). Woonwijk's DHW pool is EMPTY: f_setDHWProfile_data is
     * {@code ExcludeFromBuild=true} AND commented out at its only call site in f_readDatabase_Demo_Woonwijk
     * (line 216) — the same faithful-off pattern as CHARGERPROFILES. So {@code map_nrOfResidentsToDHWProfiles_data}
     * is never keyed, and the engine-side {@code map_nrOfResidentsToDHWprofiles} is only ever filled BY the
     * (unreachable) first branch — both stay empty, the source draws NO rng, and returns null so hot water falls
     * back to default_house_hot_water_demand_fr. The pool-hit first branch (loader-map pick +
     * f_createProfilePointer + DHWProfile_data) is deferred as unreachable-while-the-DHW-read-is-disabled; the
     * engine-map branch below is kept verbatim (empty -&gt; skipped).
     */
    private J_ProfilePointer f_getDHWProfile(int numberOfResidents) {
        if (energyModel.map_nrOfResidentsToDHWprofiles.containsKey(numberOfResidents)
                && energyModel.map_nrOfResidentsToDHWprofiles.get(numberOfResidents).size() > 0) {
            List<J_ProfilePointer> assignedProfiles = energyModel.map_nrOfResidentsToDHWprofiles.get(numberOfResidents);
            int randomIndex = random.uniformDiscr(0, assignedProfiles.size() - 1);
            return assignedProfiles.get(randomIndex);
        }
        return null;
    }

    /**
     * Whether per-vehicle trip trackers can be built headless — i.e. the household-trips CSV
     * ({@code energyModel.p_householdTripsCsv}) is a real, loaded file. Since GAP 1 closed (data_Generic
     * fetched, pinned on commit 9cf7c39, and the compat {@code TextFile} became a real reader) this is TRUE on
     * both demos: the house car chain and the charger default-EV branch run. It only goes false on a checkout
     * where data_Generic was never fetched — then those chains are skipped (documented) rather than crashing
     * the engine trip tracker on empty trips.
     */
    boolean vehicleMobilityAvailable() {
        return energyModel.p_householdTripsCsv != null;
    }

    /**
     * Whether a charger-profile pool exists (CHARGERPROFILES table present + decoded). Empty for Woonwijk —
     * and that is FAITHFUL: AnyLogic Woonwijk loads no charger profiles either (f_setChargerProfiles_data is
     * commented out, its model DB has no CHARGERPROFILES table, and data_Generic/ChargerProfile_data.xlsx is an
     * orphan the model never opens). NOTE (corrected 2026-07-14): that does NOT mean Woonwijk chargers carry no
     * load in AnyLogic — the demo also skips the USES_CHARGING_SESSIONS column (bug-compat FALSE, see
     * ZeroDatabase.setChargingstation_data), so AnyLogic routes them into the default-EV branch and G1..G8 DO
     * carry ~54.6 MWh/yr of default-EV load (proven by the RESIDENTIAL_Huidige golden). Loading the xlsx here
     * would still be an UNFAITHFUL improvement. Do NOT flip this gate for Woonwijk.
     */
    boolean chargerProfilesAvailable() {
        return !db.c_chargerProfiles_data.isEmpty() || !energyModel.c_chargerProfiles.isEmpty();
    }

    /** Construct a TextFile from a data_Generic CSV if it exists on disk, else null (gate stays off gracefully). */
    private static TextFile textFileIfPresent(java.nio.file.Path csv) {
        return java.nio.file.Files.exists(csv) ? new TextFile(csv.toString()) : null;
    }

    // ------------------------------------------------------------------ subscope (full model: no filtering)

    List<Chargingstation_data> chargingstationsInSubScope(List<Chargingstation_data> all) { return all; }
    private List<Electrolyser_data> electrolysersInSubScope(List<Electrolyser_data> all) { return all; }
    private List<Battery_data> batteriesInSubScope(List<Battery_data> all) { return all; }
    List<Building_data> buildingsInSubScope(List<Building_data> all) { return all; }

    // ------------------------------------------------------------------ subscope (full model: no filtering)

    private boolean inSubscope(GridNode_data gnd) {
        return true; // subscopesToSimulate empty for BUSINESSPARK -> full model
    }

    private List<Solarfarm_data> solarfarmsInSubScope(List<Solarfarm_data> all) { return all; }
    private List<Windfarm_data> windfarmsInSubScope(List<Windfarm_data> all) { return all; }

    // ------------------------------------------------------------------ helpers

    private GridOperator findGridOperator() {
        return energyModel.pop_gridOperators.stream()
                .filter(p -> p.p_actorID.equals(project.gridOperator().toString()))
                .findFirst().orElse(null);
    }

    private static double[] toArr(List<Double> l) {
        double[] a = new double[l.size()];
        for (int i = 0; i < a.length; i++) a[i] = l.get(i);
        return a;
    }

    /** Hour of year per month (leap year) --> Houdt dit rekening met zomer/winter tijd? */
    // (AVGC_data.monthStartHours_leapYear; a method here because the port needs no mutable array field.)
    private static double[] leapYearMonthStartHours() {
        return new double[]{0, 744, 1440, 2184, 2904, 3648, 4368, 5112, 5856, 6576, 7320, 8040, 8784};
    }
}
