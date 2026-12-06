package energy.lux.loader;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.J_AVGC_data;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.loader.gridconnectionbuilders.BackupGeneratorGCBuilder;
import energy.lux.loader.gridconnectionbuilders.BatteryBuilder;
import energy.lux.loader.gridconnectionbuilders.ChargingStationBuilder;
import energy.lux.loader.gridconnectionbuilders.CustomGCBuilder;
import energy.lux.loader.gridconnectionbuilders.DistrictHeatingStationBuilder;
import energy.lux.loader.gridconnectionbuilders.ElectrolyserBuilder;
import energy.lux.loader.gridconnectionbuilders.GCNeighbourhoodBuilder;
import energy.lux.loader.gridconnectionbuilders.GenericCompanyBuilder;
import energy.lux.loader.gridconnectionbuilders.HouseBuilder;
import energy.lux.loader.gridconnectionbuilders.ParkingSpaceBuilder;
import energy.lux.loader.gridconnectionbuilders.SolarParkBuilder;
import energy.lux.loader.gridconnectionbuilders.WindFarmBuilder;
import energy.lux.loader.gridconnectionbuilders.ZormCompanyBuilder;
import energy.lux.loader.datareader.AVGCDataReader;
import energy.lux.loader.optionlists.OL_SurveyType;
import energy.lux.loader.temporary.LoaderRandom;
import energy.lux.loader.datareader.DataReader;

/**
 * The Default loader thats builds the energymodel using 'helper builders' To override certain functions, 
 * you can extend the (helper) loader/builder(s), override them there, and insert the extended classes in the loader. 
 */
@lombok.Builder
public class Loader {

    //Always creates and builds new instance of EnergyModel
    @lombok.Builder.Default
    private final EnergyModel energyModel = new EnergyModel();

    //Specific project data and settings (no default: must be supplied!)
    @lombok.NonNull
    private final LoaderProjectSettings project;

    //User information: access rights per run (no default: must be supplied!)
    @lombok.NonNull
    private final User user;

    @lombok.Builder.Default
    private final Set<String> c_gridNodeIDsInScope = new LinkedHashSet<>();

    //Instance based, so when having multiple loaders in single model (only for parity and testing, can be removed later i think -> will become a global static);
    @lombok.Builder.Default
    private final LoaderRandom random = new LoaderRandom.Seeded();

    //Default heating strategies
    @lombok.Builder.Default
    private final DefaultHeatingStrategySettings defaultHeatingStrategySettings = new DefaultHeatingStrategySettings();

    //Slider gc initializer
    @lombok.Builder.Default
    private final SliderGCBuilder sliderGCBuilder = new SliderGCBuilder();

    //AVGC data reader: Reads the J_AVGC_data values from the AVGC_data Excel in the Loader data folder.
    @lombok.Builder.Default
    private final AVGCDataReader avgcDataReader = new AVGCDataReader();

    // The grid layer: the single GridOperator + the GridNode population it owns.
    @lombok.Builder.Default
    private final GridNodeBuilder gridNodeBuilder = new GridNodeBuilder();

    // The dataset reader. Its c_*_data collections are handed to the builders as arguments.
    @lombok.Builder.Default
    private final DataReader db = new DataReader();

    //Support builders
    @lombok.Builder.Default
    private final EnergyAssetCreator energyAssetCreator = new EnergyAssetCreator();
    @lombok.Builder.Default
    private final GISBuilder gisBuilder = new GISBuilder();

    //Sets the default engine profiles that are needed for all models. Also loads in custom profiles if read by the DataReader
    @lombok.Builder.Default
    private final EngineProfileBuilder engineProfileBuilder = new EngineProfileBuilder();

