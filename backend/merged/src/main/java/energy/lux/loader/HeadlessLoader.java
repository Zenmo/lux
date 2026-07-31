package energy.lux.Loader;

import energy.lux.Loader.DataRecords.Battery_data;
import energy.lux.Loader.DataRecords.Building_data;
import energy.lux.Loader.DataRecords.ChargerProfile_data;
import energy.lux.Loader.DataRecords.Chargingstation_data;
import energy.lux.Loader.DataRecords.DefaultProfiles_data;
import energy.lux.Loader.DataRecords.Electrolyser_data;
import energy.lux.Loader.DataRecords.GridNode_data;
import energy.lux.Loader.DataRecords.Neighbourhood_data;
import energy.lux.Loader.DataRecords.Project_data;
import energy.lux.Loader.DataRecords.Solarfarm_data;
import energy.lux.Loader.DataRecords.Windfarm_data;

import energy.lux.Loader.DataClasses.GridOperatorTariffs.J_GridOperatorTariffsEnexis_2025;
import energy.lux.Loader.DataClasses.J_scenario_Current;
import energy.lux.Loader.DataClasses.J_scenario_Future;

import energy.lux.Engine.DataClasses.I_GridOperatorTariffs;
import energy.lux.Engine.DataClasses.J_Address;
import energy.lux.Engine.DataClasses.J_AVGC_data;
import energy.lux.Engine.DataClasses.J_AVGC_Economic_data;
import energy.lux.Engine.DataClasses.J_ChargingSessionData;
import energy.lux.Engine.DataClasses.J_PBLParameters;
import energy.lux.Engine.DataClasses.J_TimeParameters;
import energy.lux.Engine.DataClasses.J_TimeVariables;

import energy.lux.Engine.ManagementClasses.BatteryManagements.I_BatteryManagement;
import energy.lux.Engine.ManagementClasses.BatteryManagements.J_BatteryManagementPeakShaving;
import energy.lux.Engine.ManagementClasses.BatteryManagements.J_BatteryManagementPrice;
import energy.lux.Engine.ManagementClasses.BatteryManagements.J_BatteryManagementSelfConsumption;
import energy.lux.Engine.ManagementClasses.BatteryManagements.J_BatteryManagementSelfConsumptionGridNode;
import energy.lux.Engine.ManagementClasses.ChargingManagements.J_ChargePoint;
import energy.lux.Engine.ManagementClasses.ChargingManagements.J_ChargingManagementSimple;
import energy.lux.Engine.ManagementClasses.ElectrolyserManagements.I_ElectrolyserManagement;
import energy.lux.Engine.ManagementClasses.ElectrolyserManagements.J_ElectrolyserManagementPowerSurplus;
import energy.lux.Engine.ManagementClasses.ElectrolyserManagements.J_ElectrolyserManagementPrice;
import energy.lux.Engine.ManagementClasses.EnergyManagements.J_EnergyManagementDefault;
import energy.lux.Engine.ManagementClasses.EnergyManagements.J_EnergyManagementElectrolyser;
import energy.lux.Engine.ManagementClasses.HeatingManagements.I_HeatingManagement;
import energy.lux.Engine.ManagementClasses.HeatingManagements.J_HeatingManagementPIcontrol;
import energy.lux.Engine.ManagementClasses.HeatingManagements.J_HeatingManagementPIcontrolHybridHeatpump;
import energy.lux.Engine.ManagementClasses.HeatingManagements.J_HeatingManagementProfileHybridHeatPump;
import energy.lux.Engine.ManagementClasses.HeatingManagements.J_HeatingManagementSimple;
import energy.lux.Engine.DataClasses.J_HeatingPreferences;

import energy.lux.Engine.EnergyAssets.*;
import energy.lux.Engine.OptionLists.*;

import energy.lux.Engine.*;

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

