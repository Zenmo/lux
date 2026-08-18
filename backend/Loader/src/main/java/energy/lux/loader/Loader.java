package energy.lux.loader;
import java.util.LinkedHashSet;
import java.util.Set;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.actors.NationalEnergyMarket;
import energy.lux.engine.dataclasses.J_AVGC_data;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.loader.datarecords.ProjectData;
import energy.lux.loader.gridconnectionbuilders.BatteryBuilder;
import energy.lux.loader.gridconnectionbuilders.ChargingStationBuilder;
import energy.lux.loader.gridconnectionbuilders.CustomGCBuilder;
import energy.lux.loader.gridconnectionbuilders.ElectrolyserBuilder;
import energy.lux.loader.gridconnectionbuilders.GenericCompanyBuilder;
import energy.lux.loader.gridconnectionbuilders.HouseBuilder;
import energy.lux.loader.gridconnectionbuilders.SolarParkBuilder;
import energy.lux.loader.gridconnectionbuilders.WindFarmBuilder;
import energy.lux.loader.gridconnectionbuilders.ZormCompanyBuilder;
import energy.lux.loader.optionlists.OL_SurveyType;
import energy.lux.loader.temporary.LoaderRandom;

public final class Loader {

    //Always creates and builds new instance of EnergyModel
    private final EnergyModel energyModel = new EnergyModel();

    //Database path
    private final String dbBasePath;

    //Specific project data and settings
    private final ProjectData project;

    //User information
    private final User user;

    private J_AVGC_data avgc_data;

    private final Set<String> c_gridNodeIDsInScope = new LinkedHashSet<>();

    //Instance based, so when having multiple loaders in single model (only for parity and testing, can be removed later i think -> will become a global static);
    private final LoaderRandom random = new LoaderRandom.Seeded();

    //Default heating strategies
    private final DefaultHeatingStrategySettings defaultHeatingStrategySettings = new DefaultHeatingStrategySettings();
    
    //Slider gc initializer
    private final SliderGCBuilder sliderGCBuilder = new SliderGCBuilder();

    //AVGC data builder: Currently contains all hardcoded values used to create the J_AVGC_data class. -> Future will become reader from file.
    private final AVGCDataBuilder avgcDataBuilder = new AVGCDataBuilder();

    // The grid layer: the single GridOperator + the GridNode population it owns.
    private final GridNodeBuilder gridNodeBuilder = new GridNodeBuilder();

    // The dataset reader. Its c_*_data collections are handed to the builders as arguments.
    private final DataReader db = new DataReader();

    //Support builders
    private EnergyAssetCreator energyAssetCreator;
    private final GISBuilder gisBuilder = new GISBuilder();

    //Sets the default engine profiles that are needed for all models. Also loads in custom profiles if read by the DataReader
    private final EngineProfileBuilder engineProfileBuilder = new EngineProfileBuilder();

    // The per-GridConnection-type builders (energy.lux.loader.gridconnectionbuilders). Each owns one branch of
    // the build; this loader keeps the shared machinery they call back into and the CREATION ORDER below.
    private final ZormCompanyBuilder zormCompanyBuilder = new ZormCompanyBuilder();
    private final GenericCompanyBuilder genericCompanyBuilder = new GenericCompanyBuilder();
    private final SolarParkBuilder solarParkBuilder = new SolarParkBuilder();
    private final WindFarmBuilder windFarmBuilder = new WindFarmBuilder();
    private final ChargingStationBuilder chargingStationBuilder = new ChargingStationBuilder();
    private final ElectrolyserBuilder electrolyserBuilder = new ElectrolyserBuilder();
    private final BatteryBuilder batteryBuilder = new BatteryBuilder();
    private final HouseBuilder houseBuilder = new HouseBuilder();
    private final CustomGCBuilder customGCBuilder = new CustomGCBuilder();