    // The per-GridConnection-type builders
    @lombok.Builder.Default
    private final SolarParkBuilder solarParkBuilder = new SolarParkBuilder();
    @lombok.Builder.Default
    private final WindFarmBuilder windFarmBuilder = new WindFarmBuilder();
    @lombok.Builder.Default
    private final ChargingStationBuilder chargingStationBuilder = new ChargingStationBuilder();
    @lombok.Builder.Default
    private final ElectrolyserBuilder electrolyserBuilder = new ElectrolyserBuilder();
    @lombok.Builder.Default
    private final BatteryBuilder batteryBuilder = new BatteryBuilder();
    @lombok.Builder.Default
    private final BackupGeneratorGCBuilder backupGeneratorGCBuilder = new BackupGeneratorGCBuilder();
    @lombok.Builder.Default
    private final DistrictHeatingStationBuilder districtHeatingStationBuilder = new DistrictHeatingStationBuilder();
    @lombok.Builder.Default
    private final ParkingSpaceBuilder parkingSpaceBuilder = new ParkingSpaceBuilder();    
    @lombok.Builder.Default
    private final ZormCompanyBuilder zormCompanyBuilder = new ZormCompanyBuilder();
    @lombok.Builder.Default
    private final GenericCompanyBuilder genericCompanyBuilder = new GenericCompanyBuilder();
    @lombok.Builder.Default
    private final HouseBuilder houseBuilder = new HouseBuilder();
    @lombok.Builder.Default
    private final GCNeighbourhoodBuilder gcNeighbourhoodBuilder = new GCNeighbourhoodBuilder();
    @lombok.Builder.Default
    private final CustomGCBuilder customGCBuilder = new CustomGCBuilder();

    /** Whether the building service (BAG) was offline while the model loaded, so some buildings may be missing. */
    public boolean isBAGApiOffline() {
        return zormCompanyBuilder.isBAGApiOffline();
    }