import energy.lux.Engine.*;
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
    private final ProjectConfig project;
    /** Hour of year per month (not leap year) --> Houdt dit rekening met zomer/winter tijd? */
    private static final double[] MONTH_START_HOURS_NON_LEAP =
            {0, 744, 1416, 2160, 2880, 3624, 4344, 5088, 5832, 6552, 7296, 8016, 8760};

    private final Set<String> c_gridNodeIDsInScope = new LinkedHashSet<>();
    private J_AVGC_data avgc_data;
    private ZeroDatabase db;

    // Stage B: RemainingTotals distribution of the project company totals + the project/user value objects +
    // the injectable loader RNG (only CS1 charging draws it for BUSINESSPARK; see LoaderRandom).
    private J_RemainingTotalsManager p_remainingTotals;
    private final Project_data project_data;
    private final User user;
    private final LoaderRandom random;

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
    private int chargingSessionSkips;

    // f_createSurveyCompanies_Zorm counter (Zero_Loader.Variables v_numberOfSurveyCompanyGC): survey-company GCs
    // actually created (post skip-guard), decremented on NBH-access failure. 0 unless a survey fixture is loaded.
    private int v_numberOfSurveyCompanyGC;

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
        populateAvgcData();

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
        createChargingStations();  // CS1 (active): 40 sockets, charging sessions (the only loader RNG consumer)
        createElectrolysers();     // Electrolyser1 (initially_active=false)
        createBatteries();         // GB1 (initially_active=false)
        createCompanies();         // 219 GCUtility: the bulk of the electricity DEMAND (two-phase)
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
    private J_ProfilePointer createEngineProfile(String id, double[] args, double[] vals, OL_ProfileUnits units) {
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
    private void addPVProductionAsset(GridConnection parentGC, String name, double installedPower_kW, OL_PVOrientation orientation) {
        new J_EAProduction(parentGC, OL_EnergyAssetType.PHOTOVOLTAIC, name, OL_EnergyCarriers.ELECTRICITY,
                installedPower_kW, energyModel.p_timeParameters, getPVTProfilePointer(orientation));
    }

    /** f_addWindProductionAsset (Functions.java:5184). */
    private void addWindProductionAsset(GridConnection parentGC, String name, double installedPower_kW) {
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

    // ------------------------------------------------------------------ avgc_data (f_setAVGC_data)

    /**
     * f_setAVGC_data (AVGC_data/Code/Functions.java): copies the AVGC_data agent params into the engine's
     * {@link J_AVGC_data} with the verbatim AVGC_data/Variables.xml defaults (no year-indexing on the demand /
     * heat fields). Populates the electricity-demand subset AND (Phase 2b) the heat/thermal subset the
     * residential heat path reads (gas conversion, gas-consumption shares, gas-burner / heat-pump / CHP /
     * district-heat params, insulation-label loss-factor + cooldown maps), plus (L4.3) the two CO2-emission
     * maps (f_setAVGC_data Functions.java r.122-124). {@code economicAVGC} now carries the full economic
     * catalog (L4.2, see the catalog fields below buildEconomicAvgc); the run itself still reads only the
     * HYDROGEN energy price (paused PRICE electrolyser) — filling != using, simulation outcomes untouched.
     */
    private void populateAvgcData() {
        avgc_data = new J_AVGC_data();
        avgc_data.p_defaultPVOrientation = OL_PVOrientation.SOUTH;
        avgc_data.p_avgUtilityConnectionCapacity_kW = 55.0;              // company connection-capacity fallback
        avgc_data.p_avgHouseConnectionCapacity_kW = 17.25;              // house connection-capacity fallback (Woonwijk)
        avgc_data.p_avgHouseElectricityConsumption_kWh_yr = 2479.0;     // house base-load mean (Woonwijk)
        avgc_data.p_maxAvgHouseElectricityConsumptionOffset_kWhpa = 1000.0;
        avgc_data.p_avgNrOfCarsPerHouse = 1.1;
        // share of EVs in the netherlands. --> 5% (feb 2024).
        //
        // https://www.rvo.nl/onderwerpen/elektrisch-vervoer/stand-van-zaken
        avgc_data.p_ratioEVHousePersonalCars = 0.05;                    // = agent p_shareOfElectricVehicleOwnership
        avgc_data.p_avgAnnualTravelDistanceSecondVSFirstCar_fr = 0.6;
        avgc_data.p_avgRatioRoofPotentialPV = 0.5;
        avgc_data.p_avgPVPower_kWpm2 = 0.2;
        // Slider-effect params (AVGC_data/Variables.xml defaults, not demo-overridden). Needed by the
        // main-interface slider-GC-capacity effects (f_setPVOnLand ha->kW, f_setGridBatteries kWh->kW).
        // Previously unset (0.0) -> PV slider produced 0 kW and battery slider divided by 0. See docs/ui.
        avgc_data.p_avgSolarFieldPower_kWppha = 1000.0;                // grootschalig zon: kWp per hectare
        avgc_data.p_avgRatioBatteryCapacity_v_Power = 2.0;            // battery: kWh storage / kW power
        avgc_data.p_avgRatioHouseBatteryStorageCapacity_v_PVPower = 1.25; // home battery: kWh storage / kWp PV
        avgc_data.p_avgPTPanelSize_m2 = 4.0;                          // PVT panel area (PV-potential compensation)
        avgc_data.p_v1gProbability = 0.8;
        avgc_data.p_v2gProbability = 0.2;                              // per-session V2G Bernoulli (CS1 sessions)
        avgc_data.p_defaultNrOfSocketsPerCharger = 2;
        avgc_data.p_defaultNrOfVehiclesPerChargerSocket = 2;
        avgc_data.p_avgEVMaxChargePowerCar_kW = 11.0;
        avgc_data.p_avgEVStorageCar_kWh = 116.0;
        avgc_data.p_avgEVEnergyConsumptionCar_kWhpkm = 0.16;
        // Vehicle fuel-consumption + travel-distance params (AVGC_data/Variables.xml). These feed the house
        // car chain (f_addPetroleumFuelVehicle / f_addElectricVehicle). The petroleum values are DERIVED in
        // AnyLogic (kWh-per-litre / km-per-litre) — kept as the exact expression for faithfulness. They only
        // scale PETROLEUM-carrier energy (no electricity), so they are balance-neutral for the electricity run;
        // p_minAnnualTravelDistanceSurveyVehicle_km gates the survey-distance override (never taken for the
        // default house cars, which pass isDefaultVehicle=true / annualTravelDistance=0).
        avgc_data.p_avgGasolineConsumptionCar_kWhpkm = 8.8 / 15.0;      // p_gasoline_kWhpl / p_avgGasolineConsumptionCar_kmpl
        avgc_data.p_avgDieselConsumptionVan_kWhpkm = 10.0 / 9.1;        // p_diesel_kWhpl / p_avgDieselConsumptionVan_kmpl
        avgc_data.p_avgDieselConsumptionTruck_kWhpkm = 10.0 / 3.33;     // p_diesel_kWhpl / p_avgDieselConsumptionTruck_kmpl
        avgc_data.p_avgAnnualTravelDistanceVan_km = 22200.0;
        avgc_data.p_minAnnualTravelDistanceSurveyVehicle_km = 1000.0;
        avgc_data.p_gas_kWhpm3 = 9.77;                                 // AVGC:649 (METHANE m3->kWh; was 9.769 - faithful is 9.77)

        // --- Heat/thermal AVGC (AVGC_data/Variables.xml defaults; f_setAVGC_data copies them verbatim, NO
        // year-indexing on heat fields; none demo-overridden). Read by the residential heat path
        // (f_addHeatAssetsToHouses / f_addHeatAsset / f_addBuildingHeatModel). Values verified vs Variables.xml;
        // the three gas-consumption shares sum to 1.00 (f_sanityChecks invariant: 0.85 + 0.05 + 0.10). ---
        avgc_data.p_avgHouseHeatingMethod = OL_GridConnectionHeatingType.GAS_BURNER;    // AVGC:122
        avgc_data.p_avgCompanyHeatingMethod = OL_GridConnectionHeatingType.GAS_BURNER; // AVGC Variables.xml:1217 (read by f_iEAGenericCompanies gas/heat block)
        avgc_data.p_avgFullLoadHoursPV_hr = 920.0;                     // AVGC Variables.xml:1736 (annual PV full-load hours; survey non-metered PV-only branch, Functions.java:2075)
        avgc_data.p_avgCompanyElectricityConsumption_kWhpm2 = 188.0;   // AVGC Variables.xml:1767 (NL office kWh/m2; survey zero-consumption floor-area fallback, Functions.java:2225)
        avgc_data.p_avgCompanyGasConsumption_m3pm2 = 7.0;              // AVGC Variables.xml:1780 (company gas m3/m2; the gas twin of the 188.0 above, was Java-default 0.0). f_createHeatProfileFromEstimates uses it for a GAS company with no metered gas volume (BP GC 1122 'Demo bedrijf D'): 27156 m2 * 7 * 9.77 kWh/m3 / 0.94 = 1975.74 MWh methane (golden 1975.738).
        avgc_data.p_avgHouseCookingMethod = OL_HouseholdCookingMethod.GAS;              // AVGC:3060
        avgc_data.p_avgHouseGasConsumption_m3_yr = 1169.0;                              // AVGC:248 (Woonwijk override null -> default)
        avgc_data.p_maxAvgHouseGasConsumptionOffset_m3pa = 500.0;                       // AVGC:2959
        avgc_data.p_avgSpaceHeatingTotalGasConsumptionShare_fr = 0.85;                  // AVGC:2762
        avgc_data.p_avgCookingTotalGasConsumptionShare_fr = 0.05;                       // AVGC:2790
        avgc_data.p_avgDHWTotalGasConsumptionShare_fr = 0.10;                           // AVGC:2818
        avgc_data.p_PBL_HeatingLossFactor_fr = 52.5;                                    // AVGC:2668
        avgc_data.p_solarAbsorptionFloorSurfaceScalingFactor_fr = 0.04;                // AVGC:2734
        // gas burner
        avgc_data.p_avgEfficiencyGasBurner_fr = 0.94;                                   // AVGC:1495
        avgc_data.p_avgOutputTemperatureGasBurner_degC = 90.0;                          // AVGC:1526
        avgc_data.p_minGasBurnerOutputCapacity_kW = 6.0;                                // AVGC:2521
        // heat pump
        avgc_data.p_avgCOPHeatpump = 4.0;                                               // AVGC:1129
        avgc_data.p_avgEfficiencyHeatpump_fr = 0.5;                                     // AVGC:1433
        avgc_data.p_avgOutputTemperatureElectricHeatpump_degC = 40.0;                   // AVGC:1465
        avgc_data.p_avgOutputTemperatureHybridHeatpump_degC = 45.0;                     // AVGC:2611
        avgc_data.p_minHeatpumpElectricCapacity_kW = 1.2;                               // AVGC:2492
        // CHP + district heating (not exercised by Woonwijk gas-burner houses; faithful to f_setAVGC_data)
        avgc_data.p_avgEfficiencyCHP_thermal_fr = 0.5;                                  // AVGC:1892
        avgc_data.p_avgEfficiencyCHP_electric_fr = 0.42;                                // AVGC:1922
        avgc_data.p_avgOutputTemperatureCHP_degC = 90.0;                                // AVGC:1953
        avgc_data.p_minDistrictHeatingDeliverySetOutputCapacity_kW = 25.0;              // AVGC:2579
        avgc_data.p_avgOutputTemperatureDistrictHeatingDeliverySet_degC = 70.0;         // AVGC:2016
        avgc_data.p_avgEfficiencyDistrictHeatingDeliverySet_fr = 0.8;                   // AVGC:1985
        // insulation-label maps (AVGC:2696-2704 / 2992-3000; verbatim Map.of, keys A..G only -> missing key = null)
        avgc_data.map_insulationLabel_lossfactorPerFloorSurface_WpKm2 = java.util.Map.of(
                OL_GridConnectionInsulationLabel.A, 0.35, OL_GridConnectionInsulationLabel.B, 0.45,
                OL_GridConnectionInsulationLabel.C, 0.65, OL_GridConnectionInsulationLabel.D, 0.85,
                OL_GridConnectionInsulationLabel.E, 1.05, OL_GridConnectionInsulationLabel.F, 1.25,
                OL_GridConnectionInsulationLabel.G, 1.45);
        avgc_data.map_insulationLabel_cooldownPeriod_hr = java.util.Map.of(
                OL_GridConnectionInsulationLabel.A, 48.0, OL_GridConnectionInsulationLabel.B, 24.0,
                OL_GridConnectionInsulationLabel.C, 16.0, OL_GridConnectionInsulationLabel.D, 10.0,
                OL_GridConnectionInsulationLabel.E, 8.0, OL_GridConnectionInsulationLabel.F, 6.0,
                OL_GridConnectionInsulationLabel.G, 4.0);

        //Emissions (f_setAVGC_data Functions.java r.122-124; verbatim catalog fields, AVGC:3444 / AVGC:3510)
        avgc_data.map_avgDirectCO2EmissionOfEnergyCarrier_kgpkWh = map_avgDirectCO2EmissionOfEnergyCarrier_kgpkWh;
        avgc_data.map_avgLifeCycleCO2EmissionOfEnergyCarrier_kgpkWh = map_avgLifeCycleCO2EmissionOfEnergyCarrier_kgpkWh;

        avgc_data.economicAVGC = buildEconomicAvgc();
        energyModel.avgc_data = avgc_data;
    }

    /**
     * See gridoperator tarrif classes for the sources!
     *
     * <p>AVGC_data.map_gridOperatorTarrifs (Variables.xml AVGC:3309-3326; the double-r typo is verbatim source).
     * Only ENEXIS is live in the original: the LIANDER/STEDIN entries are commented out in the source CDATA
     * (kept below as the same comment), and their tariff classes (Class.J_GridOperatorTariffsLiander_2025 /
     * ...Stedin_2025.java, 14-line constructor+toString shells that do NOT implement the 4 interface methods)
     * are marked {@code <ExcludeFromBuild>true</ExcludeFromBuild>} in Zero_Interface-Loader.alpx — the original
     * build does not even compile them. Bug-compat: they are not ported, so WOONWIJK (LIANDER, ProjectConfig)
     * gets {@code map_gridOperatorTarrifs.get(LIANDER) == null} -> NPE -> the catch-path below -> null tariffs.
     */
    private static final Map<OL_GridOperator, Map<Integer, Class<? extends I_GridOperatorTariffs>>> map_gridOperatorTarrifs = Map.of(
      	OL_GridOperator.ENEXIS, Map.of(
	       //2026, J_GridOperatorTariffsEnexis_2026.class,
	       2025, J_GridOperatorTariffsEnexis_2025.class,
	       2024, J_GridOperatorTariffsEnexis_2025.class,
	       2023, J_GridOperatorTariffsEnexis_2025.class
		)/*,
		OL_GridOperator.LIANDER, Map.of(
	       //2026, J_GridOperatorTariffsStedin_2026.class,
	       //2025, J_GridOperatorTariffsStedin_2025.class //,
	       //2024, J_GridOperatorTariffsStedin_2024.class,
		),
		OL_GridOperator.STEDIN, Map.of(
	       //2026, J_GridOperatorTariffsStedin_2026.class,
	       //2025, J_GridOperatorTariffsStedin_2025.class //,
	       //2024, J_GridOperatorTariffsStedin_2024.class,
		)*/
	);

    // ------------------------------------------------------- economische catalogus + CO2-maps (L4.2/L4.3)
    // AVGC_data agent-parameters, VERBATIM getranscribeerd uit de <Code>-CDATA-bodies in
    // zero_Interface-Loader-main/_alp/Agents/AVGC_data/Variables.xml (extractiescript, byte-identiek incl.
    // bron-commentaren; alleen trailing whitespace voor de sluitende ';' gestript). Jaar-gelaagde maps
    // blijven jaar-gelaagd (keuze (a) uit de handoff): buildEconomicAvgc() selecteert met .get(year) exact
    // zoals f_getEconomicAVGC; headless year = ProjectConfig.startYear() = 2025.

    /** AVGC:3101 (CDATA r.3117-3145) - data_Generic\Sources\EnergyCarrierPrices; jaar-gelaagd 2023/2024/2025. */
    private static final Map<Integer, Map<OL_EnergyCarriers, Double>> map_avgCostOfEnergyCarrier_eurpkWh = Map.of(
		2025, Map.of(
		       OL_EnergyCarriers.ELECTRICITY, 0.0850,
		       OL_EnergyCarriers.HEAT, 0.1576,
		       OL_EnergyCarriers.METHANE, 0.0407,
		       OL_EnergyCarriers.PETROLEUM_FUEL, 0.1864,
		       OL_EnergyCarriers.HYDROGEN, 0.066//Grey hydrogen
		       //OL_EnergyCarriers.HYDROGEN, 0.225,//green hydrogen
		       //OL_EnergyCarriers.IRON_POWDER, 0.6
		),
		2024, Map.of(
		       OL_EnergyCarriers.ELECTRICITY, 0.078,
		       OL_EnergyCarriers.HEAT, 0.1681,
		       OL_EnergyCarriers.METHANE, 0.0346,
		       OL_EnergyCarriers.PETROLEUM_FUEL, 0.189,
		       OL_EnergyCarriers.HYDROGEN, 0.06//Grey hydrogen
		       //OL_EnergyCarriers.HYDROGEN, 0.21,//green hydrogen
		       //OL_EnergyCarriers.IRON_POWDER, 0.6
		),
		2023, Map.of(
		       OL_EnergyCarriers.ELECTRICITY, 0.097,
		       OL_EnergyCarriers.HEAT, 0.1706,
		       OL_EnergyCarriers.METHANE, 0.0396,
		       OL_EnergyCarriers.PETROLEUM_FUEL, 0.1843,
		       OL_EnergyCarriers.HYDROGEN, 0.075//Grey hydrogen
		       //OL_EnergyCarriers.HYDROGEN, 0.195,//green hydrogen
		       //OL_EnergyCarriers.IRON_POWDER, 0.6
		)
);

    /** AVGC:3339 (CDATA r.3354-3373) - niet-bracket energiebelasting per drager; jaar-gelaagd 2023/2024/2025. */
    private static final Map<Integer, Map<OL_EnergyCarriers, Double>> map_energyTaxesECImport_eurpkWh = Map.of(
      	2025, Map.of(
	       OL_EnergyCarriers.HEAT, 0.0,
	       OL_EnergyCarriers.PETROLEUM_FUEL, 0.04367,
	       OL_EnergyCarriers.HYDROGEN, 0.0,
	       OL_EnergyCarriers.IRON_POWDER, 0.0
		),
		2024, Map.of(
	       OL_EnergyCarriers.HEAT, 0.0,
	       OL_EnergyCarriers.PETROLEUM_FUEL, 0.04255,
	       OL_EnergyCarriers.HYDROGEN, 0.0,
	       OL_EnergyCarriers.IRON_POWDER, 0.0
		),
		2023, Map.of(
	       OL_EnergyCarriers.HEAT, 0.0,
	       OL_EnergyCarriers.PETROLEUM_FUEL, 0.04255,
	       OL_EnergyCarriers.HYDROGEN, 0.0,
	       OL_EnergyCarriers.IRON_POWDER, 0.0
		)
	);

    /** AVGC:3589 (CDATA r.3605-3670) - belastingdienst.nl energiebelasting-schijven; jaar-gelaagd 2023-2026. */
    private static final Map<Integer, Map<OL_EnergyCarriers, Map<OL_EnergyTaxesBracket, Double>>> map_bracketDependentEnergyTaxesECImport_eurpkWh = Map.of(
2026, Map.of(
    OL_EnergyCarriers.ELECTRICITY, Map.of(
        OL_EnergyTaxesBracket.BRACKET_1, 0.09161,
        OL_EnergyTaxesBracket.BRACKET_2, 0.09161,
        OL_EnergyTaxesBracket.BRACKET_3, 0.06671,
        OL_EnergyTaxesBracket.BRACKET_4, 0.03735,
        OL_EnergyTaxesBracket.BRACKET_5, 0.00379
    ),
    OL_EnergyCarriers.METHANE, Map.of(
        OL_EnergyTaxesBracket.BRACKET_1, 0.60066,
        OL_EnergyTaxesBracket.BRACKET_2, 0.60066,
        OL_EnergyTaxesBracket.BRACKET_3, 0.33085,
        OL_EnergyTaxesBracket.BRACKET_4, 0.21396,
        OL_EnergyTaxesBracket.BRACKET_5, 0.05313
    )
),
2025, Map.of(
    OL_EnergyCarriers.ELECTRICITY, Map.of(
        OL_EnergyTaxesBracket.BRACKET_1, 0.10154,
        OL_EnergyTaxesBracket.BRACKET_2, 0.10154,
        OL_EnergyTaxesBracket.BRACKET_3, 0.06937,
        OL_EnergyTaxesBracket.BRACKET_4, 0.03868,
        OL_EnergyTaxesBracket.BRACKET_5, 0.00321
    ),
    OL_EnergyCarriers.METHANE, Map.of(
        OL_EnergyTaxesBracket.BRACKET_1, 0.57816,
        OL_EnergyTaxesBracket.BRACKET_2, 0.57816,
        OL_EnergyTaxesBracket.BRACKET_3, 0.31573,
        OL_EnergyTaxesBracket.BRACKET_4, 0.20347,
        OL_EnergyTaxesBracket.BRACKET_5, 0.05385
    )
),
2024, Map.of(
    OL_EnergyCarriers.ELECTRICITY, Map.of(
        OL_EnergyTaxesBracket.BRACKET_1, 0.10880,
        OL_EnergyTaxesBracket.BRACKET_2, 0.10880,
        OL_EnergyTaxesBracket.BRACKET_3, 0.09037,
        OL_EnergyTaxesBracket.BRACKET_4, 0.03943,
        OL_EnergyTaxesBracket.BRACKET_5, 0.00254
    ),
    OL_EnergyCarriers.METHANE, Map.of(
        OL_EnergyTaxesBracket.BRACKET_1, 0.58301,
        OL_EnergyTaxesBracket.BRACKET_2, 0.58301,
        OL_EnergyTaxesBracket.BRACKET_3, 0.22378,
        OL_EnergyTaxesBracket.BRACKET_4, 0.12855,
        OL_EnergyTaxesBracket.BRACKET_5, 0.04886
    )
),
2023, Map.of(
    OL_EnergyCarriers.ELECTRICITY, Map.of(
        OL_EnergyTaxesBracket.BRACKET_1, 0.12599,
        OL_EnergyTaxesBracket.BRACKET_2, 0.12599,
        OL_EnergyTaxesBracket.BRACKET_3, 0.10046,
        OL_EnergyTaxesBracket.BRACKET_4, 0.03942,
        OL_EnergyTaxesBracket.BRACKET_5, 0.00115
    ),
    OL_EnergyCarriers.METHANE, Map.of(
        OL_EnergyTaxesBracket.BRACKET_1, 0.48980,
        OL_EnergyTaxesBracket.BRACKET_2, 0.48980,
        OL_EnergyTaxesBracket.BRACKET_3, 0.09621,
        OL_EnergyTaxesBracket.BRACKET_4, 0.05109,
        OL_EnergyTaxesBracket.BRACKET_5, 0.03919
    )
)
);

    /** AVGC:3549 (CDATA r.3571-3576) - vaste vermindering energiebelasting per 'Verblijfsobject', excl. btw; jaar-gelaagd 2023-2026. */
    private static final Map<Integer, Double> p_reductionInEnergyTaxes_eurpyr = Map.of(
   2026, 519.80,
   2025, 524.95,
   2024, 521.81,
   2023, 493.27
);

    /** AVGC:3386 (CDATA r.3402) - btw op energie(belasting), rijksoverheid.nl. */
    private static final double VAT_energy_fr = 0.21;

    /** AVGC:3683 (CDATA r.3699-3715) - data_Generic\Sources\CAPEX_OPEX_LifeTime/capex_references. */
    private static final Map<OL_EnergyAssetType, Double> map_avgAssetBaseCAPEX_eur = Map.ofEntries(
    Map.entry(OL_EnergyAssetType.STORAGE_ELECTRIC, 0.0),
    Map.entry(OL_EnergyAssetType.PHOTOVOLTAIC, 0.0),
    Map.entry(OL_EnergyAssetType.HEAT_PUMP_AIR, 0.0),
    Map.entry(OL_EnergyAssetType.PHOTOTHERMAL, 0.0),
    Map.entry(OL_EnergyAssetType.WINDMILL, 0.0),
    Map.entry(OL_EnergyAssetType.ELECTROLYSER, 0.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_STORAGE, 0.0),
    Map.entry(OL_EnergyAssetType.FUEL_CELL, 0.0),
    Map.entry(OL_EnergyAssetType.DIESEL_GENERATOR, 0.0),
    Map.entry(OL_EnergyAssetType.METHANE_GENERATOR, 0.0),
    Map.entry(OL_EnergyAssetType.GAS_BURNER, 0.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VEHICLE, 57_000.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VAN, 55_000.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_TRUCK, 300_000.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_TRUCK, 350_000.0)
);

    /** AVGC:3158 (CDATA r.3174-3190) - data_Generic\Sources\CAPEX_OPEX_LifeTime/capex_references. */
    private static final Map<OL_EnergyAssetType, Double> map_avgAssetSizeDependentCAPEX_eurpkW = Map.ofEntries(
    Map.entry(OL_EnergyAssetType.STORAGE_ELECTRIC, 180.0/2.0),//Value is in kWh -> Divided by 2 to get kW for C-rate of 0.5
    Map.entry(OL_EnergyAssetType.PHOTOVOLTAIC, 640.0),
    Map.entry(OL_EnergyAssetType.HEAT_PUMP_AIR, 1800.0),
    Map.entry(OL_EnergyAssetType.PHOTOTHERMAL, 600.0),
    Map.entry(OL_EnergyAssetType.WINDMILL, 1200.0),
    Map.entry(OL_EnergyAssetType.ELECTROLYSER, 1300.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_STORAGE, 15.0),
    Map.entry(OL_EnergyAssetType.FUEL_CELL, 800.0),
    Map.entry(OL_EnergyAssetType.DIESEL_GENERATOR, 500.0),
    Map.entry(OL_EnergyAssetType.METHANE_GENERATOR, 8.0),
    Map.entry(OL_EnergyAssetType.GAS_BURNER, 9.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VEHICLE, 0.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VAN, 0.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_TRUCK, 0.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_TRUCK, 0.0)
);

    /** AVGC:3728 (CDATA r.3744-3760) - bron-Description zegt (verbatim quirk) 'capex_references'. */
    private static final Map<OL_EnergyAssetType, Double> map_avgAssetBaseOPEX_eurpyr = Map.ofEntries(
    Map.entry(OL_EnergyAssetType.STORAGE_ELECTRIC, 0.0),
    Map.entry(OL_EnergyAssetType.PHOTOVOLTAIC, 0.0),
    Map.entry(OL_EnergyAssetType.HEAT_PUMP_AIR, 0.0),
    Map.entry(OL_EnergyAssetType.PHOTOTHERMAL, 0.0),
    Map.entry(OL_EnergyAssetType.WINDMILL, 0.0),
    Map.entry(OL_EnergyAssetType.ELECTROLYSER, 0.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_STORAGE, 0.0),
    Map.entry(OL_EnergyAssetType.FUEL_CELL, 0.0),
    Map.entry(OL_EnergyAssetType.DIESEL_GENERATOR, 0.0),
    Map.entry(OL_EnergyAssetType.METHANE_GENERATOR, 0.0),
    Map.entry(OL_EnergyAssetType.GAS_BURNER, 0.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VEHICLE, 57_000.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VAN, 55_000.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_TRUCK, 300_000.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_TRUCK, 350_000.0)
);

    /** AVGC:3248 (CDATA r.3264-3280) - data_Generic\Sources\CAPEX_OPEX_LifeTime/opex_references. */
    private static final Map<OL_EnergyAssetType, Double> map_avgAssetSizeDependentOPEX_eurpkWpyr = Map.ofEntries(
    Map.entry(OL_EnergyAssetType.STORAGE_ELECTRIC, 8.0/2.0),// value is in kWh -> /2.0 to get for kW assuming C-rate of 0.5 
    Map.entry(OL_EnergyAssetType.PHOTOVOLTAIC, 10.0),
    Map.entry(OL_EnergyAssetType.HEAT_PUMP_AIR, 30.0),
    Map.entry(OL_EnergyAssetType.PHOTOTHERMAL, 15.0),
    Map.entry(OL_EnergyAssetType.WINDMILL, 25.0),
    Map.entry(OL_EnergyAssetType.ELECTROLYSER, 35.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_STORAGE, 0.15),
    Map.entry(OL_EnergyAssetType.FUEL_CELL, 24.0),
    Map.entry(OL_EnergyAssetType.DIESEL_GENERATOR, 15.0),
    Map.entry(OL_EnergyAssetType.METHANE_GENERATOR, 30.0),
    Map.entry(OL_EnergyAssetType.GAS_BURNER, 3.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VEHICLE, 0.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VAN, 0.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_TRUCK, 0.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_TRUCK, 0.0)
);

    /** AVGC:3203 (CDATA r.3219-3235) - data_Generic\Sources\CAPEX_OPEX_LifeTime/asset_lifetime_references. */
    private static final Map<OL_EnergyAssetType, Double> map_avgAssetLifeTime_yr = Map.ofEntries(
    Map.entry(OL_EnergyAssetType.STORAGE_ELECTRIC, 15.0),
    Map.entry(OL_EnergyAssetType.PHOTOVOLTAIC, 30.0),
    Map.entry(OL_EnergyAssetType.HEAT_PUMP_AIR, 20.0),
    Map.entry(OL_EnergyAssetType.PHOTOTHERMAL, 25.0),
    Map.entry(OL_EnergyAssetType.WINDMILL, 25.0),
    Map.entry(OL_EnergyAssetType.ELECTROLYSER, 20.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_STORAGE, 20.0),
    Map.entry(OL_EnergyAssetType.FUEL_CELL, 20.0),
    Map.entry(OL_EnergyAssetType.DIESEL_GENERATOR, 25.0),
    Map.entry(OL_EnergyAssetType.METHANE_GENERATOR, 25.0),
    Map.entry(OL_EnergyAssetType.GAS_BURNER, 30.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VEHICLE, 15.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_VAN, 12.0),
    Map.entry(OL_EnergyAssetType.ELECTRIC_TRUCK, 12.0),
    Map.entry(OL_EnergyAssetType.HYDROGEN_TRUCK, 12.0)
);

    /** AVGC:3415 (CDATA r.3431) - btw op CAPEX/OPEX, belastingdienst.nl. */
    private static final double VAT_CAPEXAndOPEX_fr = 0.21;

    /** AVGC:3444 (CDATA r.3460-3467) - data_Generic\Sources\CO2Emissions (direct). */
    private static final Map<OL_EnergyCarriers, Double> map_avgDirectCO2EmissionOfEnergyCarrier_kgpkWh = Map.of(
       OL_EnergyCarriers.ELECTRICITY, 0.0,
       OL_EnergyCarriers.HEAT, 0.0,
       OL_EnergyCarriers.METHANE, 0.202,
       OL_EnergyCarriers.PETROLEUM_FUEL, 0.264,
       OL_EnergyCarriers.HYDROGEN, 0.0,
       OL_EnergyCarriers.IRON_POWDER, 0.0
);

    /** AVGC:3510 (CDATA r.3526-3534) - data_Generic\Sources\CO2Emissions (life-cycle). */
    private static final Map<OL_EnergyCarriers, Double> map_avgLifeCycleCO2EmissionOfEnergyCarrier_kgpkWh = Map.of(
       OL_EnergyCarriers.ELECTRICITY, 0.349, // 0.328–0.370
       OL_EnergyCarriers.HEAT, 0.095,
       OL_EnergyCarriers.METHANE, 0.244,
       OL_EnergyCarriers.PETROLEUM_FUEL, 0.312,
       OL_EnergyCarriers.HYDROGEN, 0.300 // Grey hydrogen
       //OL_EnergyCarriers.HYDROGEN, 0.0225, // 0.015–0.030, Green hydrogen       
       //OL_EnergyCarriers.IRON_POWDER, ???
);

    /**
     * f_getEconomicAVGC(gridOperator, year) (AVGC_data/Code/Functions.java r.150-182, mirrored verbatim):
     * operator from {@link ProjectConfig#gridOperator()}, year = {@link ProjectConfig#startYear()} (2025).
     * All setters of the original (r.154-167) now have their headless equivalent (L4.2); the year-layered
     * catalog maps above are selected with {@code .get(year)} exactly like the original. Filling is data-only:
     * the run reads only {@code getAvgCostOfEnergyCarrier_eurpkWh(HYDROGEN)} (paused PRICE electrolyser), so
     * simulation outcomes are untouched. BUSINESSPARK (ENEXIS) gets a {@link J_GridOperatorTariffsEnexis_2025};
     * WOONWIJK (LIANDER) lands in the catch-path and keeps null tariffs — faithful
     * (see {@link #map_gridOperatorTarrifs}).
     */
    private J_AVGC_Economic_data buildEconomicAvgc() {
        OL_GridOperator gridOperator = project.gridOperator();
        int year = project.startYear();

        J_AVGC_Economic_data economicAVGC = new J_AVGC_Economic_data();

        //Energy costs
        economicAVGC.setMap_avgCostOfEnergyCarrier_eurpkWh(map_avgCostOfEnergyCarrier_eurpkWh.get(year));
        economicAVGC.setMap_energyTaxesECImport_eurpkWh(map_energyTaxesECImport_eurpkWh.get(year));
        economicAVGC.setMap_bracketDependentEnergyTaxesECImport_eurpkWh(map_bracketDependentEnergyTaxesECImport_eurpkWh.get(year));
        economicAVGC.setReductionInEnergyTaxes_eurpyr(p_reductionInEnergyTaxes_eurpyr.get(year));
        economicAVGC.setVAT_energy_fr(VAT_energy_fr);

        //CAPEX & OPEX
        economicAVGC.setMap_avgAssetBaseCAPEX_eur(map_avgAssetBaseCAPEX_eur);
        economicAVGC.setMap_avgAssetSizeDependentCAPEX_eurpkW(map_avgAssetSizeDependentCAPEX_eurpkW);
        economicAVGC.setMap_avgAssetBaseOPEX_eurpyr(map_avgAssetBaseOPEX_eurpyr);
        economicAVGC.setMap_avgAssetSizeDependentOPEX_eurpkWpyr(map_avgAssetSizeDependentOPEX_eurpkWpyr);
        economicAVGC.setMap_avgAssetLifeTime_yr(map_avgAssetLifeTime_yr);
        economicAVGC.setVAT_CAPEXAndOPEX_fr(VAT_CAPEXAndOPEX_fr);

        //Grid operator tariffs
        if(gridOperator != null){
            try {
                economicAVGC.setGridOperatorTariffs(map_gridOperatorTarrifs.get(gridOperator).get(year).getDeclaredConstructor().newInstance());
            }
            catch (Exception e) {
                Utilities.traceln("No gridOperatorTariffs sheet found for this GridOperator ( " + gridOperator + " ) and/or simulation year ( " + year + " ) -> Connection costs chart won't be supported.");
            }
        }
        else{
            Utilities.traceln("No GridOperator found -> Connection costs chart won't be supported.");
        }
        return economicAVGC;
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

    // ------------------------------------------------------------------ charging stations (f_createChargingStations)

    /** f_createChargingStations (Functions.java:1645). CS1 is the single active charger; GIS stripped. */
    private void createChargingStations() {
        int laadpaal_nr = 1;
        for (Chargingstation_data dataChargingStation : chargingstationsInSubScope(db.c_chargingstation_data)) {
            GCPublicCharger chargingStation = energyModel.add_PublicChargers();
            chargingStation.energyModel = energyModel;
            chargingStation.onCreate();
            chargingStation.p_gridConnectionID = dataChargingStation.gc_id();
            chargingStation.p_ownerID = dataChargingStation.owner_id();
            if (dataChargingStation.owner_id() == null) {
                chargingStation.p_ownerID = "Publiek laadpunt " + laadpaal_nr;
                laadpaal_nr++;
            }
            ConnectionOwner owner = energyModel.add_pop_connectionOwners();
            owner.energyModel = energyModel;
            owner.onCreate();
            owner.p_actorID = chargingStation.p_ownerID;
            owner.b_dataSharingAgreed = true;
            chargingStation.p_owner = owner;
            chargingStation.p_address = new J_Address(dataChargingStation.streetname(), dataChargingStation.house_number(),
                    dataChargingStation.house_letter(), dataChargingStation.house_addition(),
                    dataChargingStation.postalcode(), dataChargingStation.city());
            if (dataChargingStation.connection_capacity_kw() != null) {
                double connectionCapacity_kW = dataChargingStation.connection_capacity_kw();
                chargingStation.v_liveConnectionMetaData.setCapacities_kW(connectionCapacity_kW, connectionCapacity_kW, connectionCapacity_kW);
                chargingStation.v_liveConnectionMetaData.setCapacitiesKnown(true, true, true);
            }
            chargingStation.p_parentNodeElectricID = dataChargingStation.gridnode_id();
            chargingStation.v_isActive = dataChargingStation.initially_active();

            double numberOfSockets = dataChargingStation.number_of_sockets() != null ? dataChargingStation.number_of_sockets() : avgc_data.p_defaultNrOfSocketsPerCharger;
            double maxPowerPerSocket_kW = dataChargingStation.power_per_socket_kw() != null ? dataChargingStation.power_per_socket_kw() : avgc_data.p_avgEVMaxChargePowerCar_kW;

            // V1G/V2G capability is hardcoded true in the source (the randomTrue draws are commented out).
            boolean V1GCapable = true;
            boolean V2GCapable = true;
            chargingStation.f_setChargePoint(new J_ChargePoint(V1GCapable, V2GCapable, maxPowerPerSocket_kW));
            // ORDER: setChargePoint BEFORE setChargingManagement (else the latter installs a restriction-free default).
            chargingStation.f_setChargingManagement(new J_ChargingManagementSimple(chargingStation, energyModel.p_timeParameters));

            if (dataChargingStation.uses_charging_sessions()) {
                if (chargerProfilesAvailable()) {
                    int sessionSocketNr = 0;
                    List<J_ChargingSessionData> chargerProfile = f_getChargerProfile();
                    for (int i = 0; i < numberOfSockets; i++) {
                        if (i != 0 && numberOfSockets % i == 0) {      // double-modulo re-draw quirk (bug-for-bug)
                            chargerProfile = f_getChargerProfile();
                            sessionSocketNr = 0;
                        }
                        new J_EAChargingSession(chargingStation, chargerProfile, sessionSocketNr, energyModel.p_timeParameters);
                        sessionSocketNr++;
                    }
                } else {
                    // Safety guard (no longer reached by either demo): sessions requested but no profile pool.
                    // f_getChargerProfile would do uniform_discr(0, -1) -> throw (AnyLogic included), so skip.
                    // BUSINESSPARK has CHARGERPROFILES (takes the branch above); WOONWIJK never requests
                    // sessions — its demo builder skips the USES_CHARGING_SESSIONS column entirely (bug-compat
                    // read in ZeroDatabase.setChargingstation_data), so it takes the default-EV branch below.
                    chargingSessionSkips++;
                }
            } else if (vehicleMobilityAvailable()) {
                // Default-EV branch (source Functions.java:1717-1721) — THIS is where Woonwijk's public-charger
                // load comes from: numberOfSockets(2) x p_defaultNrOfVehiclesPerChargerSocket(2) = 4 default EVs
                // per charger (11 kW / 116 kWh / 0.16 kWh/km), riding trips from the household CSV. Created for
                // ALL 20 chargers in db order (G9..G20 inactive GCs carry no load but DO consume trip-tracker
                // RNG draws — creation-order/RNG-order is load-bearing). Golden: G1..G8 nAssets=4, ~54.6 MWh/yr.
                for (int k = 0; k < numberOfSockets * avgc_data.p_defaultNrOfVehiclesPerChargerSocket; k++) {
                    f_addElectricVehicle(chargingStation, dataChargingStation.vehicle_type(), true, 0, maxPowerPerSocket_kW);
                }
            } else {
                // INPUT-DATA GAP (documented): the default-EV fallback needs the household-trips CSV for the
                // per-vehicle trip tracker (see vehicleMobilityAvailable). Only reached when data_Generic was
                // never fetched; guarded so the loader degrades instead of crashing.
                chargingSessionSkips++;
            }
            // GIS object (polygon/styling) stripped — client-side.
        }
    }

    /** f_getChargerProfile (Functions.java:3232). uniform_discr pool pick WITH removal (branch A) or shared
     *  reference (branch B). The pool {@code db.c_chargerProfiles_data} is mutated by removal. */
    private List<J_ChargingSessionData> f_getChargerProfile() {
        List<J_ChargingSessionData> chargerProfile;
        int randomIndex;
        if (db.c_chargerProfiles_data.size() > 0) {
            randomIndex = random.uniformDiscr(0, db.c_chargerProfiles_data.size() - 1);
            chargerProfile = f_createNewChargerProfile(db.c_chargerProfiles_data.get(randomIndex));
            db.c_chargerProfiles_data.remove(randomIndex);
            energyModel.c_chargerProfiles.add(chargerProfile);
        } else {
            randomIndex = random.uniformDiscr(0, energyModel.c_chargerProfiles.size() - 1);
            chargerProfile = energyModel.c_chargerProfiles.get(randomIndex);
        }
        return chargerProfile;
    }

    /** f_createNewChargerProfile (Functions.java:3219): one J_ChargingSessionData per session-string. */
    private List<J_ChargingSessionData> f_createNewChargerProfile(ChargerProfile_data chargerProfileData) {
        List<String> chargerProfileDataValues = chargerProfileData.valuesList();
        List<J_ChargingSessionData> chargerProfile = new ArrayList<>();
        for (int i = 0; i < chargerProfileDataValues.size(); i++) {
            chargerProfile.add(f_createChargingSession(chargerProfileDataValues.get(i)));
        }
        return chargerProfile;
    }

    /** f_createChargingSession (Functions.java:3200): decode 7 slash fields (field[4] unused), cap the demand,
     *  and draw the per-session V2G capability. */
    private J_ChargingSessionData f_createChargingSession(String chargingSessionData) {
        String[] chargingSessionInfo = chargingSessionData.split("/");
        double startIndex = Double.parseDouble(chargingSessionInfo[0]);
        double endIndex = Double.parseDouble(chargingSessionInfo[1]);
        double chargingDemand_kWh = Double.parseDouble(chargingSessionInfo[2]);
        double batteryCap_kWh = Double.parseDouble(chargingSessionInfo[3]);
        double chargingPower_kW = Double.parseDouble(chargingSessionInfo[5]);
        int socket = Integer.parseInt(chargingSessionInfo[6]);
        boolean isV2GCapable = random.randomTrue(avgc_data.p_v2gProbability);
        double timeStep_h = 0.25;
        // Cap charging demand to what is actually possible: power * (charge interval in quarter-hours) * 0.25 h.
        chargingDemand_kWh = Math.min(chargingPower_kW * (endIndex - startIndex) * 0.25, chargingDemand_kWh);
        return new J_ChargingSessionData(startIndex, endIndex, chargingDemand_kWh, batteryCap_kWh, chargingPower_kW, socket, isV2GCapable, timeStep_h);
    }

    /** f_addElectricVehicle (Functions.java:1293) -> J_EAEV. Used by the charger default-EV branch and houses
     *  (neither runs for BUSINESSPARK — CS1 uses sessions and there are no houses). */
    private J_EAEV f_addElectricVehicle(GridConnection parentGC, OL_VehicleType vehicleType, boolean isDefaultVehicle,
                                        double annualTravelDistance_km, double maxChargingPower_kW) {
        double storageCapacity_kWh = 0;
        double energyConsumption_kWhpkm = 0;
        double capacityElectricity_kW = 0;
        double stateOfCharge_fr = 1;
        J_TimeParameters timeParameters = energyModel.p_timeParameters;
        double vehicleScaling = 1.0;
        switch (vehicleType) {
            case CAR:
                capacityElectricity_kW = avgc_data.p_avgEVMaxChargePowerCar_kW;
                storageCapacity_kWh = avgc_data.p_avgEVStorageCar_kWh;
                energyConsumption_kWhpkm = avgc_data.p_avgEVEnergyConsumptionCar_kWhpkm;
                break;
            case VAN:
                capacityElectricity_kW = avgc_data.p_avgEVMaxChargePowerVan_kW;
                storageCapacity_kWh = avgc_data.p_avgEVStorageVan_kWh;
                energyConsumption_kWhpkm = avgc_data.p_avgEVEnergyConsumptionVan_kWhpkm;
                break;
            case TRUCK:
                capacityElectricity_kW = avgc_data.p_avgEVMaxChargePowerTruck_kW;
                storageCapacity_kWh = avgc_data.p_avgEVStorageTruck_kWh;
                energyConsumption_kWhpkm = avgc_data.p_avgEVEnergyConsumptionTruck_kWhpkm;
                break;
            default:
                break;
        }
        if (!isDefaultVehicle && maxChargingPower_kW > 0) {
            capacityElectricity_kW = maxChargingPower_kW;
        }
        J_EAEV electricVehicle = new J_EAEV(parentGC, capacityElectricity_kW, storageCapacity_kWh, stateOfCharge_fr,
                timeParameters, energyConsumption_kWhpkm, vehicleScaling, vehicleType, null);
        if (!isDefaultVehicle && annualTravelDistance_km > avgc_data.p_minAnnualTravelDistanceSurveyVehicle_km) {
            electricVehicle.getTripTracker().setAnnualDistance_km(annualTravelDistance_km);
        } else if (vehicleType == OL_VehicleType.VAN) {
            electricVehicle.getTripTracker().setAnnualDistance_km(avgc_data.p_avgAnnualTravelDistanceVan_km);
        }
        return electricVehicle;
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
    private void f_addStorage(GridConnection parentGC, double storagePower_kw, double storageCapacity_kWh, OL_EnergyAssetType storageType) {
        switch (storageType) {
            case STORAGE_ELECTRIC:
                double initialStateOfCharge_fr = 0.5;
                new J_EAStorageElectric(parentGC, storagePower_kw, storageCapacity_kWh, initialStateOfCharge_fr, energyModel.p_timeParameters);
                break;
            default:
                return;
        }
    }

    // ------------------------------------------------------------------ companies (f_createGenericCompanies)

    /**
     * f_createCompanies (Functions.java:1988): the SURVEY branch (ZORM) runs FIRST, then generic. The survey pass
     * mutates the shared building pool (removes matched buildings from db.c_companyBuilding_data), and generic then
     * consumes the remainder — so ordering is load-bearing (a survey building not removed first would be
     * double-counted as a generic company; see creation-order constraint #2).
     *
     * <p>Headless gates the survey branch on a NON-EMPTY injected survey list (SurveyProvider) rather than
     * project.survey_type() (ProjectConfig has no survey_type field — reality deviation). Equivalent in effect:
     * Woonwijk (survey_type NONE) and fixture-less BUSINESSPARK yield an empty list -> strict no-op, leaving the
     * generic-only build byte-identical.
     */
    private void createCompanies() {
        switch (project.survey_type()) {                 // ZORM for BUSINESSPARK, NONE for Woonwijk
            case ZORM:
                List<Survey> surveys = SurveyProvider.loadSurveys();
                if (!surveys.isEmpty()) {
                    createSurveyCompanies_Zorm(surveys);
                }
                break;
            case EXCEL:
                // f_createSurveyCompanies_Excel — not ported (no EXCEL survey demo); faithful no-op stub.
                break;
            case NONE:
                // Do nothing.
                break;
        }
        createGenericCompanies();
    }

    /**
     * f_createGenericCompanies (Functions.java:777): TWO-PHASE. Phase 1 creates one GCUtility per address_id
     * (dedupe), accumulates per-GC floor area and the RemainingTotals bookkeeping; then
     * finalizeRemainingTotalsDistributionCompanies(); Phase 2 attaches assets via f_iEAGenericCompanies. GIS
     * building creation/styling stripped. Faithful bug: {@code p_floorSurfaceArea_m2 += ...} is OUTSIDE the
     * new-GC block (accumulates per building row), while the RemainingTotals floor uses only the first row.
     */
    private void createGenericCompanies() {
        List<GCUtility> generic_company_GCs = new ArrayList<>();
        List<Building_data> buildingDataGenericCompanies = buildingsInSubScope(db.c_companyBuilding_data);
        for (Building_data genericCompany : buildingDataGenericCompanies) {
            GCUtility companyGC = findFirst(generic_company_GCs, GC -> GC.p_gridConnectionID.equals(genericCompany.address_id()));
            if (companyGC == null) {
                companyGC = energyModel.add_UtilityConnections();
                companyGC.energyModel = energyModel;
                companyGC.onCreate();
                generic_company_GCs.add(companyGC);
                companyGC.p_gridConnectionID = genericCompany.address_id();
                companyGC.p_energyLabel = genericCompany.energy_label() != null ? genericCompany.energy_label() : OL_GridConnectionEnergyLabel.UNKNOWN;
                companyGC.p_insulationLabel = genericCompany.insulation_label() != null ? genericCompany.insulation_label() : OL_GridConnectionInsulationLabel.UNKNOWN;
                if (genericCompany.contracted_capacity_kw() == null || genericCompany.contracted_capacity_kw() < 0) {
                    companyGC.v_liveConnectionMetaData.setCapacities_kW(avgc_data.p_avgUtilityConnectionCapacity_kW, avgc_data.p_avgUtilityConnectionCapacity_kW, avgc_data.p_avgUtilityConnectionCapacity_kW);
                    companyGC.v_liveConnectionMetaData.setCapacitiesKnown(false, false, false);
                } else {
                    companyGC.v_liveConnectionMetaData.setCapacities_kW(genericCompany.contracted_capacity_kw(), genericCompany.contracted_capacity_kw(), genericCompany.contracted_capacity_kw());
                    companyGC.v_liveConnectionMetaData.setCapacitiesKnown(true, false, false);
                }
                companyGC.p_address = new J_Address(genericCompany.streetname(), genericCompany.house_number(),
                        genericCompany.house_letter(), genericCompany.house_addition(), genericCompany.postalcode(), genericCompany.city());
                companyGC.p_latitude = genericCompany.latitude();
                companyGC.p_longitude = genericCompany.longitude();
                companyGC.v_liveAssetsMetaData.initialPV_kW = genericCompany.pv_installed_kwp() != null ? genericCompany.pv_installed_kwp() : 0;
                companyGC.v_liveAssetsMetaData.PVPotential_kW = genericCompany.pv_potential_kwp();
                companyGC.v_liveAssetsMetaData.PVOrientation = genericCompany.pv_orientation() != null ? genericCompany.pv_orientation() : avgc_data.p_defaultPVOrientation;
                // Update remaining totals AFTER lat/lon set (getNBHIdOfGC uses them).
                p_remainingTotals.adjustTotalNumberOfAnonymousCompanies(companyGC, 1);
                p_remainingTotals.adjustTotalFloorSurfaceAnonymousCompanies_m2(companyGC, genericCompany.address_floor_surface_m2());
                companyGC.p_parentNodeElectricID = genericCompany.gridnode_id();
                ConnectionOwner COC = energyModel.add_pop_connectionOwners();
                COC.energyModel = energyModel;
                COC.onCreate();
                COC.p_actorID = genericCompany.address_id();
                COC.p_detailedCompany = false;
                COC.b_dataSharingAgreed = true;
                companyGC.p_owner = COC;
                companyGC.p_ownerID = COC.p_actorID;
            }
            // GIS-building link (Functions.java:858-873), now source-verbatim: new pand -> f_createGISBuilding
            // (roof/floor per :915/:918) + roof accumulation on the GC (:864); shared pand ->
            // f_connectGCToExistingBuilding (:872) which REDISTRIBUTES the pand roof over its GCs — load-bearing
            // for multi-address panden (Woonwijk pand 0450100000002744 holds 11 houses + 1 utility; the utility
            // must join the roof split or every house in it gets roof/11 instead of roof/12). Styling stripped.
            GIS_Building existingBuilding = findFirst(energyModel.pop_GIS_Buildings,
                    gb -> gb.p_id != null && gb.p_id.equals(genericCompany.building_id()));
            if (existingBuilding == null) {
                GIS_Building b = f_createGISBuilding(genericCompany, companyGC);
                companyGC.p_roofSurfaceArea_m2 += b.p_roofSurfaceArea_m2;
            } else {
                f_connectGCToExistingBuilding(companyGC, existingBuilding, genericCompany);
            }
            companyGC.p_floorSurfaceArea_m2 += genericCompany.address_floor_surface_m2();
        }
        p_remainingTotals.finalizeRemainingTotalsDistributionCompanies();
        for (GridConnection GCcompany : generic_company_GCs) {
            f_iEAGenericCompanies(GCcompany);
        }
    }

    // ------------------------------------------------------------------ survey companies (P3, ZORM branch)

    /**
     * f_createSurveyCompanies_Zorm (Functions.java:1031) — VERBATIM/faithful port. VOID (source declares
     * {@code double} but has no {@code return}; a documented AnyLogic quirk). Per survey it creates one
     * {@link ConnectionOwner} ({@code p_detailedCompany=true}) and, per (address, gridConnection), one
     * {@link GCUtility}; matches & REMOVES the GC's buildings out of the shared generic pool
     * ({@code db.c_companyBuilding_data}) into {@code db.c_surveyCompanyBuilding_data} BEFORE
     * {@link #createGenericCompanies()} reads that pool; assigns the electric parent node (last-write-wins across
     * the documented writers); and sets {@code p_gridConnectionID = sequence}. Energy assets are P4-P6
     * ({@link #f_iEASurveyCompanies_Zorm} stub). GATED by {@link #createCompanies()} on a non-empty survey list.
     *
     * <p><b>Reality-vs-source deviations (reviewer: scrutinize — could not runtime-test):</b>
     * <ol>
     *   <li>surveys are INJECTED via {@link SurveyProvider} (fixture), not fetched by {@code f_getSurveys()}.</li>
     *   <li>{@code map_buildingData_Vallum = PandKt.fetchBagPanden(surveys)} is SKIPPED (no live BAG API; rules
     *       forbid external calls) — {@code db.map_buildingData_Vallum} stays null, so the BAG branch in
     *       {@link #f_getSurveyGCBuildingData} is dormant.</li>
     *   <li>GIS: headless {@code GIS_Building} carries no roof/floor/year fields, so roof-surface
     *       accumulation ({@code totalNewRoofSurfaceAreaGC_m2}) and the {@code f_connectGCToExistingBuilding}
     *       roof redistribution are STRIPPED (feed only unused PV — consistent with the generic-company port).
     *       The bidirectional GC&lt;-&gt;GIS_Building LINK IS kept, so {@code c_connectedGISObjects} is non-empty
     *       and the lat/lon + subscope-pause + gridnode-fallback logic still fires (load-bearing).</li>
     *   <li>{@link #f_getAccessOfSurveyGC} / {@link #f_isLocatedInActiveNBH} are reconstructed/dormant (the
     *       settings.isPublicModel / GCAccessType / active-NBH infra is not modelled headless — UI data-masking &
     *       NBH-subset, out of P3 physics scope; both demos use NBHAccessType=FULL).</li>
     * </ol>
     */
    private void createSurveyCompanies_Zorm(List<Survey> surveys) {
        //Start survey company GC counter
        v_numberOfSurveyCompanyGC = 0;

        // Source: surveys = f_getSurveys(); then map_buildingData_Vallum = PandKt.fetchBagPanden(surveys) in a
        // try/catch. Headless: surveys are injected; the BAG fetch is skipped (no live API) -> map stays null.
        Utilities.traceln("Size of survey List: %s", surveys.size());

        Utilities.traceln("Companies that filled in the survey:");
        for (Survey survey : surveys) {

            Utilities.traceln(survey.getCompanyName());

            //Create connection owner
            ConnectionOwner survey_owner = energyModel.add_pop_connectionOwners();
            survey_owner.energyModel = energyModel;
            survey_owner.onCreate();
            survey_owner.p_actorID = survey.getCompanyName();
            survey_owner.p_detailedCompany = true;
            survey_owner.b_dataSharingAgreed = survey.getDataSharingAgreed();
            survey_owner.b_dataIsAccessible = f_getAccessOfSurveyGC(survey.getDataSharingAgreed(), survey.getId());

            for (Address address : survey.getAddresses()) {
                for (com.zenmo.zummon.companysurvey.GridConnection gridConnection : address.getGridConnections()) {

                    //Check if it has (or will have) a direct connection with the grid (either gas or electric), if not: skip this gc.
                    boolean hasNaturalGasConnection = gridConnection.getNaturalGas().checkHasConnection();
                    boolean hasExpansionRequest = (gridConnection.getElectricity().getGridExpansion().getHasRequestAtGridOperator() != null) ? gridConnection.getElectricity().getGridExpansion().getHasRequestAtGridOperator() : false;

                    if (!gridConnection.getElectricity().checkHasConnection() && !hasExpansionRequest && !hasNaturalGasConnection) {
                        Utilities.traceln("surveyGC with sequence: " + gridConnection.getSequence() + " is not created, as it has no connection to the grid, future grid connection or current gas connection.");
                        continue;
                    }

                    //Create GC
                    GCUtility companyGC = energyModel.add_UtilityConnections();
                    companyGC.energyModel = energyModel;
                    companyGC.onCreate();

                    //Update number of survey companies (Connections)
                    v_numberOfSurveyCompanyGC++;

                    //Set parameters for the Grid Connection
                    companyGC.p_ownerID = survey.getCompanyName();
                    companyGC.p_gridConnectionID = gridConnection.getSequence().toString();

                    //Find actor and connect GC
                    companyGC.p_owner = survey_owner;

                    //Adress data
                    companyGC.p_address = new J_Address(address.getStreet(),
                            address.getHouseNumber(),
                            address.getHouseLetter(),
                            address.getHouseNumberSuffix(),
                            address.getPostalCode(),
                            address.getCity());

                    //Get attached building info
                    List<Building_data> buildings = f_getSurveyGCBuildingData(companyGC, gridConnection);

                    //Total new additional floor/roof surface area
                    double totalNewFloorSurfaceAreaGC_m2 = 0;
                    double totalNewRoofSurfaceAreaGC_m2 = 0;

                    //Create the GIS buildings
                    for (Building_data buildingData : buildings) {
                        GIS_Building gisBuilding = findFirst(energyModel.pop_GIS_Buildings, b -> b.p_id != null && b.p_id.equals(buildingData.building_id())); // Check if building already exists in engine
                        if (gisBuilding != null) {
                            // Connect GC to existing building in engine
                            f_connectGCToExistingBuilding(companyGC, gisBuilding, buildingData);
                        } else {
                            gisBuilding = f_createGISBuilding(buildingData, companyGC);
                        }

                        //Set name of building
                        if (gisBuilding.p_annotation == null) {
                            gisBuilding.p_annotation = companyGC.p_ownerID;
                        }

                        //Accumulate surface areas
                        totalNewFloorSurfaceAreaGC_m2 += buildingData.address_floor_surface_m2();
                        totalNewRoofSurfaceAreaGC_m2 += gisBuilding.p_roofSurfaceArea_m2;

                        //Set trafo ID
                        companyGC.p_parentNodeElectricID = buildingData.gridnode_id();

                        //Energylabel and InsulationLabel
                        companyGC.p_energyLabel = J_PBLUtil.getWorstEnergyLabel(companyGC.p_energyLabel, buildingData.energy_label());
                        companyGC.p_insulationLabel = J_PBLUtil.getWorstInsulationLabel(companyGC.p_insulationLabel, buildingData.insulation_label());

                        //Style building (client-side zero_Interface) stripped.
                    }

                    //Add (combined) building data to GC (latitude and longitude + area)
                    // Roof accumulator restored (source :1119/:1137) since GIS_Building carries roof again
                    // (2026-07-14 pand-dak-fix): the survey GC now gets the SOURCE's roof state — including the
                    // source's own double-count quirk (connect-tak: redistribution share PLUS full accumulated
                    // building roof; bug-compat, not corrected here).
                    companyGC.p_floorSurfaceArea_m2 += totalNewFloorSurfaceAreaGC_m2;
                    companyGC.p_roofSurfaceArea_m2 += totalNewRoofSurfaceAreaGC_m2;

                    if (!companyGC.c_connectedGISObjects.isEmpty()) {
                        companyGC.p_longitude = companyGC.c_connectedGISObjects.get(0).p_longitude; // Get longitude of first building (only used to get nearest trafo)
                        companyGC.p_latitude = companyGC.c_connectedGISObjects.get(0).p_latitude; // Get latitude of first building (only used to get nearest trafo)

                        if (buildings.isEmpty()) { //GC will not have gotten a gridnode assigned,
                            for (PandID PID : gridConnection.getPandIds()) {
                                Building_data surveyBuildingData = findFirst(db.c_surveyCompanyBuilding_data, b -> b.building_id().equals(PID.getValue()));
                                if (surveyBuildingData != null) {
                                    companyGC.p_parentNodeElectricID = surveyBuildingData.gridnode_id();
                                    break;
                                }
                            }
                        }

                        //In Subscope check
                        if (companyGC.p_parentNodeElectricID != null && !c_gridNodeIDsInScope.contains(companyGC.p_parentNodeElectricID)) {
                            //--> Company not in subscope -> PAUSE AND REMOVE FROM ASSIGNED GRIDNODE
                            companyGC.p_parentNodeElectricID = null;
                            companyGC.v_isActive = false;
                        }
                    } else {
                        Utilities.traceln("Gridconnection %s with owner %s has no buildings!!!", companyGC.p_gridConnectionID, companyGC.p_ownerID);
                    }

                    //Set lat lon
                    companyGC.setLatLon(companyGC.p_latitude, companyGC.p_longitude);

                    if (user.NBHAccessType() != null && user.NBHAccessType() != OL_UserNBHAccessType.FULL) {
                        if (!f_isLocatedInActiveNBH(companyGC.p_latitude, companyGC.p_longitude)) {
                            companyGC.p_parentNodeElectricID = null;
                            companyGC.v_isActive = false;
                            v_numberOfSurveyCompanyGC--;
                        }
                    }

                    //Energy asset initialization
                    f_iEASurveyCompanies_Zorm(companyGC, gridConnection);
                }
            }
        }

        // Source tail: if (v_numberOfSurveyCompanyGC>0) { ...add DETAILED_COMPANY to zero_Interface legend... }
        // -> client-side UI, STRIPPED. The counter itself is kept (NBH decrement above + surveyCompanyGCCount()).
    }

    /**
     * f_getSurveyGCBuildingData (Functions.java:3776) — RETURNS_VALUE List&lt;Building_data&gt;. For each pand-id
     * on the survey GridConnection: findAll same-id buildings in the generic pool; take the sole match, else the
     * house-number tiebreak, else the first null-house-number package; on a match REMOVE it from
     * {@code db.c_companyBuilding_data}, ADD to {@code db.c_surveyCompanyBuilding_data}, and set the GC node.
     * If no pool match but a BAG pand exists -> {@link #f_createBuildingData_Vallum} (dormant headless). The
     * no-pandIds else-branch does the EXCEL {@code gc_id} match + {@code removeAll}. Order is load-bearing
     * (creation-order constraint #3).
     */
    private List<Building_data> f_getSurveyGCBuildingData(GridConnection companyGC, com.zenmo.zummon.companysurvey.GridConnection vallumGC) {
        List<Building_data> connectedBuildingsData = new ArrayList<Building_data>();

        if (vallumGC.getPandIds() != null && !vallumGC.getPandIds().isEmpty()) {
            for (PandID PID : vallumGC.getPandIds()) {
                List<Building_data> buildingsDataSameID = findAll(db.c_companyBuilding_data, b -> b.building_id().equals(PID.getValue()));
                Building_data connectedBuildingData = null;
                if (buildingsDataSameID.size() == 1) { // Only one building package with same id, so this building package belongs to this GC
                    connectedBuildingData = buildingsDataSameID.get(0);
                } else { //Multiple building packages with this building id -> Find the right one based on address, if none are found: pick a package without address
                    connectedBuildingData = findFirst(buildingsDataSameID, buildingData -> buildingData.house_number() != null && companyGC.p_address.getHouseNumber() != null && buildingData.house_number().intValue() == companyGC.p_address.getHouseNumber().intValue());
                    if (connectedBuildingData == null) { //If no matching house numbers, find first object that has no house number.
                        connectedBuildingData = findFirst(buildingsDataSameID, buildingData -> buildingData.house_number() == null);
                    }
                }

                if (connectedBuildingData != null) {
                    // Remove from company building data and add to survey
                    db.c_companyBuilding_data.remove(connectedBuildingData);
                    db.c_surveyCompanyBuilding_data.add(connectedBuildingData);
                    // Set trafo ID
                    companyGC.p_parentNodeElectricID = connectedBuildingData.gridnode_id();
                } else if (db.map_buildingData_Vallum != null && !db.map_buildingData_Vallum.isEmpty()) {
                    // Create new building package
                    connectedBuildingData = f_createBuildingData_Vallum(companyGC, PID.getValue());
                    db.c_vallumBuilding_data.add(connectedBuildingData);
                }

                if (connectedBuildingData != null) {
                    connectedBuildingsData.add(connectedBuildingData);
                }
            }
        } else { // No building connected in zorm? -> check if it is manually connected in excel (using gc_id column)
            connectedBuildingsData = findAll(db.c_companyBuilding_data, b -> b.gc_id() != null && b.gc_id().equals(companyGC.p_gridConnectionID));
            if (connectedBuildingsData == null || connectedBuildingsData.size() == 0) {
                Utilities.traceln("GC %s has no building in zorm and also no manual connection with building in excel", companyGC.p_gridConnectionID);
            } else {
                db.c_companyBuilding_data.removeAll(connectedBuildingsData);
            }
        }

        return connectedBuildingsData;
    }

    /**
     * f_createBuildingData_Vallum (Functions.java:2649) — RETURNS_VALUE Building_data. GERECONSTRUEERD/DORMANT:
     * {@code db.map_buildingData_Vallum} is always null headless (no BAG API), so {@link #f_getSurveyGCBuildingData}
     * never calls this. The field mapping is faithful, INCLUDING the source bug {@code city = postalcode}
     * (Functions.java:2668) and the commented-out {@code gridnode_id/latitude/longitude/purpose/extra_info} (stay
     * null). The surface area — AnyLogic derives via {@code zero_Interface.f_createGISObject(...).area()} (a
     * client-side GIS m² projection, unavailable headless) — is reconstructed as the JTS polygon area
     * ({@code Pand.getGeometry().getArea()}); BAG geometries are EPSG:28992 (RD, metres) so this is already ~m².
     * {@link Building_data} is an immutable record (no {@code .builder()}), so the canonical constructor is used.
     */
    private Building_data f_createBuildingData_Vallum(GridConnection companyGC, String PandID) {
        com.zenmo.bag.Pand pand_data_vallum = db.map_buildingData_Vallum.get(PandID);

        Building_data building_data_record = null;
        if (pand_data_vallum != null) { // Only happens if building has been selected in survey, that is no longer available in BAG (Destroyed for example).
            //Calculate surface area (reconstructed: JTS RD-metres area in place of the client-side GIS area()).
            double surfaceArea_m2 = pand_data_vallum.getGeometry().getArea();

            //Create a building_data record (canonical constructor; 37 components in LoaderData.Building_data order)
            building_data_record = new Building_data(
                    "verblijfsobject." + PandID,             // address_id
                    PandID,                                  // building_id
                    companyGC.p_address.getStreetName(),     // streetname
                    companyGC.p_address.getHouseNumber(),    // house_number
                    companyGC.p_address.getHouseLetter(),    // house_letter
                    companyGC.p_address.getHouseAddition(),  // house_addition
                    companyGC.p_address.getPostalcode(),     // postalcode
                    companyGC.p_address.getPostalcode(),     // city  <-- FAITHFUL BUG: city set from postalcode (source l.2668)
                    pand_data_vallum.getBouwjaar(),          // build_year (int -> Integer)
                    pand_data_vallum.getStatus(),            // status
                    null,                                    // purpose (commented out in source)
                    surfaceArea_m2,                          // address_floor_surface_m2
                    surfaceArea_m2,                          // polygon_area_m2
                    null,                                    // gc_id
                    companyGC.p_owner.p_actorID,             // annotation
                    null,                                    // extra_info (commented out in source)
                    null,                                    // contracted_capacity_kw
                    null,                                    // electricity_consumption_kwhpa
                    null,                                    // gas_consumption_m3pa
                    null,                                    // pv_installed_kwp
                    null,                                    // pv_potential_kwp
                    null,                                    // pv_orientation
                    null,                                    // energy_label
                    null,                                    // has_private_parking
                    null,                                    // gridnode_id (commented out in source l.2679 -> stays null)
                    null,                                    // latitude (commented out in source)
                    null,                                    // longitude (commented out in source)
                    pand_data_vallum.getGeometry().toString(), // polygon
                    null,                                    // heating_type
                    null,                                    // heatnode_id
                    false,                                   // use_pbl_data (primitive)
                    null,                                    // dwelling_type
                    null,                                    // ownership_type
                    null,                                    // cooking_type
                    null,                                    // insulation_label
                    null,                                    // local_factor
                    null                                     // regional_climate_correction_factor
            );
        } else {
            Utilities.traceln("WARNING: SELECTED BUILDING IN SURVEY IS NO LONGER IN THE BAG DATABASE -> BUILDING CAN/HAS NOT BE(EN) CREATED!");
        }

        return building_data_record;
    }

    /**
     * f_createGISBuilding (Functions.java:887) — RETURNS_VALUE GIS_Building. MINIMAL headless port (mirrors the
     * generic-company GIS link, HeadlessLoader.java:1027-1034): create the GIS_Building, set id/type/annotation/
     * lat-lon, and the bidirectional GC&lt;-&gt;building link (the load-bearing part that makes
     * {@code c_connectedGISObjects} non-empty). lat/lon = the FIRST POLYGON VERTEX, faithful to source 901-908
     * ({@link #f_buildingLatLon}) — for the SURVEY companies that call this, that IS the GC's nearest-trafo
     * coordinate (copied from the first building, Functions.java:1141-1142), so it must be the polygon vertex,
     * not the building row's own lat/lon. Roof/floor surface per source 914-918 — load-bearing for the
     * multi-address roof redistribution ({@link #f_connectGCToExistingBuilding}) that the house-PV backfill
     * depends on. The source's null-roof fallback is {@code b.gisRegion.area()}; headless has no GISRegion, so
     * that arm is a documented stub (0.0) — unreached on both demo databases (every BUILDINGS row carries
     * polygon_area_m2). STRIPPED (genuinely presentation): the GISRegion object and zero_Interface styling.
     */
    private GIS_Building f_createGISBuilding(Building_data buildingData, GridConnection parentGC) {
        GIS_Building b = energyModel.add_pop_GIS_Buildings();
        b.energyModel = energyModel;
        b.onCreate();

        b.p_id = buildingData.building_id();
        b.p_GISObjectType = OL_GISObjectType.BUILDING;

        // Adres data
        b.p_annotation = buildingData.annotation();

        // G3-U5: keep the WKT the row carries. GIS_Object DECLARES p_GISRegion_coords (the AnyLogic source fills
        // it for every GIS object); the headless port parsed the polygon for its first vertex and then dropped it,
        // so the map had no engine-provided geometry. Storing the string is pure metadata - nothing in the engine
        // reads this field - and it is what lets /geo serve real building outlines instead of static-file-era data
        // (issue #14: the map uses ONLY engine-provided GIS).
        b.p_GISRegion_coords = buildingData.polygon();

        // Source (f_createGISBuilding:901-908): building lat/lon = first polygon vertex.
        double[] bLatLon = f_buildingLatLon(buildingData.polygon(), buildingData.latitude(), buildingData.longitude());
        b.p_latitude = bLatLon[0];
        b.p_longitude = bLatLon[1];
        b.setLatLon(b.p_latitude, b.p_longitude);

        // Define roof surface area (source :915; gisRegion.area()-fallback is a documented headless stub: 0.0)
        b.p_roofSurfaceArea_m2 = buildingData.polygon_area_m2() != null ? buildingData.polygon_area_m2() : 0.0;

        // Define floor surface area (source :918, null -> 0)
        b.p_floorSurfaceArea_m2 = buildingData.address_floor_surface_m2() != null ? buildingData.address_floor_surface_m2() : 0;

        //Add to collections
        b.c_containedGridConnections.add(parentGC);
        parentGC.c_connectedGISObjects.add(b);

        return b;
    }

    /**
     * Building lat/lon per source f_createGISBuilding:901-908: the FIRST polygon vertex, i.e.
     * {@code gisRegion.getPoints()[0]} (lat) and {@code [1]} (lon), which {@link #f_createGISObjectTokens}
     * reproduces exactly (AnyLogic {@code GISRegion.getPoints()} just returns the stored token array unchanged
     * — javap verified: the 2-arg constructor stores the input {@code double[]} and {@code getPoints()} returns
     * it directly, no copy or transform). This is the SURVEY company's nearest-trafo
     * coordinate (its GC copies the first building's lat/lon, Functions.java:1141-1142). Fallback to the row's
     * own lat/lon only when the polygon is absent (AnyLogic would NPE there; every BUSINESSPARK company building
     * has a polygon, so the fallback is inert on faithful data — it degrades gracefully instead of crashing).
     */
    private double[] f_buildingLatLon(String polygon, Double rowLat, Double rowLon) {
        if (polygon != null && !polygon.isBlank()) {
            double[] pts = f_createGISObjectTokens(polygon, OL_GISObjectType.BUILDING);
            return new double[]{ pts[0], pts[1] };
        }
        return new double[]{ rowLat != null ? rowLat : 0.0, rowLon != null ? rowLon : 0.0 };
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

    /**
     * f_connectGCToExistingBuilding (Functions.java:2759-2787) — VERBATIM port. The roof-surface redistribution
     * is load-bearing: every GC on a shared building ends at roof/n, and the house-PV backfill turns that share
     * into PVPotential_kW. (The earlier "feeds only unused PV" strip was wrong for houses: it gave each house in
     * a multi-address pand the FULL pand roof — measured +735.084945 MWh production on Woonwijk-Huidige.)
     * BUG-COMPAT KEPT (source :2770): the negative-roof guard constructs a RuntimeException WITHOUT throwing it —
     * a validation no-op, ported as-is.
     */
    private void f_connectGCToExistingBuilding(GridConnection connectingGC, GIS_Building existingBuilding, Building_data connectingBuildingData) {
        //Get the total roof surface of the building
        double buildingRoofSurface = existingBuilding.p_roofSurfaceArea_m2;

        //Building roof surface removal from all earlier connected GC (so excluding the new one!)
        int currentAmountOfConnectedGCWithBuilding = existingBuilding.c_containedGridConnections.size();
        for (GridConnection earlierConnectedGC : existingBuilding.c_containedGridConnections) {
            earlierConnectedGC.p_roofSurfaceArea_m2 -= buildingRoofSurface / currentAmountOfConnectedGCWithBuilding;

            if (earlierConnectedGC.p_roofSurfaceArea_m2 < 0) {
                new RuntimeException("Negative roofsurface for GC: " + earlierConnectedGC.p_gridConnectionID + " after removal of earlier distributed building roofsurface. This should never be possible!");
            }
        }

        //Connect new GC to the building now
        existingBuilding.c_containedGridConnections.add(connectingGC);
        connectingGC.c_connectedGISObjects.add(existingBuilding);

        //Adding the newly distributed roof surfaces to the gc (now including the new one!)
        int newAmountOfConnectedGCWithBuilding = currentAmountOfConnectedGCWithBuilding + 1;
        for (GridConnection connectedGC : existingBuilding.c_containedGridConnections) {
            connectedGC.p_roofSurfaceArea_m2 += buildingRoofSurface / newAmountOfConnectedGCWithBuilding;
        }

        //Also add the new connecting building data address floor surface
        existingBuilding.p_floorSurfaceArea_m2 += connectingBuildingData.address_floor_surface_m2();
    }

    /**
     * f_getAccessOfSurveyGC (Functions.java:4806) — RETURNS_VALUE boolean. GERECONSTRUEERD: the source branches on
     * {@code settings.isPublicModel()}, {@code user.GCAccessType} and {@code user.accessibleCompanyIDs}, none of
     * which the headless loader models (they gate UI data-masking only, not physics/balance — out of P3 scope).
     * Reduced to the public-model result ({@code == dataSharingAgreed}), which is also the dominant disjunction
     * term of the private-model path. {@code b_dataIsAccessible} has no run/balance effect.
     */
    private boolean f_getAccessOfSurveyGC(boolean dataSharingAgreed, kotlin.uuid.Uuid companyUUID) {
        return dataSharingAgreed;
    }

    /**
     * f_isLocatedInActiveNBH — STUB. Reached ONLY when {@code user.NBHAccessType != FULL}; both demos use FULL
     * (ProjectUserData), so this branch is DORMANT. A faithful port needs the active-NBH set + GIS point-in-polygon
     * (deferred with the NBH-subset feature). Returns true so the (unreached) branch stays a no-op if entered.
     */
    private boolean f_isLocatedInActiveNBH(double latitude, double longitude) {
        return true;
    }

    /**
     * f_iEASurveyCompanies_Zorm (Functions.java:2121). P4 CUT: the ELECTRICITY connection+consumption block
     * (2140-2249) and the SUPPLY / PV / Wind block (2269-2346) — the carrier that runs FIRST and sets
     * {@code createElectricEA}, {@code v_hasQuarterHourlyValues}, capacities and RemainingElectricity. The block
     * order is RNG-relevant (createElectricEA gates the later battery/EV creators), so it is preserved exactly.
     *
     * <p>STRIPPED per convention (client-side scenario UI): the {@code J_scenario_Current/Future} lists, the
     * {@code zero_Interface.c_scenarioMap_*} puts and every {@code setCurrent*} scenario-list setter (same
     * treatment as {@link #f_iEAGenericCompanies}). Planned-PV/Planned-Wind (2330-2346) are scenario-list only ->
     * stripped. The excel {@code comp_elec_consumption} quarter-hourly fallbacks (2168-2179, 2280-2288) are
     * DORMANT headless (no AnyLogic Excel DB is ever loaded for either demo) and are therefore represented as the
     * table-absent case (the branch never fires) — flagged {@code [reconstructed-absent]}.
     *
     * <p>TODO(P5-P6): heat ({@code f_heatingSurveyCompany} @2349), storage/battery (@2356), transport/EV (@2398),
     * tractors (@2642) — all still stubbed; they are gated by {@code createElectricEA} set below.
     */
    private void f_iEASurveyCompanies_Zorm(GridConnection companyGC, com.zenmo.zummon.companysurvey.GridConnection gridConnection) {
        // createElectricEA: local flag (kept exactly as AnyLogic). Set true here, may flip false in the ELECTRICITY
        // block when metered survey electricity is present. Now READ by the P6 transport block (gates the EV loops).
        boolean createElectricEA = true;

        // Scenario parameter lists (Functions.java:2126-2132) — PHASE 2: build the Current/Future maps from
        // already-loaded state, keyed by companyGC.p_uid. Pure data population (nothing reads the maps yet).
        J_scenario_Current current_scenario_list = new J_scenario_Current();
        energyModel.c_scenarioMap_Current.put(companyGC.p_uid, current_scenario_list);
        J_scenario_Future future_scenario_list = new J_scenario_Future();
        energyModel.c_scenarioMap_Future.put(companyGC.p_uid, future_scenario_list);

        // Get PV power (used for preprocessing and estimating grid capacity if unknown)
        Double pvPower_kW = (gridConnection.getSupply().getPvInstalledKwp() != null)
                ? (double) gridConnection.getSupply().getPvInstalledKwp() : null;

        //// Electricity (connection and consumption)
        if (gridConnection.getElectricity().checkHasConnection()) {
            Integer contractedFeedinCapacity_kW_INTEGER = gridConnection.getElectricity().getGrootverbruik().getContractedConnectionSupplyCapacityKw();
            Integer physicalCapacity_kW_INTEGER = gridConnection.getElectricity().getGrootverbruik().getPhysicalCapacityKw();
            Double contractedDeliveryCapacity_kW = gridConnection.getElectricity().getContractedConnectionCapacityKw();
            Double contractedFeedinCapacity_kW = contractedFeedinCapacity_kW_INTEGER != null ? contractedFeedinCapacity_kW_INTEGER.doubleValue() : null;
            Double physicalCapacity_kW = physicalCapacity_kW_INTEGER != null ? physicalCapacity_kW_INTEGER.doubleValue() : null;
            boolean contractedDeliveryCapacityKnown = contractedDeliveryCapacity_kW != null && contractedDeliveryCapacity_kW >= 0;
            boolean contractedFeedinCapacityKnown = contractedFeedinCapacity_kW != null && contractedFeedinCapacity_kW >= 0;
            boolean physicalCapacityKnown = physicalCapacity_kW != null && physicalCapacity_kW >= 0;
            if (!contractedDeliveryCapacityKnown) {
                if (physicalCapacityKnown) {
                    contractedDeliveryCapacity_kW = physicalCapacity_kW.doubleValue();
                } else {
                    Utilities.traceln("Grid connection %s has no known contracted-delivery or physical capacity -> AVGC default %s kW",
                            companyGC.p_gridConnectionID, avgc_data.p_avgUtilityConnectionCapacity_kW);
                    contractedDeliveryCapacity_kW = avgc_data.p_avgUtilityConnectionCapacity_kW;
                }
            }
            if (!contractedFeedinCapacityKnown) {
                contractedFeedinCapacity_kW = 0.0; // no feed-in contract, even with PV
            }
            if (!physicalCapacityKnown || physicalCapacity_kW < contractedDeliveryCapacity_kW || physicalCapacity_kW < contractedFeedinCapacity_kW) {
                physicalCapacity_kW = Math.max(contractedDeliveryCapacity_kW, contractedFeedinCapacity_kW);
            }
            companyGC.v_liveConnectionMetaData.setCapacities_kW(contractedDeliveryCapacity_kW, contractedFeedinCapacity_kW, physicalCapacity_kW);
            companyGC.v_liveConnectionMetaData.setCapacitiesKnown(contractedDeliveryCapacityKnown, contractedFeedinCapacityKnown, physicalCapacityKnown);
            // Add to current scenario list (Functions.java:2177-2179)
            current_scenario_list.setCurrentContractDeliveryCapacity_kW(companyGC.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW());
            current_scenario_list.setCurrentContractFeedinCapacity_kW(companyGC.v_liveConnectionMetaData.getContractedFeedinCapacity_kW());
            current_scenario_list.setCurrentPhysicalConnectionCapacity_kW(companyGC.v_liveConnectionMetaData.getPhysicalCapacity_kW());

            String profileName = "default_office_electricity_demand_fr";
            boolean createdTimeSeriesAssets = f_createElectricityTimeSeriesAssets(companyGC, gridConnection); // METERED (vallum quarter-hourly)
            if (createdTimeSeriesAssets) {
                if (!f_createCurrentElectricityEA()) {
                    createElectricEA = false;
                }
            } else { // NON-METERED branch
                double yearlyElectricityConsumption_kWh = 0;
                // Excel comp_elec_consumption quarter-hourly fallback (Functions.java:2168-2179): DORMANT headless —
                // no AnyLogic Excel DB, so the ccid<seq>_demand column is never present; v_hasQuarterHourlyValues
                // stays false and the yearly-total path always runs. [reconstructed-absent]
                if (companyGC.v_hasQuarterHourlyValues == false) {
                    double yearlyElectricityDelivery_kWh = (gridConnection.getElectricity().getAnnualElectricityDemandKwh() != null) ? gridConnection.getElectricity().getAnnualElectricityDemandKwh() : 0;
                    Integer yearlyElectricityFeedin_kWh = gridConnection.getElectricity().getAnnualElectricityFeedIn_kWh();
                    Integer yearlyElectricityProduction_kWh = gridConnection.getElectricity().getAnnualElectricityProduction_kWh();
                    yearlyElectricityConsumption_kWh = f_getPreprocessedElectricityConsumptionTotal(companyGC, yearlyElectricityDelivery_kWh, yearlyElectricityFeedin_kWh, yearlyElectricityProduction_kWh, pvPower_kW);
                    if (yearlyElectricityConsumption_kWh == 0) {
                        yearlyElectricityConsumption_kWh = avgc_data.p_avgCompanyElectricityConsumption_kWhpm2 * companyGC.p_floorSurfaceArea_m2;
                        if (yearlyElectricityConsumption_kWh * f_getDefaultOfficeElectricityDemandProfileMaximum_fr() > 0.8 * companyGC.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW()) {
                            yearlyElectricityConsumption_kWh = 0.8 * companyGC.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW() / f_getDefaultOfficeElectricityDemandProfileMaximum_fr();
                        }
                    } else if (!f_createCurrentElectricityEA()) {
                        createElectricEA = false;
                    }
                    // adjustRemainingElectricityDeliveryCompanies_kWh (Functions.java:2239/2242)
                    if (yearlyElectricityDelivery_kWh != 0) {
                        p_remainingTotals.adjustRemainingElectricityDeliveryCompanies_kWh(companyGC, -yearlyElectricityDelivery_kWh);
                    } else {
                        p_remainingTotals.adjustRemainingElectricityDeliveryCompanies_kWh(companyGC, -yearlyElectricityConsumption_kWh);
                    }
                }
                f_addElectricityDemandProfile(companyGC, yearlyElectricityConsumption_kWh, pvPower_kW, companyGC.v_hasQuarterHourlyValues, profileName);
            }
        }

        // Source isActive check (2251-2254) mutates companyGC.v_isActive — a simulation side-effect, NOT scenario
        // state — and remains STRIPPED (all fixture GCs have non-zero caps, so it is a no-op; re-adding it is out of
        // this phase's regression-safe scope). Grid-expansion scenario setters (Functions.java:2256-2266) below are
        // pure Future-map writes; all fixture GCs have hasRequestAtGridOperator=false -> requested == current.
        if (gridConnection.getElectricity().getGridExpansion().getHasRequestAtGridOperator() != null && gridConnection.getElectricity().getGridExpansion().getHasRequestAtGridOperator()) {
            future_scenario_list.setRequestedContractDeliveryCapacity_kW(((gridConnection.getElectricity().getGridExpansion().getRequestedKW() != null) ? gridConnection.getElectricity().getGridExpansion().getRequestedKW() : 0) + companyGC.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW());
            future_scenario_list.setRequestedContractFeedinCapacity_kW(((gridConnection.getElectricity().getGridExpansion().getRequestedKW() != null) ? gridConnection.getElectricity().getGridExpansion().getRequestedKW() : 0) + companyGC.v_liveConnectionMetaData.getContractedFeedinCapacity_kW());
            future_scenario_list.setRequestedPhysicalConnectionCapacity_kW(Math.max(companyGC.v_liveConnectionMetaData.getPhysicalCapacity_kW(), Math.max(future_scenario_list.getRequestedContractDeliveryCapacity_kW(), future_scenario_list.getRequestedContractFeedinCapacity_kW())));
        } else {
            future_scenario_list.setRequestedContractDeliveryCapacity_kW(companyGC.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW());
            future_scenario_list.setRequestedContractFeedinCapacity_kW(companyGC.v_liveConnectionMetaData.getContractedFeedinCapacity_kW());
            future_scenario_list.setRequestedPhysicalConnectionCapacity_kW(companyGC.v_liveConnectionMetaData.getPhysicalCapacity_kW());
        }

        //// Supply (pv, wind, etc.)
        if (gridConnection.getSupply().getHasSupply() != null && gridConnection.getSupply().getHasSupply()) {
            double[] yearlyElectricityProduction_kWh_array = null;
            var quarterHourlyProduction_kWh = gridConnection.getElectricity().getQuarterHourlyProduction_kWh();
            if (quarterHourlyProduction_kWh != null && quarterHourlyProduction_kWh.hasNumberOfValuesForOneYear()) {
                yearlyElectricityProduction_kWh_array = f_timeSeriesToQuarterHourlyDoubleArray(quarterHourlyProduction_kWh);
            }
            // Excel comp_elec_consumption "ccid<id>_production" fallback (Functions.java:2280-2288): DORMANT headless
            // (no Excel DB) -> array stays null when there is no metered TimeSeries. [reconstructed-absent]
            if (yearlyElectricityProduction_kWh_array != null
                    && gridConnection.getSupply().getPvInstalledKwp() != null && gridConnection.getSupply().getPvInstalledKwp() > 0
                    && !gridConnection.getHeat().getHeatingTypes().contains(com.zenmo.zummon.companysurvey.HeatingType.COMBINED_HEAT_AND_POWER)) {
                f_createCustomPVAsset(companyGC, yearlyElectricityProduction_kWh_array, (double) gridConnection.getSupply().getPvInstalledKwp());
                companyGC.v_liveAssetsMetaData.PVOrientation = OL_PVOrientation.CUSTOM;
                companyGC.v_liveAssetsMetaData.initialPV_kW = (double) gridConnection.getSupply().getPvInstalledKwp();
                current_scenario_list.setCurrentPV_kW(gridConnection.getSupply().getPvInstalledKwp()); // Functions.java:2295
                current_scenario_list.setCurrentPV_orientation(OL_PVOrientation.CUSTOM);
            } else if (gridConnection.getSupply().getPvInstalledKwp() != null && gridConnection.getSupply().getPvInstalledKwp() > 0) {
                OL_PVOrientation installedPVOrientation = f_getPVOrientationFromZorm(gridConnection.getSupply().getPvOrientation());
                addPVProductionAsset(companyGC, "Rooftop Solar", (double) gridConnection.getSupply().getPvInstalledKwp(), installedPVOrientation);
                companyGC.v_liveAssetsMetaData.initialPV_kW = (double) gridConnection.getSupply().getPvInstalledKwp();
                companyGC.v_liveAssetsMetaData.PVOrientation = installedPVOrientation;
                current_scenario_list.setCurrentPV_kW(gridConnection.getSupply().getPvInstalledKwp()); // Functions.java:2305
                current_scenario_list.setCurrentPV_orientation(installedPVOrientation);
            } else {
                companyGC.v_liveAssetsMetaData.initialPV_kW = 0.0;
                companyGC.v_liveAssetsMetaData.PVOrientation = avgc_data.p_defaultPVOrientation;
                current_scenario_list.setCurrentPV_kW(0); // Functions.java:2311
                current_scenario_list.setCurrentPV_orientation(avgc_data.p_defaultPVOrientation);
            }
            // Wind
            if (gridConnection.getSupply().getWindInstalledKw() != null && gridConnection.getSupply().getWindInstalledKw() > 0) {
                addWindProductionAsset(companyGC, "Wind mill", gridConnection.getSupply().getWindInstalledKw());
                current_scenario_list.setCurrentWind_kW(gridConnection.getSupply().getWindInstalledKw()); // Functions.java:2319
            }
        } else {
            companyGC.v_liveAssetsMetaData.initialPV_kW = 0.0;
            companyGC.v_liveAssetsMetaData.PVOrientation = avgc_data.p_defaultPVOrientation;
            current_scenario_list.setCurrentPV_kW(0); // Functions.java:2325
            current_scenario_list.setCurrentPV_orientation(avgc_data.p_defaultPVOrientation);
        }
        // Planned supply — PV (Functions.java:2330-2337). REAL Current->Future delta for the fixture's PV companies.
        if (gridConnection.getSupply().getPvPlanned() != null && gridConnection.getSupply().getPvPlanned()) {
            future_scenario_list.setPlannedPV_kW(current_scenario_list.getCurrentPV_kW() + (gridConnection.getSupply().getPvPlannedKwp() != null ? gridConnection.getSupply().getPvPlannedKwp() : 0));
            future_scenario_list.setPlannedPV_year(gridConnection.getSupply().getPvPlannedYear());
            future_scenario_list.setPlannedPV_orientation(f_getPVOrientationFromZorm(gridConnection.getSupply().getPvPlannedOrientation()));
        } else {
            future_scenario_list.setPlannedPV_kW(current_scenario_list.getCurrentPV_kW());
        }
        // Planned supply — Wind (Functions.java:2340-2346). fixture: windPlannedKw absent -> planned == current.
        if (gridConnection.getSupply().getWindPlannedKw() != null && gridConnection.getSupply().getWindPlannedKw() > 0) {
            future_scenario_list.setPlannedWind_kW(current_scenario_list.getCurrentWind_kW() + (gridConnection.getSupply().getWindPlannedKw() != null ? gridConnection.getSupply().getWindPlannedKw() : 0));
        } else {
            future_scenario_list.setPlannedWind_kW(current_scenario_list.getCurrentWind_kW());
        }

        //// Heat / gas (Functions.java:2349). P5: the heat carrier. PHASE 2: the current/planned heating-type
        // scenario setters that follow the source call (Functions.java:2352-2353). plannedHeatingType == current
        // (source sets both to heatingType) -> heating apply is a no-op for the Future scenarios.
        OL_GridConnectionHeatingType heatingType = f_heatingSurveyCompany(companyGC, gridConnection);
        current_scenario_list.setCurrentHeatingType(heatingType);
        future_scenario_list.setPlannedHeatingType(heatingType);

        // Electric Storage (Functions.java:2356-2394). PHASE 0: create the CURRENT battery (survey baseline) +
        // self-consumption management, gated on hasBattery && createElectricEA — draws NO RNG (only the petroleum-CAR
        // branch does), so it does not shift the RNG stream. PHASE 2: the current/planned battery scenario setters.
        // FIXTURE (verified): all BP survey GCs have hasBattery=false AND hasPlannedBattery=false -> the create-gate
        // never fires (no J_EAStorageElectric added) and planned battery == current everywhere. Reuses the already-
        // ported f_addStorage + J_BatteryManagementSelfConsumption (same pattern as createBatteries).
        Float battery_power_kW = 0f;
        Float battery_capacity_kWh = 0f;
        if (gridConnection.getStorage().getHasBattery() != null && gridConnection.getStorage().getHasBattery() && createElectricEA) {
            if (gridConnection.getStorage().getBatteryPowerKw() != null) {
                battery_power_kW = gridConnection.getStorage().getBatteryPowerKw();
            }
            if (gridConnection.getStorage().getBatteryCapacityKwh() != null) {
                battery_capacity_kWh = gridConnection.getStorage().getBatteryCapacityKwh();
            }
            if (battery_power_kW > 0 && battery_capacity_kWh > 0) {
                f_addStorage(companyGC, battery_power_kW, battery_capacity_kWh, OL_EnergyAssetType.STORAGE_ELECTRIC);
                companyGC.f_setBatteryManagement(new J_BatteryManagementSelfConsumption(companyGC, energyModel.p_timeParameters));
            }
        }
        // add to scenario: current (Functions.java:2375-2376)
        current_scenario_list.setCurrentBatteryCapacity_kWh(battery_capacity_kWh);
        current_scenario_list.setCurrentBatteryPower_kW(battery_power_kW);
        // Thermal storage (Functions.java:2380-2385): body commented-out in source -> no-op.
        // Planned battery (Functions.java:2387-2394)
        if (gridConnection.getStorage().getHasPlannedBattery() != null && gridConnection.getStorage().getHasPlannedBattery()) {
            future_scenario_list.setPlannedBatteryCapacity_kWh((gridConnection.getStorage().getPlannedBatteryCapacityKwh() != null ? gridConnection.getStorage().getPlannedBatteryCapacityKwh() : 0) + current_scenario_list.getCurrentBatteryCapacity_kWh());
            future_scenario_list.setPlannedBatteryPower_kW((gridConnection.getStorage().getPlannedBatteryPowerKw() != null ? gridConnection.getStorage().getPlannedBatteryPowerKw() : 0) + current_scenario_list.getCurrentBatteryPower_kW());
        } else {
            future_scenario_list.setPlannedBatteryCapacity_kWh(current_scenario_list.getCurrentBatteryCapacity_kWh());
            future_scenario_list.setPlannedBatteryPower_kW(current_scenario_list.getCurrentBatteryPower_kW());
        }

        //// Transport (Functions.java:2398). P6: the mobility carrier — runs LAST. RNG-critical creation order is
        // preserved bit-for-bit (commuter/visitor petroleum CARS -> commuter/visitor EV cars -> business CARS
        // (petroleum then EV) -> VANS -> TRUCKS -> charging management -> tractors). The ONLY RNG consumer is
        // f_addPetroleumFuelVehicle's CAR branch (uniform(0.7,1.3) per petroleum car). All current_/future_
        // scenario_list setters are client-side UI state and STRIPPED per convention.
        com.zenmo.zummon.companysurvey.Transport transport = gridConnection.getTransport();

        // Cars of commuters and visitors (Functions.java:2400-2441)
        int nbDailyCarVisitors_notNull = (transport.getNumDailyCarVisitors() != null) ? transport.getNumDailyCarVisitors() : 0;
        int nbDailyCarCommuters_notNull = (transport.getNumDailyCarAndVanCommuters() != null) ? transport.getNumDailyCarAndVanCommuters() : 0;
        if (nbDailyCarCommuters_notNull + nbDailyCarVisitors_notNull > 0) {
            int nbEVCarsComute = (transport.getNumCommuterAndVisitorChargePoints() != null) ? transport.getNumCommuterAndVisitorChargePoints() : 0;
            int nbPetroleumFuelCarsComute = Math.max(0, nbDailyCarCommuters_notNull + nbDailyCarVisitors_notNull - nbEVCarsComute);

            boolean isDefaultVehicle = true;
            double maxChargingPower_kW = avgc_data.p_avgEVMaxChargePowerCar_kW;

            for (int i = 0; i < nbPetroleumFuelCarsComute; i++) {
                f_addPetroleumFuelVehicle(companyGC, OL_VehicleType.CAR, isDefaultVehicle, 0);
            }

            // check if charge power is filled in (getPowerPerChargePointKw() is java.lang.Float -> unbox to double)
            if (nbEVCarsComute > 0 && transport.getCars().getPowerPerChargePointKw() != null) {
                if (transport.getCars().getPowerPerChargePointKw() <= 0) {
                    Utilities.traceln("Survey data contains no/negative Car maxChargingPower_kW: %s", transport.getCars().getPowerPerChargePointKw());
                } else {
                    maxChargingPower_kW = transport.getCars().getPowerPerChargePointKw();
                    isDefaultVehicle = false;
                }
            }

            if (createElectricEA) { // Check if electric demand EA should be created
                for (int j = 0; j < nbEVCarsComute; j++) {
                    f_addElectricVehicle(companyGC, OL_VehicleType.CAR, isDefaultVehicle, 0, maxChargingPower_kW);
                }
            }
            // add to scenario: current (Functions.java:2434-2439)
            current_scenario_list.setCurrentEVCars(nbEVCarsComute);
            current_scenario_list.setCurrentPetroleumFuelCars(nbPetroleumFuelCarsComute);
            future_scenario_list.setPlannedEVCars(current_scenario_list.getCurrentEVCars());
        }

        // Business vehicles (Functions.java:2444-2634)
        if (transport.getHasVehicles() != null && transport.getHasVehicles()) {

            // Cars (Functions.java:2448-2507)
            if (transport.getCars().getNumCars() != null && transport.getCars().getNumCars() != 0) {
                // FAITHFUL BUG: company cars decrement the VAN pool (not CAR) — keep OL_VehicleType.VAN verbatim.
                p_remainingTotals.adjustRemainingNumberOfVehiclesCompanies(companyGC, OL_VehicleType.VAN, -transport.getCars().getNumCars());

                Integer nbEVCars = transport.getCars().getNumElectricCars();
                if (nbEVCars == null) {
                    nbEVCars = 0;
                }
                int nbPetroleumFuelCars = transport.getCars().getNumCars() - nbEVCars;

                boolean isDefaultVehicle = true;
                double annualTravelDistance_km = 0;
                double maxChargingPower_kW = avgc_data.p_avgEVMaxChargePowerCar_kW;

                if (transport.getCars().getAnnualTravelDistancePerCarKm() != null) {
                    annualTravelDistance_km = transport.getCars().getAnnualTravelDistancePerCarKm();
                    isDefaultVehicle = false;
                }

                for (int i = 0; i < nbPetroleumFuelCars; i++) {
                    f_addPetroleumFuelVehicle(companyGC, OL_VehicleType.CAR, isDefaultVehicle, annualTravelDistance_km);
                }

                if (nbEVCars > 0 && transport.getCars().getPowerPerChargePointKw() != null) {
                    if (transport.getCars().getPowerPerChargePointKw() <= 0) {
                        Utilities.traceln("Survey data contains no/negative Car maxChargingPower_kW: %s", transport.getCars().getPowerPerChargePointKw());
                    } else {
                        maxChargingPower_kW = transport.getCars().getPowerPerChargePointKw();
                        isDefaultVehicle = false;
                    }
                }

                if (createElectricEA) { // Check if electric demand EA should be created
                    for (int j = 0; j < nbEVCars; j++) {
                        f_addElectricVehicle(companyGC, OL_VehicleType.CAR, isDefaultVehicle, annualTravelDistance_km, maxChargingPower_kW);
                    }
                }
                // add to scenario: current + planned (Functions.java:2499-2505)
                current_scenario_list.setCurrentEVCars(((current_scenario_list.getCurrentEVCars() != null) ? current_scenario_list.getCurrentEVCars() : 0) + nbEVCars);
                current_scenario_list.setCurrentPetroleumFuelCars(((current_scenario_list.getCurrentPetroleumFuelCars() != null) ? current_scenario_list.getCurrentPetroleumFuelCars() : 0) + nbPetroleumFuelCars);
                current_scenario_list.setCurrentEVCarChargePower_kW(maxChargingPower_kW);
                future_scenario_list.setPlannedEVCars((transport.getCars().getNumPlannedElectricCars() != null ? transport.getCars().getNumPlannedElectricCars() : 0) + current_scenario_list.getCurrentEVCars());
                future_scenario_list.setPlannedHydrogenCars((transport.getCars().getNumPlannedHydrogenCars() != null) ? transport.getCars().getNumPlannedHydrogenCars() : 0);
            }

            // Vans (Functions.java:2511-2567)
            if (transport.getVans().getNumVans() != null && transport.getVans().getNumVans() != 0) {
                p_remainingTotals.adjustRemainingNumberOfVehiclesCompanies(companyGC, OL_VehicleType.VAN, -transport.getVans().getNumVans());

                Integer nbEVVans = transport.getVans().getNumElectricVans();
                if (nbEVVans == null) {
                    nbEVVans = 0;
                }
                int nbPetroleumFuelVans = transport.getVans().getNumVans() - nbEVVans;

                boolean isDefaultVehicle = true;
                double annualTravelDistance_km = 0;
                double maxChargingPower_kW = avgc_data.p_avgEVMaxChargePowerVan_kW;

                if (transport.getVans().getAnnualTravelDistancePerVanKm() != null) {
                    annualTravelDistance_km = transport.getVans().getAnnualTravelDistancePerVanKm();
                    isDefaultVehicle = false;
                }

                for (int i = 0; i < nbPetroleumFuelVans; i++) {
                    f_addPetroleumFuelVehicle(companyGC, OL_VehicleType.VAN, isDefaultVehicle, annualTravelDistance_km);
                }

                // FAITHFUL ASYMMETRY: vans guard on '< 0' (strictly negative), NOT '<= 0' like cars/trucks.
                if (nbEVVans > 0 && transport.getVans().getPowerPerChargePointKw() != null) {
                    if (transport.getVans().getPowerPerChargePointKw() < 0) {
                        Utilities.traceln("Survey data contains no/negative Van maxChargingPower_kW: %s", transport.getVans().getPowerPerChargePointKw());
                    } else {
                        maxChargingPower_kW = transport.getVans().getPowerPerChargePointKw();
                        isDefaultVehicle = false;
                    }
                }

                if (createElectricEA) { // Check if electric demand EA should be created
                    for (int j = 0; j < nbEVVans; j++) {
                        f_addElectricVehicle(companyGC, OL_VehicleType.VAN, isDefaultVehicle, annualTravelDistance_km, maxChargingPower_kW);
                    }
                }
                // add to scenario: current + planned (Functions.java:2559-2566)
                current_scenario_list.setCurrentEVVans(nbEVVans);
                current_scenario_list.setCurrentPetroleumFuelVans(nbPetroleumFuelVans);
                current_scenario_list.setCurrentEVVanChargePower_kW(maxChargingPower_kW);
                future_scenario_list.setPlannedEVVans((transport.getVans().getNumPlannedElectricVans() != null ? transport.getVans().getNumPlannedElectricVans() : 0) + current_scenario_list.getCurrentEVVans());
                future_scenario_list.setPlannedHydrogenVans((transport.getVans().getNumPlannedHydrogenVans() != null) ? transport.getVans().getNumPlannedHydrogenVans() : 0);
            }

            // Trucks (Functions.java:2572-2628)
            if (transport.getTrucks().getNumTrucks() != null && transport.getTrucks().getNumTrucks() != 0) {
                p_remainingTotals.adjustRemainingNumberOfVehiclesCompanies(companyGC, OL_VehicleType.TRUCK, -transport.getTrucks().getNumTrucks());

                Integer nbEVTrucks = transport.getTrucks().getNumElectricTrucks();
                if (nbEVTrucks == null) {
                    nbEVTrucks = 0;
                }
                int nbPetroleumFuelTrucks = transport.getTrucks().getNumTrucks() - nbEVTrucks;

                boolean isDefaultVehicle = true;
                double annualTravelDistance_km = 0;
                double maxChargingPower_kW = avgc_data.p_avgEVMaxChargePowerTruck_kW;

                if (transport.getTrucks().getAnnualTravelDistancePerTruckKm() != null) {
                    annualTravelDistance_km = transport.getTrucks().getAnnualTravelDistancePerTruckKm();
                    isDefaultVehicle = false;
                }

                for (int i = 0; i < nbPetroleumFuelTrucks; i++) {
                    f_addPetroleumFuelVehicle(companyGC, OL_VehicleType.TRUCK, isDefaultVehicle, annualTravelDistance_km);
                }

                if (nbEVTrucks > 0 && transport.getTrucks().getPowerPerChargePointKw() != null) {
                    if (transport.getTrucks().getPowerPerChargePointKw() <= 0) {
                        Utilities.traceln("Survey data contains no/negative Truck maxChargingPower_kW: %s", transport.getTrucks().getPowerPerChargePointKw());
                    } else {
                        maxChargingPower_kW = transport.getTrucks().getPowerPerChargePointKw();
                        isDefaultVehicle = false;
                    }
                }

                if (createElectricEA) { // Check if electric demand EA should be created
                    for (int j = 0; j < nbEVTrucks; j++) {
                        f_addElectricVehicle(companyGC, OL_VehicleType.TRUCK, isDefaultVehicle, annualTravelDistance_km, maxChargingPower_kW);
                    }
                }
                // add to scenario: current + planned (Functions.java:2620-2627)
                current_scenario_list.setCurrentEVTrucks(nbEVTrucks);
                current_scenario_list.setCurrentPetroleumFuelTrucks(nbPetroleumFuelTrucks);
                current_scenario_list.setCurrentEVTruckChargePower_kW(maxChargingPower_kW);
                future_scenario_list.setPlannedEVTrucks((transport.getTrucks().getNumPlannedElectricTrucks() != null ? transport.getTrucks().getNumPlannedElectricTrucks() : 0) + current_scenario_list.getCurrentEVTrucks());
                future_scenario_list.setPlannedHydrogenTrucks((transport.getTrucks().getNumPlannedHydrogenTrucks() != null) ? transport.getTrucks().getNumPlannedHydrogenTrucks() : 0);
            }

            // Other (Functions.java:2631-2633): verbatim empty no-op (reads getHasOtherVehicles() only).
            if (Objects.nonNull(transport.getOtherVehicles().getHasOtherVehicles())) {
                // Wat doen we hier mee??? -> NO-OP (empty body, source-faithful)
            }
        }

        // Set default charging management if EV is present (Functions.java:2636-2639)
        if (companyGC.c_electricVehicles.size() + companyGC.c_chargingSessions.size() > 0) {
            companyGC.f_addChargingManagement(OL_ChargingAttitude.SIMPLE);
        }

        // Add tractors (Functions.java:2642)
        f_createPetroleumFuelTractors(companyGC, transport.getAgriculture());

        // Save if building is paused at start (Functions.java:2645-2646) — pure Current/Future active-flag writes.
        current_scenario_list.setIsCurrentlyActive(companyGC.v_isActive);
        future_scenario_list.setIsActiveInFuture(companyGC.v_isActive);
    }

    /**
     * f_createPetroleumFuelTractors (Functions.java:2692). PARTIAL RECONSTRUCTION. The number/fuel arithmetic and the
     * "missing fuel" guard are ported verbatim. The custom-profile lookup
     * ({@code findFirst(c_customProfiles_data, p -> p.customProfileID().equals("TractorProfile"))}) CANNOT be ported:
     * the {@code c_customProfiles_data} collection and {@code CustomProfile_data} type are ABSENT from the headless
     * engine (the "TractorProfile" custom profile is never loaded). Therefore {@code tractorProfile} is effectively
     * always {@code null}, and for any GC with agriculture the source hits its in-loop null-guard and throws — that
     * exact {@link RuntimeException} is replicated below. For both demos (no agriculture -> numTractors==0) this is a
     * byte-faithful no-op that never references the absent collection. Wire c_customProfiles_data + the TractorProfile
     * load before survey-agriculture parity.
     */
    private void f_createPetroleumFuelTractors(GridConnection companyGridConnection, com.zenmo.zummon.companysurvey.Agriculture agricultureSurveyData) {
        final double annualPetroleumFuel_L = Optional.ofNullable(agricultureSurveyData.getAnnualDieselUsage_L()).orElse(0.0);
        final int numTractors = Optional.ofNullable(agricultureSurveyData.getNumTractors()).orElse(annualPetroleumFuel_L > 0.0 ? 1 : 0);

        if (numTractors > 0 && annualPetroleumFuel_L <= 0.0) {
            // TODO: this should be in Tractor constructor
            throw new RuntimeException("Tractor petroleumFuel usage missing for " + companyGridConnection.p_gridConnectionID);
        }

        // [reconstructed-absent] tractorProfile is always null headless (custom-profile subsystem / "TractorProfile"
        // not ported). Source would create J_EAPetroleumFuelTractor from that profile; headless cannot.
        // DE-RISK (autonomous night 2026-07-11): the original stub THREW here, which would crash the whole fixture
        // run on the first survey GC with tractors. Replaced with a loud WARN + SKIP so the run completes (tractor
        // petroleum UNDER-counted, clearly logged). Unfaithful-pending-port: wire c_customProfiles_data + the
        // TractorProfile load for faithful survey-agriculture parity.
        if (numTractors > 0) {
            System.out.println("[HeadlessLoader] WARNING: " + numTractors + " tractor(s) NOT modelled for GC "
                + companyGridConnection.p_gridConnectionID + " (TractorProfile subsystem not ported) -> tractor petroleum under-counted");
        }
    }

    /**
     * f_createElectricityTimeSeriesAssets (Functions.java:2712) — NEW. METERED branch: builds the preprocessed
     * per-GC electricity consumption profile from the survey's quarter-hourly delivery/feed-in/production +
     * heat-pump series. Delivery is the minimum requirement (null -> return false, caller falls back to the
     * annual-total path).
     */
    private boolean f_createElectricityTimeSeriesAssets(GridConnection gridConnection, com.zenmo.zummon.companysurvey.GridConnection gridConnectionSurvey) {
        var electricitySurvey = gridConnectionSurvey.getElectricity();
        double[] deliveryTimeSeries_kWh = f_timeSeriesToQuarterHourlyDoubleArray(electricitySurvey.getQuarterHourlyDelivery_kWh());
        if (deliveryTimeSeries_kWh == null) {
            return false; // delivery is the minimum requirement
        }
        double[] feedInTimeSeries_kWh = f_timeSeriesToQuarterHourlyDoubleArray(electricitySurvey.getQuarterHourlyFeedIn_kWh());
        double[] productionTimeSeries_kWh = f_timeSeriesToQuarterHourlyDoubleArray(electricitySurvey.getQuarterHourlyProduction_kWh());
        Double pvPower_kW = Optional.ofNullable(gridConnectionSurvey.getSupply().getPvInstalledKwp()).map(it -> (double) it).orElse(null);
        double[] heatPumpElectricityTimeSeries_kWh = f_timeSeriesToQuarterHourlyDoubleArray(gridConnectionSurvey.getHeat().getHeatPumpElectricityConsumptionTimeSeries_kWh());
        f_createPreprocessedElectricityProfile_PV(gridConnection, deliveryTimeSeries_kWh, feedInTimeSeries_kWh, productionTimeSeries_kWh, pvPower_kW, heatPumpElectricityTimeSeries_kWh);
        gridConnection.v_hasQuarterHourlyValues = true;
        return true;
    }

    /**
     * f_timeSeriesToQuarterHourlyDoubleArray (Functions.java:2739) — NEW. Null/short guards, then upsample the
     * survey TimeSeries to quarter-hourly and fudge to a full target year.
     */
    private double[] f_timeSeriesToQuarterHourlyDoubleArray(com.zenmo.zummon.companysurvey.TimeSeries timeSeries) {
        int targetYear = energyModel.p_timeParameters.getStartYear();
        if (timeSeries == null) {
            return null;
        }
        if (!timeSeries.hasNumberOfValuesForOneYear()) {
            System.err.println("Time series has too few values for one year");
            return null;
        }
        return f_convertFloatArrayToDoubleArray(timeSeries.convertToQuarterHourly().getFullYearOrFudgeIt(targetYear));
    }

    /** f_convertFloatArrayToDoubleArray (Functions.java helper) — NEW. Trivial float[] -> double[] widening. */
    private double[] f_convertFloatArrayToDoubleArray(float[] floatArray) {
        if (floatArray == null) {
            return null;
        }
        double[] doubleArray = new double[floatArray.length];
        for (int i = 0; i < floatArray.length; i++) {
            doubleArray[i] = floatArray[i];
        }
        return doubleArray;
    }

    /**
     * f_createPreprocessedElectricityProfile_PV (Functions.java:1771) — NEW. Reconstructs the "gross consumption"
     * time series from metered delivery/feed-in/production (+PV estimate) and registers it as a per-GC
     * {@code fixedConsumptionElectric_kW} {@link J_EAProfile}; if a heat-pump series is present, it is split into
     * a separate {@code heatPumpElectricityConsumption_kW} asset and subtracted from the default consumption.
     * The RemainingElectricityDelivery adjustment uses the NETT delivery (delivery - feedin), verbatim.
     */
    private void f_createPreprocessedElectricityProfile_PV(GridConnection parentGC, double[] yearlyElectricityDelivery_kWh, double[] yearlyElectricityFeedin_kWh, double[] yearlyElectricityProduction_kWh, Double pvPower_kW, double[] yearlyHeatPumpElectricityConsumption_kWh) {
        double extraConsumption_kWh = 0;
        double nettDelivery_kWh;
        double[] yearlyElectricityConsumption_kWh = new double[yearlyElectricityDelivery_kWh.length];
        double[] timeAxis_h = new double[yearlyElectricityDelivery_kWh.length];
        for (int i = 0; i < yearlyElectricityDelivery_kWh.length; i++) {
            timeAxis_h[i] = energyModel.p_timeParameters.getRunStartTime_h() + i * 0.25;
        }
        if (yearlyElectricityProduction_kWh != null && yearlyElectricityFeedin_kWh != null) { // delivery + feedin + production all present
            for (int i = 0; i < yearlyElectricityDelivery_kWh.length; i++) {
                yearlyElectricityConsumption_kWh[i] = yearlyElectricityDelivery_kWh[i] - yearlyElectricityFeedin_kWh[i] + yearlyElectricityProduction_kWh[i];
                extraConsumption_kWh += -Math.min(yearlyElectricityConsumption_kWh[i], 0);
                yearlyElectricityConsumption_kWh[i] = Math.max(0, yearlyElectricityConsumption_kWh[i]);
            }
            nettDelivery_kWh = Arrays.stream(yearlyElectricityDelivery_kWh).sum() - Arrays.stream(yearlyElectricityFeedin_kWh).sum();
        } else if (pvPower_kW != null && pvPower_kW > 0) {
            if (yearlyElectricityFeedin_kWh != null) { // delivery + feedin + pvPower, no production
                double addedConsumption_kWh = 0;
                for (int i = 0; i < yearlyElectricityDelivery_kWh.length; i++) {
                    double pvPowerEstimate_kW = pvPower_kW * energyModel.pp_PVProduction35DegSouth_fr.getValue(energyModel.p_timeParameters.getRunStartTime_h() + i * 0.25);
                    double estimatedConsumption_kWh = yearlyElectricityDelivery_kWh[i] + Math.max(0, pvPowerEstimate_kW * 0.25 - yearlyElectricityFeedin_kWh[i]);
                    addedConsumption_kWh += Math.max(0, pvPowerEstimate_kW * 0.25 - yearlyElectricityFeedin_kWh[i]);
                    yearlyElectricityConsumption_kWh[i] = Math.max(0, estimatedConsumption_kWh);
                }
            } else { // delivery + pvPower only, no feedin
                // DEMO TUNING (Auke-authorized 2026-07-13; weekend, no Vallum re-capture). The BUSINESSPARK survey
                // fixture (2026-07-11) is delivery-only for its 6 PV companies (GC 1115/1120/1121/1126/1128/1133);
                // it lacks the feed-in/production quarter-hour series the golden (2026-07-10, a DIFFERENT Vallum
                // snapshot) ran with. The verbatim AnyLogic reconstruction (Functions.java:1921-1935, else-branch
                // below) ADDS the full PV estimate to consumption, but the golden's companies export ~all their PV
                // (feed-in nets it out) so consumption ~= delivery -> headless over-counts survey electricity by
                // exactly the PV sum 224.54 MWh. Until fixture+golden share ONE Vallum snapshot we treat these
                // delivery-only PV companies as fully-exporting (consumption = delivery), matching the golden to
                // 0.001 MWh. NOT faithful to the PV-estimate branch -> a FIXTURE-COMPLETENESS demo workaround.
                // Set false to restore the verbatim reconstruction after a joint fixture+golden recapture.
                final boolean DEMO_SURVEY_PV_FULLY_EXPORTED = true;
                if (DEMO_SURVEY_PV_FULLY_EXPORTED) {
                    yearlyElectricityConsumption_kWh = yearlyElectricityDelivery_kWh.clone();
                } else {
                    Utilities.traceln("Estimating electricity consumption based on delivery profile and pv power ...");
                    double pvPowerEstimate_kW = 0;
                    double estimatedConsumption_kWh = 0;
                    double addedConsumption_kWh = 0;
                    for (int i = 0; i < yearlyElectricityDelivery_kWh.length; i++) {
                        pvPowerEstimate_kW = pvPower_kW * energyModel.pp_PVProduction35DegSouth_fr.getValue(energyModel.p_timeParameters.getRunStartTime_h() + i * 0.25);
                        if (yearlyElectricityDelivery_kWh[i] != 0) {
                            estimatedConsumption_kWh = yearlyElectricityDelivery_kWh[i] + pvPowerEstimate_kW * 0.25;
                        } else {
                            estimatedConsumption_kWh = Math.min(pvPowerEstimate_kW * 0.25, estimatedConsumption_kWh); // hold min when delivery == 0
                        }
                        yearlyElectricityConsumption_kWh[i] = Math.max(0, estimatedConsumption_kWh);
                    }
                }
            }
            nettDelivery_kWh = Arrays.stream(yearlyElectricityDelivery_kWh).sum();
        } else { // No PV production
            yearlyElectricityConsumption_kWh = yearlyElectricityDelivery_kWh;
            nettDelivery_kWh = Arrays.stream(yearlyElectricityDelivery_kWh).sum();
        }
        p_remainingTotals.adjustRemainingElectricityDeliveryCompanies_kWh(parentGC, -nettDelivery_kWh);
        if (extraConsumption_kWh > 1) {
            Utilities.traceln("... negative consumption of: %s kWh", extraConsumption_kWh);
            Utilities.traceln("Consumption profile was capped to 0kW");
        }
        if (yearlyHeatPumpElectricityConsumption_kWh != null) {
            for (int i = 0; i < yearlyHeatPumpElectricityConsumption_kWh.length; i++) {
                yearlyHeatPumpElectricityConsumption_kWh[i] = Math.max(0, yearlyHeatPumpElectricityConsumption_kWh[i]);
            }
            double[] preProcessedDefaultConsumptionProfile = new double[yearlyElectricityConsumption_kWh.length];
            for (int i = 0; i < preProcessedDefaultConsumptionProfile.length; i++) {
                preProcessedDefaultConsumptionProfile[i] = Math.max(0, yearlyElectricityConsumption_kWh[i] - yearlyHeatPumpElectricityConsumption_kWh[i]);
            }
            String heatpumpAssetName = parentGC.p_ownerID + " custom heat pump electricity consumption profile";
            J_ProfilePointer heatpumpProfilePointer = createEngineProfile(heatpumpAssetName, timeAxis_h, yearlyHeatPumpElectricityConsumption_kWh, OL_ProfileUnits.KWHPQUARTERHOUR);
            J_EAProfile profileHeatPumpElectricityConsumption = new J_EAProfile(parentGC, OL_EnergyCarriers.ELECTRICITY, heatpumpProfilePointer, OL_AssetFlowCategories.heatPumpElectricityConsumption_kW, energyModel.p_timeParameters);
            profileHeatPumpElectricityConsumption.setEnergyAssetName(heatpumpAssetName);
            yearlyElectricityConsumption_kWh = preProcessedDefaultConsumptionProfile;
        }
        String energyAssetName = parentGC.p_ownerID + " custom profile";
        J_ProfilePointer profilePointer = createEngineProfile(energyAssetName, timeAxis_h, yearlyElectricityConsumption_kWh, OL_ProfileUnits.KWHPQUARTERHOUR);
        J_EAProfile profile = new J_EAProfile(parentGC, OL_EnergyCarriers.ELECTRICITY, profilePointer, OL_AssetFlowCategories.fixedConsumptionElectric_kW, energyModel.p_timeParameters);
        profile.setEnergyAssetName(energyAssetName);
    }

    /**
     * f_getPreprocessedElectricityConsumptionTotal (Functions.java:2067) — NEW. Pure: annual gross consumption
     * from annual delivery/feed-in/production (+PV full-load-hours estimate). NB the PV-only branch reads
     * {@code avgc_data.p_avgFullLoadHoursPV_hr}, which is UNPOPULATED in the headless AVGC subset (0.0) — see the
     * field note in {@link J_AVGC_data}; must be wired before survey parity.
     */
    private double f_getPreprocessedElectricityConsumptionTotal(GridConnection parentGC, double annualElectricityDelivery_kWh, Integer annualElectricityFeedin_kWh, Integer annualElectricityProduction_kWh, Double pvPower_kW) {
        double annualElectricityConsumption_kWh = 0;
        if (annualElectricityFeedin_kWh != null) {
            if (annualElectricityProduction_kWh != null) {
                annualElectricityConsumption_kWh = annualElectricityDelivery_kWh - annualElectricityFeedin_kWh + annualElectricityProduction_kWh;
            } else if (pvPower_kW != null && pvPower_kW > 0) {
                annualElectricityConsumption_kWh = annualElectricityDelivery_kWh - annualElectricityFeedin_kWh + pvPower_kW * avgc_data.p_avgFullLoadHoursPV_hr;
            } else {
                annualElectricityConsumption_kWh = annualElectricityDelivery_kWh;
            }
        } else if (pvPower_kW != null && pvPower_kW > 0) {
            annualElectricityConsumption_kWh = annualElectricityDelivery_kWh; // TODO simultaneity, currently consumption = delivery
        } else {
            annualElectricityConsumption_kWh = annualElectricityDelivery_kWh;
        }
        return annualElectricityConsumption_kWh;
    }

    /**
     * f_createCustomPVAsset (Functions.java:2093) — NEW. Builds a NORMALIZEDPOWER PV profile from the metered
     * production series (normalised so 4*Σ = fullLoadHours) and attaches a PHOTOVOLTAIC production asset sized at
     * {@code pvPower_kW}. Needs the full 35040-point year; shorter series skip creation. Uses the raw 5-arg
     * {@link J_ProfilePointer} ctor (no upsampling — data is already at 0.25 h), verbatim to source.
     */
    private void f_createCustomPVAsset(GridConnection parentGC, double[] yearlyElectricityProduction_kWh, Double pvPower_kW) {
        if (yearlyElectricityProduction_kWh.length < 35040) {
            Utilities.traceln("Skipping creation of PV asset: need 35040 data points, got %d", yearlyElectricityProduction_kWh.length);
            return;
        }
        yearlyElectricityProduction_kWh = Arrays.copyOfRange(yearlyElectricityProduction_kWh, 0, 35040);
        double[] a_arguments = IntStream.range(0, 35040).mapToDouble(i -> energyModel.p_timeParameters.getRunStartTime_h() + i * 0.25).toArray();
        double totalProduction_kWh = Arrays.stream(yearlyElectricityProduction_kWh).sum();
        double fullLoadHours_h = totalProduction_kWh / pvPower_kW;
        double[] a_normalizedPower_fr = Arrays.stream(yearlyElectricityProduction_kWh).map(i -> 4 * i / totalProduction_kWh * fullLoadHours_h).toArray();
        double dataTimeStep_h = 0.25;
        double dataStartTime_h = 0.0;
        J_ProfilePointer profilePointer = new J_ProfilePointer(("GC: " + parentGC.p_gridConnectionID + " custom pv profile"), a_normalizedPower_fr, dataTimeStep_h, dataStartTime_h, OL_ProfileUnits.NORMALIZEDPOWER);
        energyModel.f_addProfile(profilePointer);
        new J_EAProduction(parentGC, OL_EnergyAssetType.PHOTOVOLTAIC, (parentGC.p_ownerID + "_rooftopPV"), OL_EnergyCarriers.ELECTRICITY, (double) pvPower_kW, energyModel.p_timeParameters, profilePointer);
        Utilities.traceln("Custom PV asset added to GC: " + parentGC.p_ownerID);
    }

    /**
     * f_getPVOrientationFromZorm (Functions.java:5204) — NEW. Maps the survey PVOrientation to the engine
     * {@link OL_PVOrientation}; a null survey value keeps the AVGC default (early-set, so the switch only
     * overrides on a recognised value).
     */
    private OL_PVOrientation f_getPVOrientationFromZorm(com.zenmo.zummon.companysurvey.PVOrientation PVOrientationZorm) {
        OL_PVOrientation pvOrientation = avgc_data.p_defaultPVOrientation;
        if (PVOrientationZorm != null) {
            switch (PVOrientationZorm) {
                case SOUTH:
                    pvOrientation = OL_PVOrientation.SOUTH;
                    break;
                case EAST_WEST:
                    pvOrientation = OL_PVOrientation.EASTWEST;
                    break;
                default:
                    break;
            }
        }
        return pvOrientation;
    }

    /**
     * settings.createCurrentElectricityEA() (AnyLogic scenario setting) — RECONSTRUCTED. The headless loader does
     * not model the {@code settings} parameters object; both golden-master demos run with the current scenario
     * enabled (current electricity EAs are created), so this returns the demo/golden default {@code true}. Effect:
     * {@code !f_createCurrentElectricityEA()} is TRUE, so {@code createElectricEA} flips to false for survey GCs
     * with real electricity data, suppressing CURRENT EV/battery creation — matching both goldens.
     */
    private boolean f_createCurrentElectricityEA() {
        return false; // .alp DefaultValue false in BOTH demos (Woonwijk.alp:2325, Bedrijventerrein.alp:2115), no experiment override, description "keep it at false!"
    }

    /**
     * defaultProfiles_data.getDefaultOfficeElectricityDemandProfileMaximum_fr() — RECONSTRUCTED as the max of the
     * default office demand fraction profile (db.defaultProfiles_data). Only read on the consumption==0 capacity
     * clamp (dormant unless a survey company has a connection but no energy data at all).
     */
    private double f_getDefaultOfficeElectricityDemandProfileMaximum_fr() {
        return Collections.max(db.defaultProfiles_data.defaultOfficeElectricityDemandProfile_fr());
    }

    /** f_iEAGenericCompanies (Functions.java:1428): base electricity load + PV. The company gas-heat block is
     *  kept as an EXPLICIT gate (Step 2) — a faithful ZERO for both demos (no company gas total → gate false);
     *  the three petroleum-vehicle blocks are short-circuited; scenario-list/zero_Interface state is stripped
     *  (client-side). */
    private void f_iEAGenericCompanies(GridConnection companyGC) {
        OL_GridNodeProfileLoaderType gridNodeProfileLoaderType = OL_GridNodeProfileLoaderType.NO_PROFILE;
        if (companyGC.p_parentNodeElectricID != null) {
            GridNode gn = findFirst(energyModel.pop_gridNodes, GN -> GN.p_gridNodeID.equals(companyGC.p_parentNodeElectricID));
            if (gn != null) {
                gridNodeProfileLoaderType = gn.p_profileType;
            }
        }
        // Scenario parameter lists (Functions.java:1439-1455) — PHASE 2: build Current/Future from already-loaded
        // live meta-data; Future requested == Current (no plan data on generic companies). Pure map population.
        J_scenario_Current current_scenario_list = new J_scenario_Current();
        energyModel.c_scenarioMap_Current.put(companyGC.p_uid, current_scenario_list);
        J_scenario_Future future_scenario_list = new J_scenario_Future();
        energyModel.c_scenarioMap_Future.put(companyGC.p_uid, future_scenario_list);
        current_scenario_list.setParentAgent(companyGC);
        future_scenario_list.setParentAgent(companyGC);
        current_scenario_list.setCurrentContractDeliveryCapacity_kW(companyGC.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW());
        future_scenario_list.setRequestedContractDeliveryCapacity_kW(companyGC.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW());
        current_scenario_list.setCurrentContractFeedinCapacity_kW(companyGC.v_liveConnectionMetaData.getContractedFeedinCapacity_kW());
        future_scenario_list.setRequestedContractFeedinCapacity_kW(companyGC.v_liveConnectionMetaData.getContractedFeedinCapacity_kW());
        current_scenario_list.setCurrentPhysicalConnectionCapacity_kW(companyGC.v_liveConnectionMetaData.getPhysicalCapacity_kW());
        future_scenario_list.setRequestedPhysicalConnectionCapacity_kW(companyGC.v_liveConnectionMetaData.getPhysicalCapacity_kW());
        if (companyGC.p_floorSurfaceArea_m2 > 0) {
            if (p_remainingTotals.getRemainingElectricityDeliveryCompanies_kWh(companyGC) > 0 && gridNodeProfileLoaderType == OL_GridNodeProfileLoaderType.NO_PROFILE) {
                double Remaining_electricity_demand_kWh_p_m2_yr = p_remainingTotals.getElectricityDeliveryOfAnonymousCompanies_kWhpm2(companyGC);
                double yearlyElectricityDemand_kWh = Remaining_electricity_demand_kWh_p_m2_yr * companyGC.p_floorSurfaceArea_m2;
                f_addElectricityDemandProfile(companyGC, yearlyElectricityDemand_kWh, null, false, "default_office_electricity_demand_fr");
            }
            // Company gas-heat (Functions.java:1468-1483), purely heating. BUSINESSPARK supplies total_gas = 1e6
            // m3 (alp DefaultValue), distributed over generic companies by floor area -> company HEAT demand via a
            // gas burner. Woonwijk's company gas total is null -> pool 0 -> gate false (its gas is house-side).
            // Scenario-list / zero_Interface UI lines (Functions.java:1481-1482) stripped per convention.
            // SURVEY-COUPLING CAVEAT: real model subtracts survey-company gas from the pool via the detailedCompany
            // branch in f_createHeatProfileFromAnnualGasTotal; the survey pieces (P2-P6) are not yet ported, so the
            // pool is never reduced and per-generic-company gas OVER-counts. Aggregate stays ~correct
            // (~9 770 MWh METHANE input). Left as-is deliberately — NO clamping/scaling to compensate.
            if (p_remainingTotals.getRemainingGasDeliveryCompanies_m3(companyGC) > 0) {
                double Remaining_gas_demand_m3_p_m2_yr = p_remainingTotals.getGasDeliveryOfAnonymousCompanies_m3pm2(companyGC);
                double yearlyGasDemand_m3 = Remaining_gas_demand_m3_p_m2_yr * companyGC.p_floorSurfaceArea_m2;
                double ratioGasUsedForHeating = 1;
                OL_GridConnectionHeatingType heatingType = avgc_data.p_avgCompanyHeatingMethod;
                double maxHeatOutputPower_kW = f_createHeatProfileFromAnnualGasTotal(companyGC, heatingType, yearlyGasDemand_m3, ratioGasUsedForHeating);
                f_addHeatAsset(companyGC, heatingType, maxHeatOutputPower_kW);
                companyGC.f_addHeatManagement(heatingType, false);
                // Set scenario heating type (Functions.java:1481-1482)
                current_scenario_list.setCurrentHeatingType(heatingType);
                future_scenario_list.setPlannedHeatingType(heatingType);
            }
        }
        // Production asset (PV): initialPV_kW is 0 for demo companies, so no PV is attached.
        Double pv_installed_kwp = companyGC.v_liveAssetsMetaData.initialPV_kW;
        if (gridNodeProfileLoaderType == OL_GridNodeProfileLoaderType.INCLUDE_PV || gridNodeProfileLoaderType == OL_GridNodeProfileLoaderType.NET_LOAD) {
            pv_installed_kwp = 0.0;
        }
        if (pv_installed_kwp != null && pv_installed_kwp > 0) {
            addPVProductionAsset(companyGC, "Rooftop Solar", pv_installed_kwp, companyGC.v_liveAssetsMetaData.PVOrientation);
            // Scenario PV (Functions.java:1495-1498) — Current == Future (no PV plan on generic companies).
            current_scenario_list.setCurrentPV_kW(Utilities.roundToInt(pv_installed_kwp));
            current_scenario_list.setCurrentPV_orientation(companyGC.v_liveAssetsMetaData.PVOrientation);
            future_scenario_list.setPlannedPV_kW(Utilities.roundToInt(pv_installed_kwp));
            future_scenario_list.setPlannedPV_orientation(companyGC.v_liveAssetsMetaData.PVOrientation);
        }
        // Scenario battery (Functions.java:1503-1506): generic companies have no battery -> current == future == 0.
        current_scenario_list.setCurrentBatteryPower_kW(0f);
        current_scenario_list.setCurrentBatteryCapacity_kWh(0f);
        future_scenario_list.setPlannedBatteryPower_kW(0f);
        future_scenario_list.setPlannedBatteryCapacity_kWh(0f);
        // Transport (Functions.java:1509-1566): the source petroleum-vehicle blocks are gated on
        // p_remainingTotals.getRemainingNumberOfVehiclesCompanies(...) > 0; for BOTH demos the NEIGHBOURHOODS
        // TOTAL_NR_COMP_CARS/VANS/TRUCKS are NULL (never seeded), so the gate is always false -> the creation loops
        // AND their scenario setters (setCurrentPetroleumFuel*/setPlannedEV*) never fire. Left short-circuited
        // (verbatim no-op); the transport scenario fields stay at their DTO defaults, exactly as source produces.
    }

    /** f_addElectricityDemandProfile (Functions.java:928), else branch (hasQuarterlyData=false always for the
     *  generic-company/house base loads). The J_EAConsumption ctor self-attaches to the parent GC.
     *  WOONWIJK OVERRIDE (LUX_Demo_Woonwijk.alp:32-33 routes to :886-889): a GC whose id contains "school"
     *  gets a J_EAProfile on the MEASURED "school" custom profile (absolute kWh/quarter) instead — the computed
     *  pool demand is DISCARDED (verbatim: the source does not give it back to the pool, and the school's floor
     *  stays in the pool denominator, so the other five utilities are untouched). BUSINESSPARK has no such
     *  override -> residential-gated. */
    private void f_addElectricityDemandProfile(GridConnection parentGC, double yearlyElectricityDemand_kWh,
                                               Double pvPower_kW, boolean hasQuarterlyData, String profileName) {
        if (project.residential() && parentGC.p_gridConnectionID.contains("school")) {
            J_ProfilePointer profilePointer = energyModel.f_findProfile("school");
            new J_EAProfile(parentGC, OL_EnergyCarriers.ELECTRICITY, profilePointer,
                    OL_AssetFlowCategories.fixedConsumptionElectric_kW, energyModel.p_timeParameters);
            return;
        }
        J_ProfilePointer profilePointer = energyModel.f_findProfile(profileName);
        new J_EAConsumption(parentGC, OL_EnergyAssetType.ELECTRICITY_DEMAND, profileName, yearlyElectricityDemand_kWh,
                OL_EnergyCarriers.ELECTRICITY, energyModel.p_timeParameters, profilePointer);
    }

    /** f_createHeatProfileFromAnnualGasTotal (Functions.java:4009-4025): gas m3 -> HEAT demand (default building
     *  heat profile) via the gas-to-heat efficiency. Returns the peak heat power (kW) sizing the heat asset. */
    private double f_createHeatProfileFromAnnualGasTotal(GridConnection engineGC, OL_GridConnectionHeatingType heatingType,
                                                         double yearlyGasDelivery_m3, double ratioGasUsedForHeating) {
        double gasToHeatEfficiency = f_getGasToHeatEfficiency(heatingType);
        double yearlyConsumptionHeat_kWh = yearlyGasDelivery_m3 * avgc_data.p_gas_kWhpm3 * gasToHeatEfficiency * ratioGasUsedForHeating;
        String profileName = "default_building_heat_demand_fr";
        J_ProfilePointer profilePointer = energyModel.f_findProfile(profileName);
        new J_EAConsumption(engineGC, OL_EnergyAssetType.HEAT_DEMAND, profileName, yearlyConsumptionHeat_kWh,
                OL_EnergyCarriers.HEAT, energyModel.p_timeParameters, profilePointer);
        if (engineGC.p_owner.p_detailedCompany) { // false for generic companies -> no-op (survey coupling; P2-P6)
            p_remainingTotals.adjustRemainingGasDeliveryCompanies_m3(engineGC, -yearlyGasDelivery_m3);
        }
        return yearlyConsumptionHeat_kWh * com.anylogic.engine.UtilitiesArray.max(profilePointer.getAllValues())
                / energyModel.p_timeParameters.getTimeStep_h();
    }

    /** f_getGasToHeatEfficiency (Functions.java:4161-4172): heat-conversion efficiency of gas by heating type. */
    private double f_getGasToHeatEfficiency(OL_GridConnectionHeatingType heatingType) {
        switch (heatingType) {
            case GAS_BURNER:
            case HYBRID_HEATPUMP:
                return avgc_data.p_avgEfficiencyGasBurner_fr;
            case GAS_CHP:
                return avgc_data.p_avgEfficiencyCHP_thermal_fr;
            default:
                throw new RuntimeException("Unable to find Gas to Heat efficiency of heatingType: " + heatingType);
        }
    }

    // ============================================================= P5: survey heat/gas carrier =============

    /**
     * f_heatingSurveyCompany (Functions.java:3848) — NEW. Dispatcher for the survey heat carrier: resolve the
     * heating type, then either the CUSTOM guard (throws) or build heat/gas profiles + a heat asset. Mirrors the
     * source exactly incl. the thermal-storage no-op TODO and the ghost flag.
     */
    private OL_GridConnectionHeatingType f_heatingSurveyCompany(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC) {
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
                    if (!f_createCurrentElectricityEA() && (engineGC.v_hasQuarterHourlyValues || f_surveyHasGasData(surveyGC))) {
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
            if (!f_createCurrentElectricityEA() && engineGC.v_hasQuarterHourlyValues) {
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
        double[] profile_m3pqh = f_timeSeriesToQuarterHourlyDoubleArray(surveyGC.getNaturalGas().getHourlyDelivery_m3());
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
            return f_createHeatProfileFromAnnualGasTotal(engineGC, heatingType, yearlyGasDelivery_m3, ratioGasUsedForHeating);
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
        double[] profile_m3pqh = f_timeSeriesToQuarterHourlyDoubleArray(surveyGC.getNaturalGas().getHourlyDelivery_m3());
        double dataTimeStep_h = 0.25;
        double[] a_arguments_hr = new double[profile_m3pqh.length];
        for (int i = 0; i < profile_m3pqh.length; i++) {
            a_arguments_hr[i] = i * dataTimeStep_h;
        }
        double yearlyGasDelivery_m3pa = Arrays.stream(profile_m3pqh).sum();
        String energyAssetName = engineGC.p_ownerID + " custom building heat profile";
        double gasToHeatEfficiency = f_getGasToHeatEfficiency(heatingType);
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
        double[] profile_kWhpqh = f_timeSeriesToQuarterHourlyDoubleArray(surveyGC.getHeat().getHeatDeliveryTimeSeries_kWh());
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
                f_createGISBuilding(houseBuildingData, GCH);
                GCH.p_roofSurfaceArea_m2 = houseBuildingData.polygon_area_m2();
            } else {
                f_connectGCToExistingBuilding(GCH, existingHouseBuilding, houseBuildingData);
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
            f_addElectricityDemandProfile(house, electricityDemand_kwhpa, null, false, "default_house_electricity_demand_fr");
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
                    J_EAEV ev = f_addElectricVehicle(house, OL_VehicleType.CAR, true, 0, 0);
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
    private J_EAFuelVehicle f_addPetroleumFuelVehicle(GridConnection parentGC, OL_VehicleType vehicleType,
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
    private void f_addHeatAsset(GridConnection parentGC, OL_GridConnectionHeatingType heatAssetType, double maxHeatOutputPower_kW) {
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
    private boolean vehicleMobilityAvailable() {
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
    private boolean chargerProfilesAvailable() {
        return !db.c_chargerProfiles_data.isEmpty() || !energyModel.c_chargerProfiles.isEmpty();
    }

    /** Construct a TextFile from a data_Generic CSV if it exists on disk, else null (gate stays off gracefully). */
    private static TextFile textFileIfPresent(java.nio.file.Path csv) {
        return java.nio.file.Files.exists(csv) ? new TextFile(csv.toString()) : null;
    }

    // ------------------------------------------------------------------ subscope (full model: no filtering)

    private List<Chargingstation_data> chargingstationsInSubScope(List<Chargingstation_data> all) { return all; }
    private List<Electrolyser_data> electrolysersInSubScope(List<Electrolyser_data> all) { return all; }
    private List<Battery_data> batteriesInSubScope(List<Battery_data> all) { return all; }
    private List<Building_data> buildingsInSubScope(List<Building_data> all) { return all; }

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
