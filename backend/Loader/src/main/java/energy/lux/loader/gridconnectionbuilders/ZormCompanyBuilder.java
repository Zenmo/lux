package energy.lux.loader.gridconnectionbuilders;
import static com.anylogic.engine.UtilitiesCollection.findAll;
import static com.anylogic.engine.UtilitiesCollection.findFirst;

import com.anylogic.engine.*;
import com.zenmo.vallum.Vallum;
import com.zenmo.zummon.companysurvey.*;

import energy.lux.engine.*;
import energy.lux.engine.activitytrackers.J_ActivityTrackerTrips;
import energy.lux.engine.actors.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gis.*;
import energy.lux.engine.gridconnections.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.*;
import energy.lux.engine.optionlists.*;
import energy.lux.engine.utils.LUXMath;
import energy.lux.loader.EngineProfileBuilder;
import energy.lux.loader.EnergyAssetCreator;
import energy.lux.loader.GISBuilder;
import energy.lux.loader.utils.ConversionUtil;
import energy.lux.loader.utils.PBLUtil;
import energy.lux.loader.User;
import energy.lux.loader.datarecords.*;
import energy.lux.loader.optionlists.*;

import java.util.*;
import java.time.Instant;

import energy.lux.loader.LoaderProjectSettings;
import energy.lux.loader.RemainingTotalsManager;
import energy.lux.loader.temporary.LoaderRandom;
import energy.lux.loader.datareader.DataReader;

/**
 * Builds the survey ("Zorm") companies and their energy assets.
 *
 * <p><b>REMAINING TOTALS.</b> Every GC built here hangs off a {@code survey_owner} with
 * {@code p_detailedCompany = true} (set once per survey, never reassigned), so the source's
 * {@code if (p_owner.p_detailedCompany)} gate around each gas subtraction is always taken and is NOT written out
 * below -- the ELECTRICITY and GAS DELIVERY subtractions here run unconditionally. That gate is why this is the
 * only builder drawing those two pools down: {@code GenericCompanyBuilder} sets {@code p_detailedCompany = false}
 * (and {@code HouseBuilder} never touches the manager at all).
 *
 * <p>The delivery pools are NOT the whole manager, though. The VEHICLE pool
 * ({@code adjustRemainingNumberOfVehiclesCompanies}) is ungated and both this builder and
 * {@code GenericCompanyBuilder} draw it down; the anonymous-company and floor-surface DENOMINATORS
 * ({@code adjustTotalNumberOfAnonymousCompanies}, {@code adjustTotalFloorSurfaceAnonymousCompanies_m2},
 * {@code adjustRemainingNumberOfAnonymousCompaniesForVehicleType}) are written only by
 * {@code GenericCompanyBuilder}, which fills them before {@code finalizeRemainingTotalsDistributionCompanies}
 * and then spreads the leftovers over its companies.
 *
 * <p>The delivery subtractions live here rather than in {@code EnergyAssetCreator}: the creators return the
 * amount they consumed and this builder applies it.
 */
public class ZormCompanyBuilder {

    private static final double HOURS_PER_DAY = 24;
    private static final double HOURS_PER_WEEK = 7 * HOURS_PER_DAY;
    private static final double HOURS_PER_YEAR = 8760;

    private int v_numberOfSurveyCompanyGC;

    // Whether the building service (BAG) could not be reached the last time the survey companies were made.
    private boolean isBAGApiOffline;

    public ZormCompanyBuilder() {
    }