    public Loader(String dbBasePath, ProjectData project, User user) {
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
        defaultHeatingStrategySettings.setDefaultHeatingStrategies(energyModel);

        // national energy market (single embedded agent AnyLogic auto-instantiates; wire it headless) ( We want to use this? Or remove it. Used to be default agent in energyModel (apparently), 1 battery management class used it to get the epex, most classes just read it from the pp itself);
        energyModel.nationalEnergyMarket = new NationalEnergyMarket();
        energyModel.nationalEnergyMarket.energyModel = energyModel;

        // --- read dataset (reloadDatabase=false: db.script authoritative) ---
        db.readDatabase(dbBasePath, project, user);
        
        // Remaining-totals manager + project company totals. Must precede the company creators.
        RemainingTotalsManager remainingTotalsManager = new RemainingTotalsManager(avgc_data);
        remainingTotalsManager.initializeModelTotals(project, user);

        //Support builder: needs to be created before other builders
        energyAssetCreator = new EnergyAssetCreator(energyModel, energyModel.p_timeParameters, avgc_data, random);

        // --- configure engine (f_configureEngine_default order) ---
        engineProfileBuilder.f_setEngineProfiles(db.defaultProfiles_data, db.c_customProfiles_data, energyModel);
        gridNodeBuilder.createGridOperator(project, energyModel);  // 1 GridOperator (coop/supplier null)
        gisBuilder.f_createGISRegions(db.c_neighbourhood_data, remainingTotalsManager);  // addNBH per neighbourhood (GIS drawing stripped)
        sliderGCBuilder.initializeSpecificSliderGC(db); // f_initializeSpecificSliderGC (order: after GISRegions, before gridNodes)
        gridNodeBuilder.f_createGridNodes(db.c_gridNode_data, project, energyModel, c_gridNodeIDsInScope);   // pop_gridNodes (must precede GCs; fills c_gridNodeIDsInScope)
        
        //Create Energy asset GCs
        solarParkBuilder.f_createSolarParks(SubScope.f_getSolarfarmsInSubScope(db.c_solarfarm_data), energyAssetCreator, gisBuilder, avgc_data, energyModel);
        windFarmBuilder.f_createWindFarms(SubScope.f_getWindfarmsInSubScope(db.c_windfarm_data), energyAssetCreator, gisBuilder, energyModel);
        chargingStationBuilder.f_createChargingStations(SubScope.f_getChargingstationsInSubScope(db.c_chargingstation_data), db.c_chargerProfiles_data, energyModel, energyAssetCreator, random, avgc_data);
        electrolyserBuilder.f_createElectrolysers(SubScope.f_getElectrolysersInSubScope(db.c_electrolyser_data), energyModel);
        batteryBuilder.f_createBatteries(SubScope.f_getBatteriesInSubScope(db.c_battery_data), energyModel, energyAssetCreator);

        //Create companies (Also influence the 'remaining totals'). -> Order matters: Always first zorm, then generic.
        if (project.survey_type() == OL_SurveyType.ZORM) {
            remainingTotalsManager = zormCompanyBuilder.f_createSurveyCompanies_Zorm(energyModel, db, gisBuilder, energyAssetCreator, avgc_data, user, project, remainingTotalsManager, c_gridNodeIDsInScope);
        }
        remainingTotalsManager = genericCompanyBuilder.f_createGenericCompanies(energyModel, SubScope.f_getBuildingsInSubScope(db.c_companyBuilding_data), gisBuilder, energyAssetCreator, avgc_data, remainingTotalsManager);
        
        //Create houses
        houseBuilder.f_createHouses(SubScope.f_getBuildingsInSubScope(db.c_houseBuilding_data), energyModel,
                energyAssetCreator, gisBuilder, avgc_data, random);

        //Create custom GCs: LAST GC builder, so it can look up and change anything the others made.
        customGCBuilder.buildCustomGC(energyModel, energyAssetCreator, gisBuilder, avgc_data);

        //After all 'agents' are created, initialize the engine: Last connections will be made.
        energyModel.f_initializeEngine();

        //Initialize the asset ordering for the buttons.
        InterfaceStartup.initialAssetOrdering(energyModel);

        db.close();
        return energyModel;
    }
}