    public EnergyModel loadAndBuild() {

        //Random stream reset
        com.anylogic.engine.Agent.resetRandomStream();

        // Load the AVGC data. BEFORE the time parameters.
        J_AVGC_data avgc_data = avgcDataReader.buildAVGCData(project);
        energyModel.avgc_data = avgc_data;

        //Initialize time parameters/variables
        initializeTimeParameters(project, energyModel);

        //Set DefaultHeatingStrategies in Engine
        defaultHeatingStrategySettings.setDefaultHeatingStrategies(energyModel);

        //Read the data Excels and CSVs
        db.read(project, user);

        //Initialize remaining-totals manager. Must precede the company and GISRegion creators.
        RemainingTotalsManager remainingTotalsManager = new RemainingTotalsManager(avgc_data);
        remainingTotalsManager.initializeModelTotals(project, user);

        //Configure engine
        engineProfileBuilder.f_setEngineProfiles(db.defaultProfiles_data, db.c_customProfiles_data, energyModel);
        gridNodeBuilder.createGridOperator(project, energyModel);

        //Create GISRegions -> Also fills remaining totals (Needs to always happen before companies are made!).
        gisBuilder.f_createGISRegions(db.c_neighbourhood_data, remainingTotalsManager, energyModel);

        //InitializeSpecificSliderGC (order: after GISRegions, before gridNodes)
        sliderGCBuilder.initializeSpecificSliderGC(db);

        // pop_gridNodes (must precede GCs; fills gridNodeIDsInScope)
        Set<String> GNIDsInScope = gridNodeBuilder.f_createGridNodes(db, project, energyAssetCreator, gisBuilder, energyModel);

        //Create Energy asset GCs
        solarParkBuilder.f_createSolarParks(SubScope.f_getSolarfarmsInSubScope(db.c_solarfarm_data, GNIDsInScope, project), energyAssetCreator, gisBuilder, avgc_data, energyModel);
        windFarmBuilder.f_createWindFarms(SubScope.f_getWindfarmsInSubScope(db.c_windfarm_data, GNIDsInScope, project), energyAssetCreator, gisBuilder, energyModel);
        chargingStationBuilder.f_createChargingStations(SubScope.f_getChargingstationsInSubScope(db.c_chargingstation_data, GNIDsInScope, project), db.c_chargerProfiles_data,
                                                        energyModel, energyAssetCreator, gisBuilder, random, avgc_data);
        electrolyserBuilder.f_createElectrolysers(SubScope.f_getElectrolysersInSubScope(db.c_electrolyser_data, GNIDsInScope, project), gisBuilder, energyModel);
        batteryBuilder.f_createBatteries(SubScope.f_getBatteriesInSubScope(db.c_battery_data, GNIDsInScope, project), energyModel, energyAssetCreator, gisBuilder);
        backupGeneratorGCBuilder.f_createBackupGenerators(SubScope.f_getBackupGeneratorsInSubScope(db.c_backupGenerators, GNIDsInScope, project), gisBuilder, energyModel);
        districtHeatingStationBuilder.f_createDistrictHeatingStations(SubScope.f_getDistrictHeatingStationsInSubScope(db.c_districtHeatingStation_data, GNIDsInScope, project), gisBuilder, avgc_data, energyModel);
        parkingSpaceBuilder.f_createParkingSpaces(SubScope.f_getParkingSpacesInSubScope(db.c_parkingSpace_data, GNIDsInScope, project), gisBuilder, energyModel);

        //Create companies (Also influence the 'remaining totals'). -> Order matters: Always first zorm, then generic.
        if (project.survey_type() == OL_SurveyType.ZORM) {
            remainingTotalsManager = zormCompanyBuilder.f_createSurveyCompanies_Zorm(energyModel, db, gisBuilder, energyAssetCreator, avgc_data, user, project,
                                                                                     remainingTotalsManager, GNIDsInScope, random);
        }
        remainingTotalsManager = genericCompanyBuilder.f_createGenericCompanies(energyModel, SubScope.f_getBuildingsInSubScope(db.c_companyBuilding_data, GNIDsInScope, project),
                                                                                gisBuilder, energyAssetCreator, avgc_data, remainingTotalsManager, random);
        
        //Create houses
        houseBuilder.f_createHouses(SubScope.f_getBuildingsInSubScope(db.c_houseBuilding_data, GNIDsInScope, project), energyModel, energyAssetCreator, gisBuilder,
                                    avgc_data, random, db.spaceHeatingAndResidentsLookupTablePBL, db.DHWAndCookingLookupTablePBL, db.map_nrOfResidentsToDHWProfiles_data);

        //Spread measured grid node loads over the houses and companies below them (needs all of them built)
        gridNodeBuilder.f_distributeGridNodeProfiles(energyModel);

        //Create GCNeighbourhoods
        gcNeighbourhoodBuilder.f_createGCNeighbourhoods(db.c_GCNeighbourhood_data, energyAssetCreator, gisBuilder, avgc_data, energyModel);

        //Create custom GCs: LAST GC builder, so it can look up and change anything the others made as well.
        customGCBuilder.buildCustomGC(energyModel, energyAssetCreator, gisBuilder, avgc_data);


        //Create remaining GIS_objects (pure visual)
        gisBuilder.f_createGISParcels(db.c_parcel_data, energyModel);
        gisBuilder.f_createRemainingBuildings(db.c_remainingBuilding_data, energyModel);
        gisBuilder.f_createGISCables(db.c_cable_data, energyModel);

        //After all 'agents' are created, initialize the engine: Last connections will be made.
        energyModel.f_initializeEngine();

        //Initialize the asset ordering for the buttons.
        InterfaceStartup.initialAssetOrdering(energyModel);

        db.close();
        return energyModel;
    }

    /**
     * Time parameters/variables on the engine.
     */
    protected void initializeTimeParameters(LoaderProjectSettings project, EnergyModel energyModel) {
        energyModel.p_timeParameters = new J_TimeParameters(
                project.time_step_h(),
                project.start_year(),
                project.run_start_time_h(),
                project.run_start_time_h() + project.sim_duration_h(),
                project.summer_week_number(),
                project.winter_week_number());

        energyModel.p_timeVariables = new J_TimeVariables(); // Maybe move to constructor of EnergyModel ?
    }
}
