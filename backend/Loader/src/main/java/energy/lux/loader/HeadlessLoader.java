package energy.lux.loader;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.anylogic.engine.TextFile;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.actors.NationalEnergyMarket;
import energy.lux.engine.dataclasses.J_AVGC_data;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.gis.GIS_Building;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.loader.datarecords.BatteryData;
import energy.lux.loader.datarecords.BuildingData;
import energy.lux.loader.datarecords.ChargingstationData;
import energy.lux.loader.datarecords.ElectrolyserData;
import energy.lux.loader.datarecords.ProjectData;
import energy.lux.loader.datarecords.SolarfarmData;
import energy.lux.loader.datarecords.WindfarmData;
import energy.lux.loader.gridconnectionbuilders.BatteryBuilder;
import energy.lux.loader.gridconnectionbuilders.ChargingStationBuilder;
import energy.lux.loader.gridconnectionbuilders.ElectrolyserBuilder;
import energy.lux.loader.gridconnectionbuilders.GenericCompanyBuilder;
import energy.lux.loader.gridconnectionbuilders.HouseBuilder;
import energy.lux.loader.gridconnectionbuilders.SolarParkBuilder;
import energy.lux.loader.gridconnectionbuilders.WindFarmBuilder;
import energy.lux.loader.gridconnectionbuilders.ZormCompanyBuilder;
import energy.lux.loader.optionlists.OL_SurveyType;
// load-bearing: outranks com.zenmo.zummon.companysurvey.GridConnection from the wildcard above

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
    public final ProjectData project;
    public final Set<String> c_gridNodeIDsInScope = new LinkedHashSet<>();
    public J_AVGC_data avgc_data;
    public ZeroDatabase db;

    // Stage B: RemainingTotals distribution of the project company totals + the project/user value objects +
    // the injectable loader RNG (only CS1 charging draws it for BUSINESSPARK; see LoaderRandom).
    public J_RemainingTotalsManager p_remainingTotals;
    public final User user;
    public final LoaderRandom random = new LoaderRandom.Seeded();

    //Default heating strategies
    private final DefaultHeatingStrategyDefinition defaultHeatingStrategyDefinition = new DefaultHeatingStrategyDefinition();
    
    //Slider gc initializer
    private final SliderGCBuilder sliderGCBuilder = new SliderGCBuilder();

    // The model-wide generic averages (f_setAVGC_data); the project is handed to buildAVGCData, not held here.
    private final AVGCDataBuilder avgcDataBuilder = new AVGCDataBuilder();

    // The GIS layer (neighbourhood bookkeeping + the per-building GIS_Building objects the map is served from).
    public final GISBuilder gisBuilder = new GISBuilder(this);

    // The grid layer: the single GridOperator + the GridNode population it owns.
    private final GridNodeBuilder gridNodeBuilder = new GridNodeBuilder(this);


    // The per-GridConnection-type builders (energy.lux.loader.gridconnectionbuilders). Each owns one branch of
    // the build; this loader keeps the shared machinery they call back into and the CREATION ORDER below.
    private final ZormCompanyBuilder zormCompanyBuilder = new ZormCompanyBuilder(this);
    private final GenericCompanyBuilder genericCompanyBuilder = new GenericCompanyBuilder(this);
    private final SolarParkBuilder solarParkBuilder = new SolarParkBuilder();
    private final WindFarmBuilder windFarmBuilder = new WindFarmBuilder();
    private final ChargingStationBuilder chargingStationBuilder = new ChargingStationBuilder(this);
    private final ElectrolyserBuilder electrolyserBuilder = new ElectrolyserBuilder(this);
    private final BatteryBuilder batteryBuilder = new BatteryBuilder(this);
    private final HouseBuilder houseBuilder = new HouseBuilder(this);

    // The energy-asset creators, shared by every builder above. NOT a field initializer: it snapshots
    // p_remainingTotals / project / avgc_data / p_timeParameters, none of which exist until loadAndBuild has
    // run its config phase — so it is constructed there (see the assignment) and read via this field at call
    // time by the builders, which are themselves built before it.
    public EnergyAssetCreator energyAssetCreator;

    // The profile layer (pp_* reference pointers + every named/per-GC profile). Also not a field initializer:
    // it needs db, which only exists once loadAndBuild has opened the dataset.
    public EngineProfileBuilder engineProfileBuilder;

    // f_addHeatAssetsToHouses accumulator (Zero_Loader.Variables p_totalSpaceHeatDemand_kwhpa): summed
    // space-heat demand across houses, used only for AVGC PBL-lossfactor calibration (no run/results impact).
    public double totalSpaceHeatDemand_kwhpa;

    // Honest counter for a documented input-data gap (reported by the app entry): charging-session builds
    // skipped for want of the CHARGERPROFILES pool.
    public int chargingSessionSkips;

    /** Survey (ZORM) company GridConnections created (P3). 0 for Woonwijk / fixture-less BUSINESSPARK. */
    public int surveyCompanyGCCount() { return zormCompanyBuilder.surveyCompanyGCCount(); }

    /** Charging-session (or default-EV) builds skipped for want of the CHARGERPROFILES pool (input-data gap). */
    public int chargingSessionSkips() { return chargingSessionSkips; }

    public HeadlessLoader(String dbBasePath, ProjectData project, User user) {
        this.dbBasePath = dbBasePath;
        this.project = project;
        this.user = user;
    }

    /** Mirrors f_startUpLoader_default up to (not including) the rapid run. Returns the initialized model. */
    public EnergyModel loadAndBuild() {

        //Random stream reset
        com.anylogic.engine.Agent.resetRandomStream();

        // Initialize the engine (should happen in constructor right?)
        energyModel.onCreate();

        // Load the AVGC data. BEFORE the time parameters: monthStartHours now lives on avgc_data.
        avgc_data = avgcDataBuilder.buildAVGCData(project);

        //Initialize time parameters/variables
        // Map that contains data, with key per year, and value a pair where pair.getFirst() ==
        // summertimeStartHour and pair.getSecond() == winterTimeStartHour.
        // (original comment on AVGC_data.map_yearlySummerWinterTimeStartHour; the daylight-saving correction it
        //  fed - Zero_Loader Functions.java:4552 - is not ported, the headless run takes its window straight
        //  from ProjectData.runStartTime_h/runEndTime_h.)
        double[] monthStartHours = (project.start_year() % 4 == 0)
                ? avgc_data.leapYearMonthStartHours : avgc_data.defaultMonthStartHours;
        energyModel.p_timeParameters = new J_TimeParameters(
                project.time_step_h(), project.start_year(), monthStartHours,
                project.run_start_time_h(), project.run_end_time_h(),
                project.summer_week_number(), project.winter_week_number());
        energyModel.p_timeVariables = new J_TimeVariables(); // Maybe move to constructor of EnergyModel ?
        energyModel.avgc_data = avgc_data;

        //Set DefaultHeatingStrategies in Engine
        defaultHeatingStrategyDefinition.setDefaultHeatingStrategies(energyModel);

        // national energy market (single embedded agent AnyLogic auto-instantiates; wire it headless)
        energyModel.nationalEnergyMarket = new NationalEnergyMarket();
        energyModel.nationalEnergyMarket.energyModel = energyModel;

        // --- read dataset (reloadDatabase=false: db.script authoritative) ---
        db = new ZeroDatabase(dbBasePath, project);
        db.readDatabase();

        engineProfileBuilder = new EngineProfileBuilder(energyModel, db);

        // Remaining-totals manager + project company totals (f_startUpLoader_default:1896). Must precede the
        // company creators; seeds the "Remaining model total" backup from project_data
        // (total_electricity_consumption_companies_kWh_p_yr = 1e7) when User.NBHAccessType == FULL.
        p_remainingTotals = new J_RemainingTotalsManager(avgc_data);
        p_remainingTotals.initializeModelTotals(project, user);

        // Energy-asset creators. Built HERE (not as a field initializer) because it captures p_remainingTotals,
        // which only exists as of the two lines above; every GridConnection builder reaches it through this
        // loader at call time, so it just has to exist before the first f_create* below.
        energyAssetCreator = new EnergyAssetCreator(energyModel, energyModel.p_timeParameters, avgc_data, this);

        java.nio.file.Path dataGeneric = java.nio.file.Path.of(dbBasePath).getParent().getParent().resolve("data_Generic");
        energyModel.p_truckTripsCsv     = textFileIfPresent(dataGeneric.resolve("inputTruckTripPatterns.csv"));
        energyModel.p_householdTripsCsv = textFileIfPresent(dataGeneric.resolve("AlbatrossProcessedVehicleTrips.csv"));
        energyModel.p_cookingPatternCsv = textFileIfPresent(dataGeneric.resolve("inputECookerPatterns.csv"));

        // --- configure engine (f_configureEngine_default order) ---
        engineProfileBuilder.f_setEngineProfiles();
        gridNodeBuilder.createGridOperator();  // 1 GridOperator (coop/supplier null)
        gisBuilder.f_createGISRegions();  // addNBH per neighbourhood (GIS drawing stripped)
        sliderGCBuilder.initializeSpecificSliderGC(db); // f_initializeSpecificSliderGC (order: after GISRegions, before gridNodes)
        gridNodeBuilder.f_createGridNodes();   // pop_gridNodes (must precede GCs; fills c_gridNodeIDsInScope)
        
        //Create GCs
        solarParkBuilder.f_createSolarParks(SubScope.f_getSolarfarmsInSubScope(db.c_solarfarm_data), energyAssetCreator, gisBuilder, avgc_data, energyModel);
        windFarmBuilder.f_createWindFarms(SubScope.f_getWindfarmsInSubScope(db.c_windfarm_data), energyAssetCreator, gisBuilder, energyModel);
        chargingStationBuilder.f_createChargingStations();
        electrolyserBuilder.f_createElectrolysers();
        batteryBuilder.f_createBatteries();
        if (project.survey_type() == OL_SurveyType.ZORM) {
            zormCompanyBuilder.f_createSurveyCompanies_Zorm();
        }
        genericCompanyBuilder.f_createGenericCompanies();
        houseBuilder.f_createHouses();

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

    public boolean f_isLocatedInActiveNBH(double latitude, double longitude) {
        return true;
    }

    /**
     * Whether a charger-profile pool exists (CHARGERPROFILES table present + decoded). Empty for Woonwijk —
     * and that is FAITHFUL: AnyLogic Woonwijk loads no charger profiles either (f_setChargerProfiles_data is
     * commented out, its model DB has no CHARGERPROFILES table, and data_Generic/ChargerProfileData.xlsx is an
     * orphan the model never opens). NOTE (corrected 2026-07-14): that does NOT mean Woonwijk chargers carry no
     * load in AnyLogic — the demo also skips the USES_CHARGING_SESSIONS column (bug-compat FALSE, see
     * ZeroDatabase.setChargingstation_data), so AnyLogic routes them into the default-EV branch and G1..G8 DO
     * carry ~54.6 MWh/yr of default-EV load (proven by the RESIDENTIAL_Huidige golden). Loading the xlsx here
     * would still be an UNFAITHFUL improvement. Do NOT flip this gate for Woonwijk.
     */
    public boolean chargerProfilesAvailable() {
        return !db.c_chargerProfiles_data.isEmpty() || !energyModel.c_chargerProfiles.isEmpty();
    }

    /** Construct a TextFile from a data_Generic CSV if it exists on disk, else null (gate stays off gracefully). */
    private static TextFile textFileIfPresent(java.nio.file.Path csv) {
        return java.nio.file.Files.exists(csv) ? new TextFile(csv.toString()) : null;
    }

}
