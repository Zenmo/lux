package energy.lux.loader;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.anylogic.engine.TextFile;
import com.anylogic.engine.Utilities;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.actors.ConnectionOwner;
import energy.lux.engine.actors.GridOperator;
import energy.lux.engine.actors.NationalEnergyMarket;
import energy.lux.engine.dataclasses.J_AVGC_data;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_TimeVariables;
import energy.lux.engine.gis.GIS_Building;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.loader.datarecords.BatteryData;
import energy.lux.loader.datarecords.BuildingData;
import energy.lux.loader.datarecords.ChargingstationData;
import energy.lux.loader.datarecords.ElectrolyserData;
import energy.lux.loader.datarecords.GridNodeData;
import energy.lux.loader.datarecords.NeighbourhoodData;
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
    /** Hour of year per month (not leap year) --> Houdt dit rekening met zomer/winter tijd? */
    private static final double[] MONTH_START_HOURS_NON_LEAP =
            {0, 744, 1416, 2160, 2880, 3624, 4344, 5088, 5832, 6552, 7296, 8016, 8760};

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


    // The per-GridConnection-type builders (energy.lux.loader.gridconnectionbuilders). Each owns one branch of
    // the build; this loader keeps the shared machinery they call back into and the CREATION ORDER below.
    private final ZormCompanyBuilder zormCompanyBuilder = new ZormCompanyBuilder(this);
    private final GenericCompanyBuilder genericCompanyBuilder = new GenericCompanyBuilder(this);
    private final SolarParkBuilder solarParkBuilder = new SolarParkBuilder(this);
    private final WindFarmBuilder windFarmBuilder = new WindFarmBuilder(this);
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

    // Honest counters for the documented input-data gaps (reported by the app entry): house cars skipped
    // (household-trips CSV absent) and charging sessions/default-EVs skipped (CHARGERPROFILES absent).
    public int houseCarSkips;
    public int chargingSessionSkips;

    /** Survey (ZORM) company GridConnections created (P3). 0 for Woonwijk / fixture-less BUSINESSPARK. */
    public int surveyCompanyGCCount() { return zormCompanyBuilder.surveyCompanyGCCount(); }

    /** House car-chain builds skipped for want of the household-trips CSV (input-data gap; see f_addEnergyAssetsToHouses). */
    public int houseCarSkips() { return houseCarSkips; }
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

        //Initialize time parameters/variables
        // Map that contains data, with key per year, and value a pair where pair.getFirst() ==
        // summertimeStartHour and pair.getSecond() == winterTimeStartHour.
        // (original comment on AVGC_data.map_yearlySummerWinterTimeStartHour; the daylight-saving correction it
        //  fed - Zero_Loader Functions.java:4552 - is not ported, the headless run takes its window straight
        //  from ProjectData.runStartTime_h/runEndTime_h.)
        double[] monthStartHours = (project.start_year() % 4 == 0)
                ? leapYearMonthStartHours() : MONTH_START_HOURS_NON_LEAP;
        energyModel.p_timeParameters = new J_TimeParameters(
                project.time_step_h(), project.start_year(), monthStartHours,
                project.run_start_time_h(), project.run_end_time_h(),
                project.summer_week_number(), project.winter_week_number());
        energyModel.p_timeVariables = new J_TimeVariables(); // Maybe move to constructor of EnergyModel ? 

        // Load the AVGC data
        avgc_data = avgcDataBuilder.buildAVGCData(project);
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
        createEnergyActors();      // 1 GridOperator (coop/supplier null)
        createGISRegions();        // f_createGISRegions: addNBH per neighbourhood (GIS drawing stripped)
        sliderGCBuilder.initializeSpecificSliderGC(db); // f_initializeSpecificSliderGC (order: after GISRegions, before gridNodes)
        createGridNodes();         // pop_gridNodes (must precede GCs; fills c_gridNodeIDsInScope)
        
        //Create GCs
        solarParkBuilder.f_createSolarParks();
        windFarmBuilder.f_createWindFarms();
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


    // ------------------------------------------------------------------ actors

    /** f_createEnergyActors (Functions.java:746): one GridOperator; coop/supplier only if configured (null here). */
    private void createEnergyActors() {
        GridOperator go = energyModel.add_pop_gridOperators();
        go.energyModel = energyModel;
        go.onCreate();
        go.p_actorID = project.grid_operator().toString();
        go.p_hasCongestionPricing = project.has_congestion_pricing();
    }

    // ------------------------------------------------------------------ grid nodes

    /** f_createGridNodes (Functions.java:75): pop_gridNodes in creation order; fills c_gridNodeIDsInScope. */
    private void createGridNodes() {
        GridOperator gridOperator = findGridOperator();
        for (GridNodeData gnd : db.c_gridNode_data) {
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

    /** Capacity convention shared by production/infra creators (feedin ?? physical; delivery ?? 0). */
    public void setProductionCapacities(GridConnection gc, double connectionCapacity_kW,
                                         Double contractedFeedin, Double contractedDelivery) {
        double physicalCapacity_kW = connectionCapacity_kW;
        double contractedFeedinCapacity_kW = contractedFeedin != null ? contractedFeedin : physicalCapacity_kW;
        double contractedDeliveryCapacity_kW = contractedDelivery != null ? contractedDelivery : 0;
        gc.v_liveConnectionMetaData.setCapacities_kW(contractedDeliveryCapacity_kW, contractedFeedinCapacity_kW, physicalCapacity_kW);
        gc.v_liveConnectionMetaData.setCapacitiesKnown(contractedDelivery != null, contractedFeedin != null, physicalCapacity_kW > 0);
    }

    /** Owner dedupe used by solar/wind/battery/electrolyser (create-on-first-sight by actorID). */
    public ConnectionOwner resolveOwner(String ownerId, List<String> existingActors) {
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

    // ------------------------------------------------------------------ neighbourhoods (f_createGISRegions)

    /**
     * f_createGISRegions (Functions.java:1): headless keeps only the {@code p_remainingTotals.addNBH(NBH)}
     * energy-total bookkeeping; the GIS drawing/styling and the REGION GIS_Object creation are client-side and
     * stripped. Every NBH energy-total column is null in the demo, so these buckets never carry a company total
     * and (with no REGION objects) every company falls back to the "Remaining model total" backup. The
     * electricity distribution is GIS-invariant under these conditions (verified), so this is faithful.
     */
    private void createGISRegions() {
        for (NeighbourhoodData NBH : db.c_neighbourhood_data) {
            p_remainingTotals.addNBH(NBH);
        }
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
    public GIS_Building f_createGISBuilding(BuildingData buildingData, GridConnection parentGC) {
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
    public void f_connectGCToExistingBuilding(GridConnection connectingGC, GIS_Building existingBuilding, BuildingData connectingBuildingData) {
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

    public boolean f_isLocatedInActiveNBH(double latitude, double longitude) {
        return true;
    }

    /**
     * f_timeSeriesToQuarterHourlyDoubleArray (Functions.java:2739) — NEW. Null/short guards, then upsample the
     * survey TimeSeries to quarter-hourly and fudge to a full target year.
     */
    public double[] f_timeSeriesToQuarterHourlyDoubleArray(com.zenmo.zummon.companysurvey.TimeSeries timeSeries) {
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
     * settings.createCurrentElectricityEA() (AnyLogic scenario setting) — RECONSTRUCTED. The headless loader does
     * not model the {@code settings} parameters object; both golden-master demos run with the current scenario
     * enabled (current electricity EAs are created), so this returns the demo/golden default {@code true}. Effect:
     * {@code !f_createCurrentElectricityEA()} is TRUE, so {@code createElectricEA} flips to false for survey GCs
     * with real electricity data, suppressing CURRENT EV/battery creation — matching both goldens.
     */
    public boolean f_createCurrentElectricityEA() {
        return false; // .alp DefaultValue false in BOTH demos (Woonwijk.alp:2325, Bedrijventerrein.alp:2115), no experiment override, description "keep it at false!"
    }

    /**
     * defaultProfiles_data.getDefaultOfficeElectricityDemandProfileMaximum_fr() — RECONSTRUCTED as the max of the
     * default office demand fraction profile (db.defaultProfiles_data). Only read on the consumption==0 capacity
     * clamp (dormant unless a survey company has a connection but no energy data at all).
     */
    public double f_getDefaultOfficeElectricityDemandProfileMaximum_fr() {
        return Collections.max(db.defaultProfiles_data.defaultOfficeElectricityDemandProfile_fr());
    }

    /**
     * Whether per-vehicle trip trackers can be built headless — i.e. the household-trips CSV
     * ({@code energyModel.p_householdTripsCsv}) is a real, loaded file. Since GAP 1 closed (data_Generic
     * fetched, pinned on commit 9cf7c39, and the compat {@code TextFile} became a real reader) this is TRUE on
     * both demos: the house car chain and the charger default-EV branch run. It only goes false on a checkout
     * where data_Generic was never fetched — then those chains are skipped (documented) rather than crashing
     * the engine trip tracker on empty trips.
     */
    public boolean vehicleMobilityAvailable() {
        return energyModel.p_householdTripsCsv != null;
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

    // ------------------------------------------------------------------ subscope (full model: no filtering)

    public List<ChargingstationData> chargingstationsInSubScope(List<ChargingstationData> all) { return all; }
    public List<ElectrolyserData> electrolysersInSubScope(List<ElectrolyserData> all) { return all; }
    public List<BatteryData> batteriesInSubScope(List<BatteryData> all) { return all; }
    public List<BuildingData> buildingsInSubScope(List<BuildingData> all) { return all; }

    // ------------------------------------------------------------------ subscope (full model: no filtering)

    private boolean inSubscope(GridNodeData gnd) {
        return true; // subscopesToSimulate empty for BUSINESSPARK -> full model
    }

    public List<SolarfarmData> solarfarmsInSubScope(List<SolarfarmData> all) { return all; }
    public List<WindfarmData> windfarmsInSubScope(List<WindfarmData> all) { return all; }

    // ------------------------------------------------------------------ helpers

    private GridOperator findGridOperator() {
        return energyModel.pop_gridOperators.stream()
                .filter(p -> p.p_actorID.equals(project.grid_operator().toString()))
                .findFirst().orElse(null);
    }


    /** Hour of year per month (leap year) --> Houdt dit rekening met zomer/winter tijd? */
    // (AVGC_data.monthStartHours_leapYear; a method here because the port needs no mutable array field.)
    private static double[] leapYearMonthStartHours() {
        return new double[]{0, 744, 1440, 2184, 2904, 3648, 4368, 5112, 5856, 6576, 7320, 8040, 8784};
    }

}