    public RemainingTotalsManager f_createSurveyCompanies_Zorm(EnergyModel energyModel, DataReader db, GISBuilder gisBuilder, EnergyAssetCreator energyAssetCreator, J_AVGC_data avgc_data, User user, LoaderProjectSettings project, RemainingTotalsManager p_remainingTotals, Set<String> c_gridNodeIDsInScope, LoaderRandom random) {
        //Start survey company GC counter
        v_numberOfSurveyCompanyGC = 0;
        isBAGApiOffline = false;

        //Get the survey data
        List<com.zenmo.zummon.companysurvey.Survey> surveys = getSurveys(project, user);
        Utilities.traceln("Size of survey List: %s", surveys.size());

        //Get the building data
        try{
            f_loadBagBuildings(db, surveys);
        }
        catch (Exception e){ //if the building service is down, go on without its buildings and remember it, so the screen can warn
            isBAGApiOffline = true;
            Utilities.traceln("BAG API is offline, het is mogelijk dat bepaalde panden niet zijn ingeladen!");
        }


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
            survey_owner.b_dataIsAccessible = f_getAccessOfSurveyGC(survey.getDataSharingAgreed(), survey.getId(), user, project);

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
                    List<BuildingData> buildings = f_getSurveyGCBuildingData(companyGC, gridConnection, db);

                    //Total new additional floor/roof surface area
                    double totalNewFloorSurfaceAreaGC_m2 = 0;
                    double totalNewRoofSurfaceAreaGC_m2 = 0;

                    //Create the GIS buildings
                    for (BuildingData buildingData : buildings) {
                        GIS_Building gisBuilding = findFirst(energyModel.pop_GIS_Buildings, b -> b.p_id != null && b.p_id.equals(buildingData.building_id())); // Check if building already exists in engine
                        if (gisBuilding != null) {
                            // Connect GC to existing building in engine
                            gisBuilder.f_connectGCToExistingBuilding(companyGC, gisBuilding, buildingData);
                        } else {
                            gisBuilding = gisBuilder.f_createGISBuilding(buildingData, companyGC, energyModel);
                        }

                        //Set name of building
                        if (gisBuilding.p_annotation == null) {
                            gisBuilding.p_annotation = companyGC.p_ownerID;
                        }

                        //Accumulate surface areas
                        totalNewFloorSurfaceAreaGC_m2 += buildingData.address_floor_surface_m2();
                        totalNewRoofSurfaceAreaGC_m2 += gisBuilding.p_roofSurfaceArea_m2;

                        //Grid point and heat point: the first building that has one decides.
                        //A building without them, like one from the building service, changes nothing.
                        if (companyGC.p_parentNodeElectricID == null) {
                            companyGC.p_parentNodeElectricID = buildingData.gridnode_id();
                        }
                        if (companyGC.v_scenarioMetaData.heatNodeID == null) {
                            companyGC.v_scenarioMetaData.heatNodeID = buildingData.heatnode_id();
                        }

                        //Energylabel and InsulationLabel
                        companyGC.p_energyLabel = PBLUtil.getWorstEnergyLabel(companyGC.p_energyLabel, buildingData.energy_label());
                        companyGC.p_insulationLabel = PBLUtil.getWorstInsulationLabel(companyGC.p_insulationLabel, buildingData.insulation_label());
                        // Bouwjaar, same rule as the two labels above: a GC spanning several panden keeps the
                        // OLDEST. 0 is "unset" (p_buildYear is a primitive), so it only ever loses. The year
                        // was already being read here — f_createBuildingData_Vallum fills it from
                        // `pand_data_vallum.getBouwjaar()` — it just had nowhere on the connection to go until
                        // p_buildYear moved from GCHouse up to GridConnection. Nothing in the calc loop reads
                        // it: its three readers all sit in HouseBuilder on a house reference.
                        Integer bouwjaar = buildingData.build_year();
                        if (bouwjaar != null && bouwjaar > 0
                                && (companyGC.p_buildYear <= 0 || bouwjaar < companyGC.p_buildYear)) {
                            companyGC.p_buildYear = bouwjaar;
                        }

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
                                BuildingData surveyBuildingData = findFirst(db.c_surveyCompanyBuilding_data, b -> b.building_id().equals(PID.getValue()));
                                if (surveyBuildingData != null) {
                                    companyGC.p_parentNodeElectricID = surveyBuildingData.gridnode_id();
                                    companyGC.v_scenarioMetaData.heatNodeID = surveyBuildingData.heatnode_id();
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
                        if (!db.f_isLocatedInActiveNBH(companyGC.p_latitude, companyGC.p_longitude, user)) {
                            companyGC.p_parentNodeElectricID = null;
                            companyGC.v_isActive = false;
                            v_numberOfSurveyCompanyGC--;
                        }
                    }

                    //Energy asset initialization
                    f_iEASurveyCompanies_Zorm(companyGC, gridConnection, energyModel, energyAssetCreator, avgc_data, project, p_remainingTotals, random);
                }
            }
        }

        //Return modified remaining totals
        return p_remainingTotals;
    }

    /** Fetches the buildings of the surveyed addresses from the building service (BAG). Throws when it cannot be reached. */
    protected void f_loadBagBuildings(DataReader db, List<com.zenmo.zummon.companysurvey.Survey> surveys) {
        db.map_buildingData_Vallum = com.zenmo.bag.ClientKt.byPandIds(com.zenmo.vallum.PandKt.allPandIdsOfSurveys(surveys));
    }

    /** Whether the building service (BAG) could not be reached, so some buildings may be missing from the model. */
    public boolean isBAGApiOffline() {
        return isBAGApiOffline;
    }

    protected List<com.zenmo.zummon.companysurvey.Survey> getSurveys(LoaderProjectSettings project, User user){
        //Connect with API to database
        Vallum vallum = new Vallum(user.VALLUM_CLIENT_ID(), user.VALLUM_CLIENT_SECRET());

        List<com.zenmo.zummon.companysurvey.Survey> surveys = new ArrayList<>();

        String[] zorm_project_names;

        if(project.zorm_project_names() != null){
            zorm_project_names = project.zorm_project_names();
        }
        else{
            zorm_project_names = new String[]{project.project_name()};
        }

        Instant v_projectDataLastChangedDate = vallum.getProjectLastModifiedAt(zorm_project_names[0]);
        //traceln("Data last changed date: %s", v_projectDataLastChangedDate);
        if(zorm_project_names.length>1) {
            for (int i = 1; i<zorm_project_names.length; i++) {
                if (vallum.getProjectLastModifiedAt(zorm_project_names[i]).isAfter(v_projectDataLastChangedDate)) {
                    v_projectDataLastChangedDate = vallum.getProjectLastModifiedAt(zorm_project_names[i]);
                }
            //traceln("Data last changed date: %s", v_projectDataLastChangedDate);
            }	
        }

        surveys = vallum.getEnabledSurveysByProjectNames(zorm_project_names);

        //Clear vallum user data
        user.clearVallumUser();

        return surveys;
    } 



    protected List<BuildingData> f_getSurveyGCBuildingData(GridConnection companyGC, com.zenmo.zummon.companysurvey.GridConnection vallumGC, DataReader db) {
        List<BuildingData> connectedBuildingsData = new ArrayList<BuildingData>();

        if (vallumGC.getPandIds() != null && !vallumGC.getPandIds().isEmpty()) {
            for (PandID PID : vallumGC.getPandIds()) {
                List<BuildingData> buildingsDataSameID = findAll(db.c_companyBuilding_data, b -> b.building_id().equals(PID.getValue()));
                BuildingData connectedBuildingData = null;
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
                } else if (db.map_buildingData_Vallum != null && !db.map_buildingData_Vallum.isEmpty()) {
                    // Create new building package
                    connectedBuildingData = f_createBuildingData_Vallum(companyGC, PID.getValue(), db);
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

    protected BuildingData f_createBuildingData_Vallum(GridConnection companyGC, String PandID, DataReader db) {
        com.zenmo.bag.Pand pand_data_vallum = db.map_buildingData_Vallum.get(PandID);

        BuildingData building_data_record = null;
        if (pand_data_vallum != null) { // Only happens if building has been selected in survey, that is no longer available in BAG (Destroyed for example).
            //Calculate surface area (reconstructed: JTS RD-metres area in place of the client-side GIS area()).
            double surfaceArea_m2 = pand_data_vallum.getGeometry().getArea();

            //Create a building_data record (builder, as in the source; unset fields stay null)
            building_data_record = BuildingData.builder()
                    .address_id("verblijfsobject." + PandID)
                    .building_id(PandID)
                    .streetname(companyGC.p_address.getStreetName())
                    .house_number(companyGC.p_address.getHouseNumber())
                    .house_letter(companyGC.p_address.getHouseLetter())
                    .house_addition(companyGC.p_address.getHouseAddition())
                    .postalcode(companyGC.p_address.getPostalcode())
                    .city(companyGC.p_address.getPostalcode())  // <-- FAITHFUL BUG: city set from postalcode (source l.2668)
                    .build_year(pand_data_vallum.getBouwjaar())  // int -> Integer
                    .status(pand_data_vallum.getStatus())
                    // purpose and extra_info are commented out in the source -> null
                    .address_floor_surface_m2(surfaceArea_m2)
                    .polygon_area_m2(surfaceArea_m2)
                    .annotation(companyGC.p_owner.p_actorID)
                    // gridnode_id (source l.2679), latitude and longitude are commented out in the source -> null
                    .polygon(pand_data_vallum.getGeometry().toString())
                    // 3D geometry and roof planes are keyed on the pand id, not on the survey, so they are
                    // looked up here rather than carried in. Without this a survey-selected building keeps
                    // its 2D footprint but silently loses its 3D shell: measured on businesspark, pand
                    // 0505100000069428 sat in Buildings3D with 85 surfaces and never reached the map.
                    .polygon_3d(db.map_building3D.get(PandID))
                    .roof_surfaces(db.map_roofSurfaces.getOrDefault(PandID, java.util.List.of()))
                    .use_pbl_data(false)
                    // gc_id, the contracted/consumption/pv fields, energy_label, has_private_parking,
                    // heating_type, heatnode_id and the PBL fields are not set by the source -> null
                    .build();
        } else {
            Utilities.traceln("WARNING: SELECTED BUILDING IN SURVEY IS NO LONGER IN THE BAG DATABASE -> BUILDING CAN/HAS NOT BE(EN) CREATED!");
        }

        return building_data_record;
    }

    /** f_getAccessOfSurveyGC (Functions.java:4806) — RETURNS_VALUE boolean. */
    protected boolean f_getAccessOfSurveyGC(boolean dataSharingAgreed, kotlin.uuid.Uuid companyUUID,
                                          User user, LoaderProjectSettings project) {
        // If public model: only dataSharingAgreed matters
        if (project.is_public_model()) {
            return dataSharingAgreed;
        }

        // If private model: several conditions allow access
        return  user.GCAccessType() == OL_UserGCAccessType.FULL ||
                dataSharingAgreed ||
                (user.GCAccessType() == OL_UserGCAccessType.SPECIFIED
                        && user.accessibleCompanyIDs() != null
                        && user.accessibleCompanyIDs().contains(companyUUID.toString()));
    }

    protected void f_iEASurveyCompanies_Zorm(GridConnection companyGC, com.zenmo.zummon.companysurvey.GridConnection gridConnection, EnergyModel energyModel, EnergyAssetCreator energyAssetCreator, J_AVGC_data avgc_data, LoaderProjectSettings project, RemainingTotalsManager p_remainingTotals, LoaderRandom random) {
        boolean createElectricEA = true;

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
                            companyGC.p_gridConnectionID, avgc_data.avgUtilityConnectionCapacity_kW());
                    contractedDeliveryCapacity_kW = avgc_data.avgUtilityConnectionCapacity_kW();
                }
            }
            if (!contractedFeedinCapacityKnown) {
                contractedFeedinCapacity_kW = 0.0; // no feed-in contract, even with PV
            }
            if (!physicalCapacityKnown || physicalCapacity_kW < contractedDeliveryCapacity_kW || physicalCapacity_kW < contractedFeedinCapacity_kW) {
                if (physicalCapacityKnown) {
                    Utilities.traceln("Warning: grid connection %s has a physical capacity of %s kW, below its contracted capacity -> raised to the contracted capacity",
                            companyGC.p_gridConnectionID, physicalCapacity_kW);
                }
                physicalCapacity_kW = Math.max(contractedDeliveryCapacity_kW, contractedFeedinCapacity_kW);
            }
            companyGC.v_liveConnectionMetaData.setCapacities_kW(contractedDeliveryCapacity_kW, contractedFeedinCapacity_kW, physicalCapacity_kW);
            companyGC.v_liveConnectionMetaData.setCapacitiesKnown(contractedDeliveryCapacityKnown, contractedFeedinCapacityKnown, physicalCapacityKnown);
            // Add to current scenario list (Functions.java:2177-2179)
            current_scenario_list.setCurrentContractDeliveryCapacity_kW(companyGC.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW());
            current_scenario_list.setCurrentContractFeedinCapacity_kW(companyGC.v_liveConnectionMetaData.getContractedFeedinCapacity_kW());
            current_scenario_list.setCurrentPhysicalConnectionCapacity_kW(companyGC.v_liveConnectionMetaData.getPhysicalCapacity_kW());

            String profileName = "default_office_electricity_demand_fr";
            boolean createdTimeSeriesAssets = f_createElectricityTimeSeriesAssets(companyGC, gridConnection, energyModel, energyAssetCreator, p_remainingTotals); // METERED (vallum quarter-hourly)
            if (createdTimeSeriesAssets) {
                if (!project.create_current_electricity_ea()) {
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
                    OL_PVOrientation surveyPVOrientation = f_getPVOrientationFromZorm(gridConnection.getSupply().getPvOrientation(), avgc_data);
                    yearlyElectricityConsumption_kWh = energyAssetCreator.f_getPreprocessedElectricityConsumptionTotal(companyGC, yearlyElectricityDelivery_kWh, yearlyElectricityFeedin_kWh, yearlyElectricityProduction_kWh, pvPower_kW, surveyPVOrientation, energyModel);
                    if (yearlyElectricityConsumption_kWh == 0) {
                        // Peak of the default office demand profile, read off the registered engine profile rather
                        // than the raw DB list. Same number: upsampling is linear between hourly nodes, so no
                        // interpolated sample can exceed the nodes it sits between, and every node value is still
                        // present in the quarter-hourly array (index 4*h).
                        double defaultOfficeElectricityDemandProfileMaximum_fr = UtilitiesArray.max(
                                energyModel.f_findProfile("default_office_electricity_demand_fr").getAllValues());
                        yearlyElectricityConsumption_kWh = avgc_data.avgCompanyElectricityConsumption_kWhpm2() * companyGC.p_floorSurfaceArea_m2;
                        if (yearlyElectricityConsumption_kWh * defaultOfficeElectricityDemandProfileMaximum_fr > 0.8 * companyGC.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW()) {
                            yearlyElectricityConsumption_kWh = 0.8 * companyGC.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW() / defaultOfficeElectricityDemandProfileMaximum_fr;
                        }
                    } else if (!project.create_current_electricity_ea()) {
                        createElectricEA = false;
                    }
                    // adjustRemainingElectricityDeliveryCompanies_kWh (Functions.java:2239/2242)
                    if (yearlyElectricityDelivery_kWh != 0) {
                        p_remainingTotals.adjustRemainingElectricityDeliveryCompanies_kWh(companyGC, -yearlyElectricityDelivery_kWh);
                    } else {
                        p_remainingTotals.adjustRemainingElectricityDeliveryCompanies_kWh(companyGC, -yearlyElectricityConsumption_kWh);
                    }
                }
                energyAssetCreator.f_addElectricityDemandProfile(companyGC, yearlyElectricityConsumption_kWh, pvPower_kW, companyGC.v_hasQuarterHourlyValues, profileName, energyModel);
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
                yearlyElectricityProduction_kWh_array = ConversionUtil.f_timeSeriesToQuarterHourlyDoubleArray(quarterHourlyProduction_kWh, energyModel.p_timeParameters);
            }
            // Excel comp_elec_consumption "ccid<id>_production" fallback (Functions.java:2280-2288): DORMANT headless
            // (no Excel DB) -> array stays null when there is no metered TimeSeries. [reconstructed-absent]
            if (yearlyElectricityProduction_kWh_array != null
                    && gridConnection.getSupply().getPvInstalledKwp() != null && gridConnection.getSupply().getPvInstalledKwp() > 0
                    && !gridConnection.getHeat().getHeatingTypes().contains(com.zenmo.zummon.companysurvey.HeatingType.COMBINED_HEAT_AND_POWER)) {
                energyAssetCreator.f_createCustomPVAsset(companyGC, yearlyElectricityProduction_kWh_array, (double) gridConnection.getSupply().getPvInstalledKwp(), energyModel);
                companyGC.v_scenarioMetaData.PVOrientation = OL_PVOrientation.CUSTOM;
                companyGC.v_scenarioMetaData.initialPV_kW = (double) gridConnection.getSupply().getPvInstalledKwp();
                current_scenario_list.setCurrentPV_kW(gridConnection.getSupply().getPvInstalledKwp()); // Functions.java:2295
                current_scenario_list.setCurrentPV_orientation(OL_PVOrientation.CUSTOM);
            } else if (gridConnection.getSupply().getPvInstalledKwp() != null && gridConnection.getSupply().getPvInstalledKwp() > 0) {
                OL_PVOrientation installedPVOrientation = f_getPVOrientationFromZorm(gridConnection.getSupply().getPvOrientation(), avgc_data);
                energyAssetCreator.f_addPVProductionAsset(companyGC, "Rooftop Solar", (double) gridConnection.getSupply().getPvInstalledKwp(), installedPVOrientation, energyModel);
                companyGC.v_scenarioMetaData.initialPV_kW = (double) gridConnection.getSupply().getPvInstalledKwp();
                companyGC.v_scenarioMetaData.PVOrientation = installedPVOrientation;
                current_scenario_list.setCurrentPV_kW(gridConnection.getSupply().getPvInstalledKwp()); // Functions.java:2305
                current_scenario_list.setCurrentPV_orientation(installedPVOrientation);
            } else {
                companyGC.v_scenarioMetaData.initialPV_kW = 0.0;
                companyGC.v_scenarioMetaData.PVOrientation = avgc_data.defaultPVOrientation();
                current_scenario_list.setCurrentPV_kW(0); // Functions.java:2311
                current_scenario_list.setCurrentPV_orientation(avgc_data.defaultPVOrientation());
            }
            // Wind
            if (gridConnection.getSupply().getWindInstalledKw() != null && gridConnection.getSupply().getWindInstalledKw() > 0) {
                energyAssetCreator.f_addWindProductionAsset(companyGC, "Wind mill", gridConnection.getSupply().getWindInstalledKw(), energyModel);
                current_scenario_list.setCurrentWind_kW(gridConnection.getSupply().getWindInstalledKw()); // Functions.java:2319
            }
        } else {
            companyGC.v_scenarioMetaData.initialPV_kW = 0.0;
            companyGC.v_scenarioMetaData.PVOrientation = avgc_data.defaultPVOrientation();
            current_scenario_list.setCurrentPV_kW(0); // Functions.java:2325
            current_scenario_list.setCurrentPV_orientation(avgc_data.defaultPVOrientation());
        }
        // Planned supply — PV (Functions.java:2330-2337). REAL Current->Future delta for the fixture's PV companies.
        if (gridConnection.getSupply().getPvPlanned() != null && gridConnection.getSupply().getPvPlanned()) {
            future_scenario_list.setPlannedPV_kW(current_scenario_list.getCurrentPV_kW() + (gridConnection.getSupply().getPvPlannedKwp() != null ? gridConnection.getSupply().getPvPlannedKwp() : 0));
            future_scenario_list.setPlannedPV_year(gridConnection.getSupply().getPvPlannedYear());
            future_scenario_list.setPlannedPV_orientation(f_getPVOrientationFromZorm(gridConnection.getSupply().getPvPlannedOrientation(), avgc_data));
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
        OL_GridConnectionHeatingType heatingType = f_heatingSurveyCompany(companyGC, gridConnection, energyModel, energyAssetCreator, avgc_data, project, p_remainingTotals);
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
                energyAssetCreator.f_addStorage(companyGC, battery_power_kW, battery_capacity_kWh, OL_EnergyAssetType.STORAGE_ELECTRIC, energyModel);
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

        //// Transport
        addVehicles(companyGC, gridConnection.getTransport(), createElectricEA, current_scenario_list, future_scenario_list, energyModel, energyAssetCreator, avgc_data, p_remainingTotals, random);

        // Save if building is paused at start (Functions.java:2645-2646) — pure Current/Future active-flag writes.
        current_scenario_list.setIsCurrentlyActive(companyGC.v_isActive);
        future_scenario_list.setIsActiveInFuture(companyGC.v_isActive);
    }

    /**
     * Creates the vehicles of one survey company: the cars of commuters and visitors, and the company's own cars, vans,
     * trucks and tractors. The petroleum cars draw random numbers, so the order in which the vehicles are created
     * matters for reproducible results.
     */
    protected void addVehicles(GridConnection companyGC, Transport transport, boolean createElectricEA, J_scenario_Current currentScenario, J_scenario_Future futureScenario, EnergyModel energyModel, EnergyAssetCreator energyAssetCreator, J_AVGC_data avgc_data, RemainingTotalsManager p_remainingTotals, LoaderRandom random) {
        addCommuterAndVisitorCars(companyGC, transport, createElectricEA, currentScenario, futureScenario, energyModel, energyAssetCreator, avgc_data, random);

        if (Boolean.TRUE.equals(transport.getHasVehicles())) {
            addCars(companyGC, transport.getCars(), createElectricEA, currentScenario, futureScenario, energyModel, energyAssetCreator, avgc_data, p_remainingTotals, random);
            addVans(companyGC, transport.getVans(), createElectricEA, currentScenario, futureScenario, energyModel, energyAssetCreator, avgc_data, p_remainingTotals, random);
            addTrucks(companyGC, transport.getTrucks(), createElectricEA, currentScenario, futureScenario, energyModel, energyAssetCreator, avgc_data, p_remainingTotals, random);
        }

        energyAssetCreator.f_createPetroleumFuelTractors(companyGC, transport.getAgriculture());

        // Set default charging management if EV is present
        if (companyGC.c_electricVehicles.size() + companyGC.c_chargingSessions.size() > 0) {
            companyGC.f_addChargingManagement(OL_ChargingAttitude.SIMPLE);
        }
    }

    protected void addCommuterAndVisitorCars(GridConnection companyGC, Transport transport, boolean createElectricEA, J_scenario_Current currentScenario, J_scenario_Future futureScenario, EnergyModel energyModel, EnergyAssetCreator energyAssetCreator, J_AVGC_data avgc_data, LoaderRandom random) {
        int nbCars = zeroIfNull(transport.getNumDailyCarAndVanCommuters()) + zeroIfNull(transport.getNumDailyCarVisitors());
        if (nbCars <= 0) {
            return;
        }
        int nbEVCars = zeroIfNull(transport.getNumCommuterAndVisitorChargePoints());
        int nbPetroleumFuelCars = Math.max(0, nbCars - nbEVCars);
        double maxChargingPower_kW = getMaxChargingPower_kW(OL_VehicleType.CAR, nbEVCars, transport.getCars().getPowerPerChargePointKw(), avgc_data.avgEVMaxChargePowerCar_kW());

        addVehiclesOfType(companyGC, OL_VehicleType.CAR, nbPetroleumFuelCars, nbEVCars, createElectricEA, null, 0, maxChargingPower_kW, List.of(), energyModel, energyAssetCreator, avgc_data, random);

        currentScenario.setCurrentEVCars(nbEVCars);
        currentScenario.setCurrentPetroleumFuelCars(nbPetroleumFuelCars);
        futureScenario.setPlannedEVCars(nbEVCars);
    }

    protected void addCars(GridConnection companyGC, Cars cars, boolean createElectricEA, J_scenario_Current currentScenario, J_scenario_Future futureScenario, EnergyModel energyModel, EnergyAssetCreator energyAssetCreator, J_AVGC_data avgc_data, RemainingTotalsManager p_remainingTotals, LoaderRandom random) {
        int nbCars = zeroIfNull(cars.getNumCars());
        if (nbCars == 0) {
            return;
        }
        p_remainingTotals.adjustRemainingNumberOfVehiclesCompanies(companyGC, OL_VehicleType.CAR, -nbCars);

        int nbEVCars = zeroIfNull(cars.getNumElectricCars());
        int nbPetroleumFuelCars = nbCars - nbEVCars;
        double maxChargingPower_kW = getMaxChargingPower_kW(OL_VehicleType.CAR, nbEVCars, cars.getPowerPerChargePointKw(), avgc_data.avgEVMaxChargePowerCar_kW());

        addVehiclesOfType(companyGC, OL_VehicleType.CAR, nbPetroleumFuelCars, nbEVCars, createElectricEA, cars.getAnnualTravelDistancePerCarKm(), avgc_data.avgAnnualTravelDistancePrivateCar_km(), maxChargingPower_kW, cars.getDriveSchedules(), energyModel, energyAssetCreator, avgc_data, random);

        currentScenario.setCurrentEVCars(zeroIfNull(currentScenario.getCurrentEVCars()) + nbEVCars);
        currentScenario.setCurrentPetroleumFuelCars(zeroIfNull(currentScenario.getCurrentPetroleumFuelCars()) + nbPetroleumFuelCars);
        currentScenario.setCurrentEVCarChargePower_kW(maxChargingPower_kW);
        futureScenario.setPlannedEVCars(currentScenario.getCurrentEVCars() + zeroIfNull(cars.getNumPlannedElectricCars()));
        futureScenario.setPlannedHydrogenCars(zeroIfNull(cars.getNumPlannedHydrogenCars()));
    }

    protected void addVans(GridConnection companyGC, Vans vans, boolean createElectricEA, J_scenario_Current currentScenario, J_scenario_Future futureScenario, EnergyModel energyModel, EnergyAssetCreator energyAssetCreator, J_AVGC_data avgc_data, RemainingTotalsManager p_remainingTotals, LoaderRandom random) {
        int nbVans = zeroIfNull(vans.getNumVans());
        if (nbVans == 0) {
            return;
        }
        p_remainingTotals.adjustRemainingNumberOfVehiclesCompanies(companyGC, OL_VehicleType.VAN, -nbVans);

        int nbEVVans = zeroIfNull(vans.getNumElectricVans());
        int nbPetroleumFuelVans = nbVans - nbEVVans;
        double maxChargingPower_kW = getMaxChargingPower_kW(OL_VehicleType.VAN, nbEVVans, vans.getPowerPerChargePointKw(), avgc_data.avgEVMaxChargePowerVan_kW());

        addVehiclesOfType(companyGC, OL_VehicleType.VAN, nbPetroleumFuelVans, nbEVVans, createElectricEA, vans.getAnnualTravelDistancePerVanKm(), avgc_data.avgAnnualTravelDistanceVan_km(), maxChargingPower_kW, vans.getDriveSchedules(), energyModel, energyAssetCreator, avgc_data, random);

        currentScenario.setCurrentEVVans(nbEVVans);
        currentScenario.setCurrentPetroleumFuelVans(nbPetroleumFuelVans);
        currentScenario.setCurrentEVVanChargePower_kW(maxChargingPower_kW);
        futureScenario.setPlannedEVVans(nbEVVans + zeroIfNull(vans.getNumPlannedElectricVans()));
        futureScenario.setPlannedHydrogenVans(zeroIfNull(vans.getNumPlannedHydrogenVans()));
    }

    protected void addTrucks(GridConnection companyGC, Trucks trucks, boolean createElectricEA, J_scenario_Current currentScenario, J_scenario_Future futureScenario, EnergyModel energyModel, EnergyAssetCreator energyAssetCreator, J_AVGC_data avgc_data, RemainingTotalsManager p_remainingTotals, LoaderRandom random) {
        int nbTrucks = zeroIfNull(trucks.getNumTrucks());
        if (nbTrucks == 0) {
            return;
        }
        p_remainingTotals.adjustRemainingNumberOfVehiclesCompanies(companyGC, OL_VehicleType.TRUCK, -nbTrucks);

        int nbEVTrucks = zeroIfNull(trucks.getNumElectricTrucks());
        int nbPetroleumFuelTrucks = nbTrucks - nbEVTrucks;
        double maxChargingPower_kW = getMaxChargingPower_kW(OL_VehicleType.TRUCK, nbEVTrucks, trucks.getPowerPerChargePointKw(), avgc_data.avgEVMaxChargePowerTruck_kW());

        addVehiclesOfType(companyGC, OL_VehicleType.TRUCK, nbPetroleumFuelTrucks, nbEVTrucks, createElectricEA, trucks.getAnnualTravelDistancePerTruckKm(), avgc_data.avgAnnualTravelDistanceTruck_km(), maxChargingPower_kW, trucks.getDriveSchedules(), energyModel, energyAssetCreator, avgc_data, random);

        currentScenario.setCurrentEVTrucks(nbEVTrucks);
        currentScenario.setCurrentPetroleumFuelTrucks(nbPetroleumFuelTrucks);
        currentScenario.setCurrentEVTruckChargePower_kW(maxChargingPower_kW);
        futureScenario.setPlannedEVTrucks(nbEVTrucks + zeroIfNull(trucks.getNumPlannedElectricTrucks()));
        futureScenario.setPlannedHydrogenTrucks(zeroIfNull(trucks.getNumPlannedHydrogenTrucks()));
    }

    /**
     * Creates the petroleum and electric vehicles of one type. The drive schedules of the survey do not say which
     * vehicles they belong to: the electric vehicles get them first, then the petroleum vehicles. Vehicles that are
     * left without a schedule get the default trips of their type.
     */
    protected void addVehiclesOfType(GridConnection companyGC, OL_VehicleType vehicleType, int nbPetroleumFuelVehicles, int nbEVs, boolean createElectricEA, Integer surveyAnnualTravelDistance_km, double avgAnnualTravelDistance_km, double maxChargingPower_kW, List<DriveSchedule> driveSchedules, EnergyModel energyModel, EnergyAssetCreator energyAssetCreator, J_AVGC_data avgc_data, LoaderRandom random) {
        double annualTravelDistance_km = zeroIfNull(surveyAnnualTravelDistance_km);
        double customTripsDistance_km = annualTravelDistance_km > avgc_data.minAnnualTravelDistanceSurveyVehicle_km() ? annualTravelDistance_km : avgAnnualTravelDistance_km;

        Queue<J_ActivityTrackerTrips> customTripTrackers = createCustomTripTrackers(driveSchedules, nbPetroleumFuelVehicles + nbEVs, customTripsDistance_km, energyModel);
        List<J_ActivityTrackerTrips> evTripTrackers = new ArrayList<>();
        if (createElectricEA) {
            for (int i = 0; i < nbEVs; i++) {
                evTripTrackers.add(customTripTrackers.poll());
            }
        }

        for (int i = 0; i < nbPetroleumFuelVehicles; i++) {
            energyAssetCreator.f_addFuelVehicle(companyGC, vehicleType, false, annualTravelDistance_km, OL_EnergyCarriers.PETROLEUM_FUEL, energyModel, avgc_data, random, customTripTrackers.poll());
        }
        for (J_ActivityTrackerTrips evTripTracker : evTripTrackers) {
            energyAssetCreator.f_addElectricVehicle(companyGC, vehicleType, false, annualTravelDistance_km, maxChargingPower_kW, energyModel, avgc_data, evTripTracker);
        }
    }

    /** One trip tracker per vehicle in the drive schedules, for at most nbVehicles vehicles. */
    protected Queue<J_ActivityTrackerTrips> createCustomTripTrackers(List<DriveSchedule> driveSchedules, int nbVehicles, double annualTravelDistance_km, EnergyModel energyModel) {
        Queue<J_ActivityTrackerTrips> tripTrackers = new ArrayDeque<>();
        for (DriveSchedule driveSchedule : driveSchedules) {
            if (driveSchedule.getTrips().isEmpty()) {
                continue;
            }
            for (int i = 0; i < driveSchedule.getNVehicles(); i++) {
                if (tripTrackers.size() >= nbVehicles) {
                    Utilities.traceln("Survey data contains drive schedules for more than the %s vehicles of the company, the rest is ignored", nbVehicles);
                    return tripTrackers;
                }
                tripTrackers.add(createCustomTripTracker(driveSchedule, annualTravelDistance_km, energyModel));
            }
        }
        return tripTrackers;
    }

    /**
     * Turns the weekly drive schedule of the survey into a trip tracker. The survey has no distance per trip, so the
     * annual distance is spread evenly over the driving hours, like the custom trips of the company dashboard.
     */
    protected J_ActivityTrackerTrips createCustomTripTracker(DriveSchedule driveSchedule, double annualTravelDistance_km, EnergyModel energyModel) {
        double timeStep_h = energyModel.p_timeParameters.getTimeStep_h();
        boolean[] isDriving = getDrivingTimeStepsOfWeek(driveSchedule.getTrips(), timeStep_h);

        int nbDrivingTimeSteps = 0;
        for (boolean driving : isDriving) {
            if (driving) {
                nbDrivingTimeSteps++;
            }
        }
        double distancePerTimeStep_km = annualTravelDistance_km * HOURS_PER_WEEK / HOURS_PER_YEAR / nbDrivingTimeSteps;

        List<J_ActivityTrackerTrips.TripRecord> tripRecords = new ArrayList<>();
        int timeStep = 0;
        while (timeStep < isDriving.length) {
            if (!isDriving[timeStep]) {
                timeStep++;
                continue;
            }
            int tripStart = timeStep;
            while (timeStep < isDriving.length && isDriving[timeStep]) {
                timeStep++;
            }
            tripRecords.add(new J_ActivityTrackerTrips.TripRecord(tripStart * timeStep_h, timeStep * timeStep_h, (timeStep - tripStart) * distancePerTimeStep_km));
        }
        return new J_ActivityTrackerTrips(tripRecords, energyModel.p_timeParameters, energyModel.p_timeVariables);
    }

    /** Which time steps of the week, counted from Monday 00:00, the vehicle is away. Overlapping trips become one. */
    private static boolean[] getDrivingTimeStepsOfWeek(List<Trip> trips, double timeStep_h) {
        boolean[] isDriving = new boolean[Utilities.roundToInt(HOURS_PER_WEEK / timeStep_h)];
        for (Trip trip : trips) {
            double startOfDay_h = (trip.getDayOfWeek().getValue() - 1) * HOURS_PER_DAY;
            double startTime_h = startOfDay_h + trip.getStartTime().toSecondOfDay() / 3600.0;
            double endTime_h = startOfDay_h + trip.getEndTime().toSecondOfDay() / 3600.0;
            if (endTime_h <= startTime_h) { // Ends the next day
                endTime_h += HOURS_PER_DAY;
            }
            for (int i = (int) Math.floor(startTime_h / timeStep_h); i < Math.ceil(endTime_h / timeStep_h); i++) {
                isDriving[i % isDriving.length] = true;
            }
        }
        return isDriving;
    }

    private static double getMaxChargingPower_kW(OL_VehicleType vehicleType, int nbEVs, Float powerPerChargePoint_kW, double avgMaxChargingPower_kW) {
        if (nbEVs <= 0 || powerPerChargePoint_kW == null) {
            return avgMaxChargingPower_kW;
        }
        if (powerPerChargePoint_kW <= 0) {
            Utilities.traceln("Survey data contains no/negative %s maxChargingPower_kW: %s", vehicleType, powerPerChargePoint_kW);
            return avgMaxChargingPower_kW;
        }
        return powerPerChargePoint_kW;
    }

    private static int zeroIfNull(Integer value) {
        return value != null ? value : 0;
    }

    /**
     * f_createElectricityTimeSeriesAssets (Functions.java:2712) — NEW. METERED branch: builds the preprocessed
     * per-GC electricity consumption profile from the survey's quarter-hourly delivery/feed-in/production +
     * heat-pump series. Delivery is the minimum requirement (null -> return false, caller falls back to the
     * annual-total path).
     *
     * <p>POOL: the creator returns the NETT delivery (delivery - feedin) and the subtraction happens here
     * (Functions.java:1936). The source has no {@code p_detailedCompany} gate on this path at all — the gas paths
     * do, but it is always true for survey companies, so every subtraction in this builder is unconditional.
     */
    protected boolean f_createElectricityTimeSeriesAssets(GridConnection gridConnection, com.zenmo.zummon.companysurvey.GridConnection gridConnectionSurvey, EnergyModel energyModel, EnergyAssetCreator energyAssetCreator, RemainingTotalsManager p_remainingTotals) {
        var electricitySurvey = gridConnectionSurvey.getElectricity();
        double[] deliveryTimeSeries_kWh = ConversionUtil.f_timeSeriesToQuarterHourlyDoubleArray(electricitySurvey.getQuarterHourlyDelivery_kWh(), energyModel.p_timeParameters);
        if (deliveryTimeSeries_kWh == null) {
            return false; // delivery is the minimum requirement
        }
        double[] feedInTimeSeries_kWh = ConversionUtil.f_timeSeriesToQuarterHourlyDoubleArray(electricitySurvey.getQuarterHourlyFeedIn_kWh(), energyModel.p_timeParameters);
        double[] productionTimeSeries_kWh = ConversionUtil.f_timeSeriesToQuarterHourlyDoubleArray(electricitySurvey.getQuarterHourlyProduction_kWh(), energyModel.p_timeParameters);
        Double pvPower_kW = Optional.ofNullable(gridConnectionSurvey.getSupply().getPvInstalledKwp()).map(it -> (double) it).orElse(null);
        double[] heatPumpElectricityTimeSeries_kWh = ConversionUtil.f_timeSeriesToQuarterHourlyDoubleArray(gridConnectionSurvey.getHeat().getHeatPumpElectricityConsumptionTimeSeries_kWh(), energyModel.p_timeParameters);
        double nettDelivery_kWh = energyAssetCreator.f_createPreprocessedElectricityProfile_PV(gridConnection, deliveryTimeSeries_kWh, feedInTimeSeries_kWh, productionTimeSeries_kWh, pvPower_kW, heatPumpElectricityTimeSeries_kWh, energyModel);
        p_remainingTotals.adjustRemainingElectricityDeliveryCompanies_kWh(gridConnection, -nettDelivery_kWh);
        gridConnection.v_hasQuarterHourlyValues = true;
        return true;
    }

    /**
     * f_getPVOrientationFromZorm (Functions.java:5204) — NEW. Maps the survey PVOrientation to the engine
     * {@link OL_PVOrientation}; a null survey value keeps the AVGC default (early-set, so the switch only
     * overrides on a recognised value).
     */
    protected OL_PVOrientation f_getPVOrientationFromZorm(com.zenmo.zummon.companysurvey.PVOrientation PVOrientationZorm, J_AVGC_data avgc_data) {
        OL_PVOrientation pvOrientation = avgc_data.defaultPVOrientation();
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

    // ============================================================= P5: survey heat/gas carrier =============

    /**
     * f_heatingSurveyCompany (Functions.java:3848) — NEW. Dispatcher for the survey heat carrier: resolve the
     * heating type, then either the CUSTOM guard (throws) or build heat/gas profiles + a heat asset. Mirrors the
     * source exactly incl. the thermal-storage no-op TODO and the ghost flag.
     */
    protected OL_GridConnectionHeatingType f_heatingSurveyCompany(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC, EnergyModel energyModel, EnergyAssetCreator energyAssetCreator, J_AVGC_data avgc_data, LoaderProjectSettings project, RemainingTotalsManager p_remainingTotals) {
        OL_GridConnectionHeatingType heatingType = f_getHeatingTypeSurvey(engineGC, surveyGC);
        engineGC.v_scenarioMetaData.initialHeatingType = heatingType;
        if (heatingType == OL_GridConnectionHeatingType.DISTRICTHEAT
                || heatingType == OL_GridConnectionHeatingType.LT_DISTRICTHEAT) {
            engineGC.p_parentNodeHeatID = engineGC.v_scenarioMetaData.heatNodeID;
        }
        if (heatingType == OL_GridConnectionHeatingType.CUSTOM) {
            f_addCustomHeatingSetup(engineGC, surveyGC, energyModel, energyAssetCreator, avgc_data, project, p_remainingTotals);
        } else {
            Double peakHeatConsumption_kW = f_createSurveyHeatProfiles(engineGC, surveyGC, heatingType, energyModel, energyAssetCreator, avgc_data, project, p_remainingTotals);
            if (peakHeatConsumption_kW != null) {
                energyAssetCreator.f_addHeatAsset(engineGC, heatingType, peakHeatConsumption_kW, energyModel, avgc_data);
            }
            if (surveyGC.getStorage() != null && surveyGC.getStorage().getHasThermalStorage() != null) {
                // TODO thermal storage (commented out in source, no-op)
            }
            boolean isGhost = heatingType != OL_GridConnectionHeatingType.NONE && peakHeatConsumption_kW == null;
            engineGC.f_addHeatManagement(heatingType, isGhost);
        }
        return heatingType;
    }

    protected OL_GridConnectionHeatingType f_getHeatingTypeSurvey(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC) {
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

    protected Double f_createSurveyHeatProfiles(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC, OL_GridConnectionHeatingType heatingType, EnergyModel energyModel, EnergyAssetCreator energyAssetCreator, J_AVGC_data avgc_data, LoaderProjectSettings project, RemainingTotalsManager p_remainingTotals) {
        //First check if has gas connection
        if (surveyGC.getNaturalGas().checkHasConnection()) {
            switch (heatingType) {
                case HYBRID_HEATPUMP:
                    if (!project.create_current_electricity_ea() && (engineGC.v_hasQuarterHourlyValues || f_surveyHasGasData(surveyGC))) {
                        f_createGasProfileFromSurvey(engineGC, surveyGC, energyModel, energyAssetCreator, avgc_data, p_remainingTotals);
                        return null;
                    } 
                    else {
                        return energyAssetCreator.f_createHeatProfileFromEstimates(engineGC, energyModel, avgc_data);
                    }
                case GAS_BURNER:
                case GAS_CHP:
                    return f_createHeatProfileFromGasSurvey(engineGC, surveyGC, heatingType, energyModel, energyAssetCreator, avgc_data, p_remainingTotals);
                default:
                    if (surveyGC.getNaturalGas().getPercentageUsedForHeating() != null && surveyGC.getNaturalGas().getPercentageUsedForHeating() != 0.0) {
                        if (surveyGC.getNaturalGas().getEan().equals("123456789012345678")) {
                            return null;
                        }
                        throw new RuntimeException("Gas data used for heating in survey, but no corresponding heating type");
                    } 
                    else {
                        f_createGasProfileFromSurvey(engineGC, surveyGC, energyModel, energyAssetCreator, avgc_data, p_remainingTotals);
                        //No return here, because apparently there is a differnt heating type present together with a gas connection not used for heating.
                    }
            }
        }
        // Then check if company maybe has other heating types (possible if has gas connection, but gas is not used for heating)
        if (heatingType == OL_GridConnectionHeatingType.DISTRICTHEAT || heatingType == OL_GridConnectionHeatingType.LT_DISTRICTHEAT) {
            return f_createHeatProfileFromSurvey(engineGC, surveyGC, energyModel, energyAssetCreator, avgc_data);
        } 
        else if (heatingType == OL_GridConnectionHeatingType.NONE) {
            return null;
        } 
        else {
            if (!project.create_current_electricity_ea() && engineGC.v_hasQuarterHourlyValues) {
                if (heatingType == OL_GridConnectionHeatingType.HYBRID_HEATPUMP) {
                    return null;
                }
                if (heatingType == OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP) {
                    return null;
                }
            }
            return energyAssetCreator.f_createHeatProfileFromEstimates(engineGC, energyModel, avgc_data);
        }
    }

    /** f_surveyHasGasData (Functions.java:3935) — NEW. True when the survey carries an annual gas total &gt; 0 or a
     *  full-year hourly gas TimeSeries. */
    protected boolean f_surveyHasGasData(com.zenmo.zummon.companysurvey.GridConnection surveyGC) {
        if (surveyGC.getNaturalGas().getAnnualDelivery_m3() != null && surveyGC.getNaturalGas().getAnnualDelivery_m3() > 0) {
            return true;
        } else if (surveyGC.getNaturalGas().getHourlyDelivery_m3() != null && surveyGC.getNaturalGas().getHourlyDelivery_m3().hasNumberOfValuesForOneYear()) {
            return true;
        } else {
            return false;
        }
    }

    protected void f_createGasProfileFromSurvey(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC, EnergyModel energyModel, EnergyAssetCreator energyAssetCreator, J_AVGC_data avgc_data, RemainingTotalsManager p_remainingTotals) {
        if (surveyGC.getNaturalGas().getHourlyDelivery_m3() != null && surveyGC.getNaturalGas().getHourlyDelivery_m3().hasNumberOfValuesForOneYear()) {
            f_createGasProfileFromGasTS(engineGC, surveyGC, energyModel, avgc_data, p_remainingTotals);
        } else if (surveyGC.getNaturalGas().getAnnualDelivery_m3() != null && surveyGC.getNaturalGas().getAnnualDelivery_m3() > 0) {
            double yearlyGasDelivery_m3 = surveyGC.getNaturalGas().getAnnualDelivery_m3();
            energyAssetCreator.f_createGasProfileFromAnnualGasTotal(engineGC, yearlyGasDelivery_m3, energyModel, avgc_data);
            p_remainingTotals.adjustRemainingGasDeliveryCompanies_m3(engineGC, -yearlyGasDelivery_m3);
        } else {
            double estimatedGasDelivery_m3 = energyAssetCreator.f_createGasProfileFromEstimates(engineGC, energyModel, avgc_data);
            // FAITHFUL BUG (Functions.java:4184): the estimates path subtracts its estimate from the gas pool
            // TWICE — once itself, once via the annual-total delegate it calls. Replicated as the 2x factor.
            p_remainingTotals.adjustRemainingGasDeliveryCompanies_m3(engineGC, -2 * estimatedGasDelivery_m3);
        }
    }

    protected void f_createGasProfileFromGasTS(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC, EnergyModel energyModel, J_AVGC_data avgc_data, RemainingTotalsManager p_remainingTotals) {
        double[] profile_m3pqh = ConversionUtil.f_timeSeriesToQuarterHourlyDoubleArray(surveyGC.getNaturalGas().getHourlyDelivery_m3(), energyModel.p_timeParameters);
        Utilities.traceln("Gas data array length: %s", profile_m3pqh.length);
        double dataTimeStep_h = 0.25;
        double[] a_arguments_hr = new double[profile_m3pqh.length];
        for (int i = 0; i < profile_m3pqh.length; i++) {
            a_arguments_hr[i] = i * dataTimeStep_h;
        }
        double yearlyGasDelivery_m3pa = Arrays.stream(profile_m3pqh).sum();
        String energyAssetName = engineGC.p_ownerID + " custom gas profile";
        @SuppressWarnings("unused")
        double[] profile_kW = LUXMath.multiplyArray(profile_m3pqh, avgc_data.gas_kWhpm3()); // computed then DISCARDED (bug, keep faithful)
        J_ProfilePointer profilePointer = EngineProfileBuilder.f_createEngineProfile(energyModel, energyAssetName, a_arguments_hr, profile_m3pqh, OL_ProfileUnits.KWHPQUARTERHOUR); // passes RAW m3 array, not profile_kW (bug)
        J_EAProfile j_ea = new J_EAProfile(engineGC, OL_EnergyCarriers.METHANE, profilePointer, null, energyModel.p_timeParameters);
        j_ea.setEnergyAssetName(energyAssetName);
        p_remainingTotals.adjustRemainingGasDeliveryCompanies_m3(engineGC, -yearlyGasDelivery_m3pa);
    }

    protected double f_createHeatProfileFromGasSurvey(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC, OL_GridConnectionHeatingType heatingType, EnergyModel energyModel, EnergyAssetCreator energyAssetCreator, J_AVGC_data avgc_data, RemainingTotalsManager p_remainingTotals) {
        if (surveyGC.getNaturalGas().getHourlyDelivery_m3() != null && surveyGC.getNaturalGas().getHourlyDelivery_m3().hasNumberOfValuesForOneYear()) {
            return f_createHeatProfileFromGasTS(engineGC, surveyGC, heatingType, energyModel, energyAssetCreator, avgc_data, p_remainingTotals);
        } else if (surveyGC.getNaturalGas().getAnnualDelivery_m3() != null && surveyGC.getNaturalGas().getAnnualDelivery_m3() > 0) {
            double yearlyGasDelivery_m3 = surveyGC.getNaturalGas().getAnnualDelivery_m3();
            double ratioGasUsedForHeating = f_getRatioGasUsedForHeating(surveyGC);
            double maxHeatOutputPower_kW = energyAssetCreator.f_createHeatProfileFromAnnualGasTotal(engineGC, heatingType, yearlyGasDelivery_m3, ratioGasUsedForHeating, energyModel, avgc_data);
            p_remainingTotals.adjustRemainingGasDeliveryCompanies_m3(engineGC, -yearlyGasDelivery_m3);
            return maxHeatOutputPower_kW;
        } else {
            return energyAssetCreator.f_createHeatProfileFromEstimates(engineGC, energyModel, avgc_data);
        }
    }

    protected double f_createHeatProfileFromGasTS(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC, OL_GridConnectionHeatingType heatingType, EnergyModel energyModel, EnergyAssetCreator energyAssetCreator, J_AVGC_data avgc_data, RemainingTotalsManager p_remainingTotals) {
        double[] profile_m3pqh = ConversionUtil.f_timeSeriesToQuarterHourlyDoubleArray(surveyGC.getNaturalGas().getHourlyDelivery_m3(), energyModel.p_timeParameters);
        double dataTimeStep_h = 0.25;
        double[] a_arguments_hr = new double[profile_m3pqh.length];
        for (int i = 0; i < profile_m3pqh.length; i++) {
            a_arguments_hr[i] = i * dataTimeStep_h;
        }
        double yearlyGasDelivery_m3pa = Arrays.stream(profile_m3pqh).sum();
        String energyAssetName = engineGC.p_ownerID + " custom building heat profile";
        double gasToHeatEfficiency = energyAssetCreator.f_getGasToHeatEfficiency(heatingType, avgc_data);
        double ratioGasUsedForHeating = f_getRatioGasUsedForHeating(surveyGC);
        double[] profile_kWhpqh = LUXMath.multiplyArray(profile_m3pqh, avgc_data.gas_kWhpm3() * gasToHeatEfficiency * ratioGasUsedForHeating);
        J_ProfilePointer profilePointer = EngineProfileBuilder.f_createEngineProfile(energyModel, energyAssetName, a_arguments_hr, profile_kWhpqh, OL_ProfileUnits.KWHPQUARTERHOUR);
        J_EAProfile j_ea = new J_EAProfile(engineGC, OL_EnergyCarriers.HEAT, profilePointer, null, energyModel.p_timeParameters);
        j_ea.setEnergyAssetName(energyAssetName);
        p_remainingTotals.adjustRemainingGasDeliveryCompanies_m3(engineGC, -yearlyGasDelivery_m3pa);
        return com.anylogic.engine.UtilitiesArray.max(profile_kWhpqh) / dataTimeStep_h;
    }

    protected double f_createHeatProfileFromSurvey(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC, EnergyModel energyModel, EnergyAssetCreator energyAssetCreator, J_AVGC_data avgc_data) {
        if (surveyGC.getHeat() != null && surveyGC.getHeat().getHeatDeliveryTimeSeries_kWh() != null) {
            return f_createHeatProfileFromHeatTS(engineGC, surveyGC, energyModel, avgc_data);
        } else if (surveyGC.getHeat() != null && surveyGC.getHeat().getAnnualDistrictHeatingDelivery_GJ() != null) {
            double yearlyHeatDelivery_kWh = surveyGC.getHeat().getAnnualDistrictHeatingDelivery_GJ() * 277.777778;
            double yearlyHeatConsumption_kWh = yearlyHeatDelivery_kWh * avgc_data.avgEfficiencyDistrictHeatingDeliverySet_fr();
            return energyAssetCreator.f_createHeatProfileFromAnnualHeatTotal(engineGC, yearlyHeatConsumption_kWh, energyModel);
        } else {
            return energyAssetCreator.f_createHeatProfileFromEstimates(engineGC, energyModel, avgc_data);
        }
    }

    protected double f_createHeatProfileFromHeatTS(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC, EnergyModel energyModel, J_AVGC_data avgc_data) {
        String energyAssetName = engineGC.p_ownerID + " custom heat profile";
        double[] profile_kWhpqh = ConversionUtil.f_timeSeriesToQuarterHourlyDoubleArray(surveyGC.getHeat().getHeatDeliveryTimeSeries_kWh(), energyModel.p_timeParameters);
        
        //Make data at least 0: negative heat flow is not supported (yet).
        int numberOfNegativeValues = 0;
        for(int j = 0; j < profile_kWhpqh.length; j++){
            if(profile_kWhpqh[j] < 0){
                numberOfNegativeValues++;
                profile_kWhpqh[j] = Math.max(0, profile_kWhpqh[j]);
            }
        }

        if(numberOfNegativeValues > 0){
            //logger.warn("GC: " + engineGC.p_gridConnectionID + " has " + numberOfNegativeValues + " negative values in its heat delivery time series: Capped at 0.");
            System.out.println("Warning!: GC: " + engineGC.p_gridConnectionID + " has " + numberOfNegativeValues + " negative values in its heat delivery time series: Capped at 0.");
        }
        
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
        profile_kWhpqh = LUXMath.multiplyArray(profile_kWhpqh, avgc_data.avgEfficiencyDistrictHeatingDeliverySet_fr());
        J_ProfilePointer profilePointer = EngineProfileBuilder.f_createEngineProfile(energyModel, energyAssetName, a_arguments_hr, profile_kWhpqh, OL_ProfileUnits.KWHPQUARTERHOUR);
        J_EAProfile j_ea = new J_EAProfile(engineGC, OL_EnergyCarriers.HEAT, profilePointer, null, energyModel.p_timeParameters);
        j_ea.setEnergyAssetName(energyAssetName);
        return com.anylogic.engine.UtilitiesArray.max(profile_kWhpqh) / dataTimeStep_h;
    }

    protected double f_getRatioGasUsedForHeating(com.zenmo.zummon.companysurvey.GridConnection surveyGC) {
        if (surveyGC.getNaturalGas().getPercentageUsedForHeating() != null) {
            return surveyGC.getNaturalGas().getPercentageUsedForHeating() / 100.0;
        } else {
            return 1.0;
        }
    }

    protected void f_addCustomHeatingSetup(GridConnection engineGC, com.zenmo.zummon.companysurvey.GridConnection surveyGC, EnergyModel energyModel, EnergyAssetCreator energyAssetCreator, J_AVGC_data avgc_data, LoaderProjectSettings project, RemainingTotalsManager p_remainingTotals) {
        throw new RuntimeException("HeatingType is CUSTOM. You must override the function: f_addCustomHeatingSetup!");
    }
}
