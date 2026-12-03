package energy.lux.loader.datareader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.anylogic.engine.TextFile;

import energy.lux.engine.optionlists.OL_BatteryOperationMode;
import energy.lux.engine.optionlists.OL_ElectrolyserOperationMode;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.engine.optionlists.OL_GridNodeType;
import energy.lux.engine.optionlists.OL_HeatNodeType;
import energy.lux.engine.optionlists.OL_PVOrientation;
import energy.lux.engine.optionlists.OL_ParkingSpaceType;
import energy.lux.engine.optionlists.OL_ProfileUnits;
import energy.lux.engine.optionlists.OL_VehicleType;
import energy.lux.loader.LoaderProjectSettings;
import energy.lux.loader.User;
import energy.lux.loader.datarecords.BackupGeneratorData;
import energy.lux.loader.datarecords.BatteryData;
import energy.lux.loader.datarecords.BuildingData;
import energy.lux.loader.datarecords.CableData;
import energy.lux.loader.datarecords.ChargerProfileData;
import energy.lux.loader.datarecords.ChargingstationData;
import energy.lux.loader.datarecords.CustomProfileData;
import energy.lux.loader.datarecords.DHWProfileData;
import energy.lux.loader.datarecords.DefaultProfilesData;
import energy.lux.loader.datarecords.DistrictHeatingNodeData;
import energy.lux.loader.datarecords.DistrictHeatingStationData;
import energy.lux.loader.datarecords.ElectrolyserData;
import energy.lux.loader.datarecords.GCNeighbourhoodData;
import energy.lux.loader.datarecords.GridNodeData;
import energy.lux.loader.datarecords.NeighbourhoodData;
import energy.lux.loader.datarecords.PBLDHWAndCookingData;
import energy.lux.loader.datarecords.PBLSpaceHeatingAndResidentsData;
import energy.lux.loader.datarecords.ParcelData;
import energy.lux.loader.datarecords.ParkingSpaceData;
import energy.lux.loader.datarecords.RoofSurfaceData;
import energy.lux.loader.datarecords.SolarfarmData;
import energy.lux.loader.datarecords.WindfarmData;
import energy.lux.loader.optionlists.OL_UserNBHAccessType;
import energy.lux.loader.utils.PBLUtil;

public class DataReader implements AutoCloseable {

    public static final Path GENERIC_DATA_DIR = resolveGenericDataDir();

    //Relative to the working directory, which every runX task sets to its repo root: lux's own root, or a
    //project repo's root that has lux checked out as its lux/ submodule.
    private static Path resolveGenericDataDir() {
        Path inLux = Path.of("backend", "Loader", "data");
        if (Files.isDirectory(inLux)) return inLux;
        Path inProject = Path.of("lux", "backend", "Loader", "data");
        if (Files.isDirectory(inProject)) return inProject;
        return inLux;
    }

    // Expected sheet name in the profiles Excel workbook.
    //private static final String PROFILES_SHEET = "profiles_2025";

    // The data collections
    public DefaultProfilesData defaultProfiles_data;
    public final List<ChargerProfileData> c_chargerProfiles_data = new ArrayList<>();
    public final java.util.Map<Integer, List<DHWProfileData>> map_nrOfResidentsToDHWProfiles_data = new java.util.HashMap<>();
    public final energy.lux.loader.dataclasses.PBLSpaceHeatingAndResidentsLookupTable spaceHeatingAndResidentsLookupTablePBL = new energy.lux.loader.dataclasses.PBLSpaceHeatingAndResidentsLookupTable();
    public final energy.lux.loader.dataclasses.PBLDHWAndCookingLookupTable DHWAndCookingLookupTablePBL = new energy.lux.loader.dataclasses.PBLDHWAndCookingLookupTable();
    public final List<NeighbourhoodData> c_neighbourhood_data = new ArrayList<>();
    public final List<GCNeighbourhoodData> c_GCNeighbourhood_data = new ArrayList<>();
    public final List<GridNodeData> c_gridNode_data = new ArrayList<>();
    public final List<DistrictHeatingNodeData> c_districtHeatingNode_data = new ArrayList<>();
    public final List<BuildingData> c_companyBuilding_data = new ArrayList<>();
    public final List<BuildingData> c_houseBuilding_data = new ArrayList<>();
    public final List<BuildingData> c_remainingBuilding_data = new ArrayList<>();
    public final List<BuildingData> c_surveyCompanyBuilding_data = new ArrayList<>();
    public final List<BuildingData> c_vallumBuilding_data = new ArrayList<>();
    public java.util.Map<String, com.zenmo.bag.Pand> map_buildingData_Vallum;
    /** building_id -> LoD2.2 shell as MULTIPOLYGON Z WKT. Empty when the project ships no 3D data. */
    public final java.util.Map<String, String> map_building3D = new java.util.HashMap<>();
    /** building_id -> its roof planes. Empty when the project ships no roof data. */
    public final java.util.Map<String, List<RoofSurfaceData>> map_roofSurfaces = new java.util.HashMap<>();
    public final List<SolarfarmData> c_solarfarm_data = new ArrayList<>();
    public final List<WindfarmData> c_windfarm_data = new ArrayList<>();
    public final List<ElectrolyserData> c_electrolyser_data = new ArrayList<>();
    public final List<BatteryData> c_battery_data = new ArrayList<>();
    public final List<BackupGeneratorData> c_backupGenerators = new ArrayList<>();
    public final List<DistrictHeatingStationData> c_districtHeatingStation_data = new ArrayList<>();
    public final List<ChargingstationData> c_chargingstation_data = new ArrayList<>();
    public final List<CableData> c_cable_data = new ArrayList<>();
    public final List<CustomProfileData> c_customProfiles_data = new ArrayList<>();
    public final List<ParcelData> c_parcel_data = new ArrayList<>();
    public final List<ParkingSpaceData> c_parkingSpace_data = new ArrayList<>();

    protected final String PROFILES_DATA_SHEET_NAME_PREFIX = "profiles_";
    protected final String BACKUP_GENERATORS_DATA_FILE_NAME_PREFIX = "BackupGenerators_";
    protected final String BATTERIES_DATA_FILE_NAME_PREFIX = "Batteries_";
    protected final String BUILDINGS_DATA_FILE_NAME_PREFIX = "Buildings_";
    protected final String BUILDINGS3D_DATA_FILE_NAME_PREFIX = "Buildings3D_";
    protected final String ROOFSURFACES_DATA_FILE_NAME_PREFIX = "RoofSurfaces_";
    protected final String CABLES_DATA_FILE_NAME_PREFIX = "Cables_";
    protected final String CHARGINGSTATIONS_DATA_FILE_NAME_PREFIX = "Chargingstations_";
    protected final String DISTRICTHEATINGNODES_DATA_FILE_NAME_PREFIX = "DistrictHeatingNodes_";
    protected final String DISTRICTHEATINGSTATIONS_DATA_FILE_NAME_PREFIX = "DistrictHeatingStations_";
    protected final String ELECTROLYSERS_DATA_FILE_NAME_PREFIX = "Electrolysers_";
    protected final String GRIDNODES_DATA_FILE_NAME_PREFIX = "GridNodes_";

    //Swap for a project-specific subclass instead of overriding this whole class.
    protected GCNeighbourhoodDataReader gcNeighbourhoodDataReader = new GCNeighbourhoodDataReader();
    protected final String NEIGHBOURHOOD_DATA_FILE_NAME_PREFIX = "Neighbourhoods_";
    protected final String PARCELS_DATA_FILE_NAME_PREFIX = "Parcels_";
    protected final String PARKING_SPACES_DATA_FILE_NAME_PREFIX = "ParkingSpaces_";
    protected final String SOLARFARMS_DATA_FILE_NAME_PREFIX = "Solarfarms_";
    protected final String WINDFARMS_DATA_FILE_NAME_PREFIX = "Windfarms_";

    public DataReader() {}

    /**
     * Reads all simulation data from a directory of Excel (.xlsx) or CSV (.csv) files.
     * Format is detected per-file by extension; mixing formats across files is allowed.
     * Missing files produce empty collections rather than errors.
     *
     * <p>Generic files (relative to {@link #GENERIC_DATA_DIR}, shared by all projects):
     * <ul>
     *   <li>db_profiles.xlsx / .csv  — default time-series profiles (sheet: profiles_&lt;start_year&gt;)</li>
     *   <li>ChargerProfile_data.xlsx / .csv  — charger profiles (sheet: chargerprofiles, one column per profile, dynamic count)</li>
     *   <li>DHWProfiles_data.xlsx / .csv  — domestic hot water profiles (sheet: dhw_profiles, one dhw..._&lt;residents&gt;p column per profile)</li>
     *   <li>data_households_PBL_2023.xlsx / .csv  — PBL ('Planbureau voor de Leefomgeving') lookup tables (sheets: pbl_spaceheating_and_residents, pbl_dhw_and_cooking)</li>
     *   <li>inputTruckTripPatterns.csv, AlbatrossProcessedVehicleTrips.csv, inputECookerPatterns.csv</li>
     * </ul>
     *
     * <p>Project files (relative to dataDir, each named &lt;prefix&gt;&lt;project_name&gt;.xlsx / .csv):
     * <ul>
     *   <li>Neighbourhoods_</li>
     *   <li>GridNodes_</li>
     *   <li>Buildings3D_  — LoD2.2 building shells</li>
     *   <li>RoofSurfaces_  — roof planes per building</li>
     *   <li>Buildings_</li>
     *   <li>Solarfarms_</li>
     *   <li>Windfarms_</li>
     *   <li>GCNeighbourhoods_</li>
     *   <li>Electrolysers_</li>
     *   <li>Batteries_</li>
     *   <li>Chargingstations_</li>
     *   <li>Cables_</li>
     *   <li>Parcels_</li>
     *   <li>ParkingSpaces_</li>
     * </ul>
     * Custom demand profiles are not read here; a project subclass supplies them by overriding {@link #readCustomProfilesData}.
     */
    public void read(LoaderProjectSettings project, User user) {
        Path dataDir = project.dataPath();
        try {
            readNeighbourhoodData(dataDir, project, user);   // must be first (NBH filtering uses this list)
            readDefaultProfilesData(dataDir, project);
            readCustomProfilesData(dataDir, project);
            readChargerProfilesData(dataDir, project);
            //readDHWProfileData(dataDir, project); // Turned off for now: Adds 10 sec to start up for all models.
            readPBLData(dataDir, project);
            readGridNodeData(dataDir, project);
            readDistrictHeatingNodeData(dataDir, project);
            readBuilding3DData(dataDir, project);            // must precede readBuildingData
            readRoofSurfaceData(dataDir, project);           // must precede readBuildingData
            readBuildingData(dataDir, project);
            readSolarfarmData(dataDir, project);
            readWindfarmData(dataDir, project);
            readGCNeighbourhoodData(dataDir, project);       // must follow solar and wind: it claims the farms that belong to a buurt out of their lists
            readElectrolyserData(dataDir, project);
            readBatteryData(dataDir, project);
            readBackupGeneratorData(dataDir, project);
            readDistrictHeatingStationData(dataDir, project);
            readChargingstationData(dataDir, project);
            readCableData(dataDir, project);
            readParcelData(dataDir, project);
            readParkingSpaceData(dataDir, project);
        } catch (IOException e) {
            throw new RuntimeException("read() failed reading from " + dataDir, e);
        }

        if (user.NBHAccessType() != OL_UserNBHAccessType.FULL) {
            f_removeObjectsNotInActiveNBH(user);
        }
    }

    // ---------------------------------------------------------------- profiles

    protected void readDefaultProfilesData(Path dataDir, LoaderProjectSettings project) throws IOException {

        TextFile truckTripsCSV    = textFileIfPresent(GENERIC_DATA_DIR.resolve("inputTruckTripPatterns.csv"));
        TextFile householdTripsCSV = textFileIfPresent(GENERIC_DATA_DIR.resolve("AlbatrossProcessedVehicleTrips.csv"));
        TextFile cookingPatternCSV = textFileIfPresent(GENERIC_DATA_DIR.resolve("inputECookerPatterns.csv"));

        int weatherYear = project.weather_year() != null ? project.weather_year() : project.start_year();
        int currentScenarioYear = project.current_scenario_year() != null ? project.current_scenario_year() : project.start_year();
        String sheet = PROFILES_DATA_SHEET_NAME_PREFIX + weatherYear;
        try (ColumnReader r = openColumnFile(GENERIC_DATA_DIR, "db_profiles", sheet)) {
            Map<Integer, List<Double>> electricityPricePerScenarioYear = readElectricityPricePerScenarioYear(r, sheet, weatherYear);
            if (!electricityPricePerScenarioYear.containsKey(currentScenarioYear)) {
                throw new IllegalArgumentException("db_profiles sheet " + sheet + " has no electricity price for scenario year " + currentScenarioYear + "; it has " + electricityPricePerScenarioYear.keySet());
            }
            defaultProfiles_data = DefaultProfilesData.builder()
                    .arguments_hr(r.readQuarterHourlyYearColumn("t_h"))
                    .ambientTemperatureProfile_degC(r.readQuarterHourlyYearColumn("ambientTemperature_degC"))
                    .PVProductionProfile35DegSouth_fr(r.readQuarterHourlyYearColumn("solar_e_prod_south35deg_normalized"))
                    .PVProductionProfile15DegEastWest_fr(r.readQuarterHourlyYearColumn("solar_e_prod_eastwest15deg_normalized"))
                    .windProductionProfile_fr(r.readQuarterHourlyYearColumn("wind_e_prod_normalized"))
                    .weatherYear(weatherYear)
                    .currentScenarioYear(currentScenarioYear)
                    .electricityPricePerScenarioYear_eurpMWh(electricityPricePerScenarioYear)
                    .CO2EmissionFactorElectricityImport_kgpkWh(r.hasColumn("co2_factor_kg_per_kwh")
                            ? r.readQuarterHourlyYearColumn("co2_factor_kg_per_kwh")
                            : readStartYearCO2Factor(project))
                    .defaultHouseElectricityDemandProfile_fr(r.readQuarterHourlyYearColumn("house_e_demand_other"))
                    .defaultHouseCoolingDemandProfile_fr(r.readQuarterHourlyYearColumn("house_e_demand_cooling"))
                    .defaultHouseHotWaterDemandProfile_fr(r.readQuarterHourlyYearColumn("house_h_demand_hot_water"))
                    .defaultHouseCookingDemandProfile_fr(r.readQuarterHourlyYearColumn("house_cooking_demand"))
                    .defaultOfficeElectricityDemandProfile_fr(r.readQuarterHourlyYearColumn("building_e_demand_other"))
                    .defaultOfficeCoolingDemandProfile_fr(r.readQuarterHourlyYearColumn("building_e_demand_cooling"))
                    .defaultBuildingHeatDemandProfile_fr(r.readQuarterHourlyYearColumn("building_h_demand"))
                    .defaultIndustryOtherElectricityDemandProfile_fr(r.readQuarterHourlyYearColumn("industry_other_e_demand"))
                    .defaultIndustryOtherHeatDemandProfile_fr(r.readQuarterHourlyYearColumn("industry_other_h_demand"))
                    .defaultIctElectricityDemandProfile_fr(r.readQuarterHourlyYearColumn("ict_e_demand"))
                    .truckTripsCSV(truckTripsCSV)
                    .householdTripsCSV(householdTripsCSV)
                    .cookingPatternCSV(cookingPatternCSV)
                    .build();
        }
    }

    private static final Pattern SCENARIO_YEAR_IN_PRICE_COLUMN = Pattern.compile("_(\\d{4})_");

    /**
     * The sheet's electricity prices by scenario year. A price follows a weather year (the sheet) and a scenario year
     * (the energy system: capacity, demand, fuel and CO2 prices). day_ahead_price_eur_p_mwh is the measured market price
     * of the sheet's own year; a scenario price has its year in the name, e.g. day_ahead_price_nbnl_km_2050_eur_p_mwh.
     */
    static Map<Integer, List<Double>> readElectricityPricePerScenarioYear(ColumnReader r, String sheet, int weatherYear) {
        Map<Integer, List<Double>> prices = new TreeMap<>();
        for (String column : r.columnNames()) {
            if (column == null || !column.startsWith("day_ahead_price")) {
                continue;
            }
            Matcher year = SCENARIO_YEAR_IN_PRICE_COLUMN.matcher(column);
            int scenarioYear;
            if (column.equals("day_ahead_price_eur_p_mwh")) {
                scenarioYear = weatherYear;
            } else if (year.find()) {
                scenarioYear = Integer.parseInt(year.group(1));
            } else {
                throw new IllegalArgumentException("db_profiles sheet " + sheet + ": price column " + column + " has no scenario year in its name");
            }
            if (prices.put(scenarioYear, r.readQuarterHourlyYearColumn(column)) != null) {
                throw new IllegalArgumentException("db_profiles sheet " + sheet + " has more than one electricity price for scenario year " + scenarioYear);
            }
        }
        return prices;
    }

    /**
     * The CO2 factor of imported electricity is the historical import mix of the start year, not a weather profile. A
     * weather-year sheet without it (profiles_2012) takes it from the start year's sheet.
     */
    private List<Double> readStartYearCO2Factor(LoaderProjectSettings project) throws IOException {
        try (ColumnReader r = openColumnFile(GENERIC_DATA_DIR, "db_profiles", PROFILES_DATA_SHEET_NAME_PREFIX + project.start_year())) {
            return r.readQuarterHourlyYearColumn("co2_factor_kg_per_kwh");
        }
    }

    protected void readCustomProfilesData(Path dataDir, LoaderProjectSettings project) throws IOException {
    }

    /** Reads all columns from the charger profiles file — one ChargerProfileData per column. */
    protected void readChargerProfilesData(Path dataDir, LoaderProjectSettings project) throws IOException {
        try (ColumnReader r = openColumnFile(GENERIC_DATA_DIR, "ChargerProfile_data", "chargerprofiles")) {
            for (String col : r.columnNames()) {
                c_chargerProfiles_data.add(ChargerProfileData.builder()
                        .chargerProfileID("ChargerProfile: " + col)
                        .valuesList(r.readStringColumn(col))
                        .build());
            }
        }
    }

    protected void readDHWProfileData(Path dataDir, LoaderProjectSettings project) throws IOException {
        try (ColumnReader r = openColumnFile(GENERIC_DATA_DIR, "DHWProfiles_data", "dhw_profiles")) {
            List<Double> arguments_hr = r.readColumn("t_h");
            for (String col : r.columnNames()) {
                if (!col.toLowerCase().startsWith("dhw")) {
                    continue;
                }
                List<Double> values = r.readColumn(col);
                if (values.isEmpty()) {
                    continue;
                }
                map_nrOfResidentsToDHWProfiles_data.computeIfAbsent(getNrOfResidentsFromDHWColumn(col), k -> new ArrayList<>()).add(DHWProfileData.builder()
                        .DHWProfileID(col)
                        .arguments_hr(arguments_hr)
                        .valuesList(values)
                        .profileUnits(OL_ProfileUnits.KWHPQUARTERHOUR)
                        .build());
            }
        }
    }

    protected static int getNrOfResidentsFromDHWColumn(String columnName) {
        String suffix = columnName.substring(columnName.lastIndexOf('_') + 1);
        if (!suffix.matches("\\d+p")) {
            throw new RuntimeException("DHW profile column '" + columnName + "' does not end in _<residents>p");
        }
        return Integer.parseInt(suffix.substring(0, suffix.length() - 1));
    }

    protected void readPBLData(Path dataDir, LoaderProjectSettings project) throws IOException {
        readPBLSpaceheatingAndResidentsData(dataDir, project);
        readPBLHotWaterAndCookingData(dataDir, project);
    }

    protected void readPBLSpaceheatingAndResidentsData(Path dataDir, LoaderProjectSettings project) throws IOException {
        try (RowReader r = openRowFile(GENERIC_DATA_DIR, "data_households_PBL_2023", "pbl_spaceheating_and_residents")) {
            while (r.next()) {
                spaceHeatingAndResidentsLookupTablePBL.add(PBLSpaceHeatingAndResidentsData.builder()
                        .dwelling_type(PBLUtil.getPBLDwellingTypeOption(r.getIntN("dwelling_type")))
                        .construction_period(r.getIntN("construction_period"))
                        .ownership_type(PBLUtil.getPBLOwnershipTypeOption(r.getIntN("ownership_type")))
                        .insulation_label(PBLUtil.getInsulationLabelOption(r.getString("insulation_label")))
                        .regression_population(r.getIntN("regression_population"))
                        .slope_space_heating_gas_m3pm2a(r.getDoubleN("slope_space_heating_gas_m3pm2a"))
                        .constant_space_heating_gas_m3pa(r.getDoubleN("constant_space_heating_gas_m3pa"))
                        .slope_residents(r.getDoubleN("slope_residents"))
                        .constant_residents(r.getDoubleN("constant_residents"))
                        .build());
            }
        }
    }

    protected void readPBLHotWaterAndCookingData(Path dataDir, LoaderProjectSettings project) throws IOException {
        try (RowReader r = openRowFile(GENERIC_DATA_DIR, "data_households_PBL_2023", "pbl_dhw_and_cooking")) {
            while (r.next()) {
                DHWAndCookingLookupTablePBL.add(PBLDHWAndCookingData.builder()
                        .construction_period(r.getIntN("construction_period"))
                        .surface_code(r.getIntN("surface_code"))
                        .household_size(r.getIntN("household_size"))
                        .cooking_gas_demand_m3pa(r.getDoubleN("cooking_gas_demand_m3pa"))
                        .dhw_gas_demand_m3pa(r.getDoubleN("dhw_gas_demand_m3pa"))
                        .build());
            }
        }
    }

    // ---------------------------------------------------------------- topology + assets

    protected void readGridNodeData(Path dataDir, LoaderProjectSettings project) throws IOException {
        try (RowReader r = openRowFile(dataDir, GRIDNODES_DATA_FILE_NAME_PREFIX + project.project_name())) {
            while (r.next()) {
                if (!r.getBoolean("status")) {
                    continue;   // faithful to the original WHERE STATUS=TRUE
                }
                c_gridNode_data.add(GridNodeData.builder()
                        .gridnode_id(r.getString("gridnode_id"))
                        .fid(r.getString("fid"))
                        .status(r.getBoolean("status"))
                        .type(r.getEnum(OL_GridNodeType.class, "type"))
                        .description(r.getString("description"))
                        .latitude(r.getDouble("latitude"))
                        .longitude(r.getDouble("longitude"))
                        .parent_node_id(r.getString("parent_node_id"))
                        .is_capacity_available(r.getBoolean("is_capacity_available"))
                        .capacity_kw(r.getDouble("capacity_kw"))
                        .show_on_map(r.getBooleanN("show_on_map"))
                        .build());
            }
        }
    }

    protected void readDistrictHeatingNodeData(Path dataDir, LoaderProjectSettings project) throws IOException {
        try (RowReader r = openRowFile(dataDir, DISTRICTHEATINGNODES_DATA_FILE_NAME_PREFIX + project.project_name())) {
            while (r.next()) {
                if (!r.getBoolean("status")) {
                    continue;
                }
                c_districtHeatingNode_data.add(DistrictHeatingNodeData.builder()
                        .gridnode_id(r.getString("gridnode_id"))
                        .fid(r.getString("fid"))
                        .status(r.getBoolean("status"))
                        .type(r.getEnum(OL_HeatNodeType.class, "type"))
                        .description(r.getString("description"))
                        .latitude(r.getDouble("latitude"))
                        .longitude(r.getDouble("longitude"))
                        .parent_node_id(r.getString("parent_node_id"))
                        .capacity_kw(r.getDouble("capacity_kw"))
                        .show_on_map(r.getBooleanN("show_on_map"))
                        .build());
            }
        }
    }

    /**
     * 3D building shells, keyed on building_id, from an OPTIONAL Buildings3D_&lt;project&gt; file.
     * In its own file since Excel caps a cell at 32,767 characters and this geometry outgrows that.
     */
    protected void readBuilding3DData(Path dataDir, LoaderProjectSettings project) throws IOException {
        try (RowReader r = openRowFile(dataDir, BUILDINGS3D_DATA_FILE_NAME_PREFIX + project.project_name())) {
            while (r.next()) {
                String id = stripPanduid(r.getString("building_id"));
                String wkt = r.getString("polygon_3d");
                if (id != null && wkt != null) {
                    map_building3D.put(id, wkt);
                }
            }
        }
    }

    /**
     * Roof planes, grouped by building_id, from an OPTIONAL RoofSurfaces_&lt;project&gt; file.
     * Its own file rather than columns on the Buildings sheet because a building has several roof
     * planes and that sheet is one row per address.
     * Rows arrive in file order and are kept in it. `plane_index` is read for traceability but the
     * engine identifies a plane by its position in the building's list.
     */
    protected void readRoofSurfaceData(Path dataDir, LoaderProjectSettings project) throws IOException {
        try (RowReader r = openRowFile(dataDir, ROOFSURFACES_DATA_FILE_NAME_PREFIX + project.project_name())) {
            while (r.next()) {
                String id = stripPanduid(r.getString("building_id"));
                if (id == null) {
                    continue;
                }
                map_roofSurfaces
                        .computeIfAbsent(id, k -> new ArrayList<>())
                        .add(RoofSurfaceData.builder()
                                .building_id(id)
                                .plane_index(r.getIntN("plane_index"))
                                .area_m2(r.getDoubleN("area_m2"))
                                .azimuth_deg(r.getDoubleN("azimuth_deg"))
                                .tilt_deg(r.getDoubleN("tilt_deg"))
                                .height_m(r.getDoubleN("height_m"))
                                .build());
            }
        }
    }

    protected void readBuildingData(Path dataDir, LoaderProjectSettings project) throws IOException {
        try (RowReader r = openRowFile(dataDir, BUILDINGS_DATA_FILE_NAME_PREFIX + project.project_name())) {
            while (r.next()) {
                //Create the building data package
                BuildingData b = f_buildingRecordBuilder(r);
                //Determine how each building/address should be loaded in
                if (b.purpose() != null && !b.purpose().contains("woonfunctie")) {
                    c_companyBuilding_data.add(b);
                }
                else if (b.purpose() != null && b.purpose().contains("woonfunctie")) {
                    c_houseBuilding_data.add(b);
                }
                else {
                    c_remainingBuilding_data.add(b);
                }
            }
        }
    }

    //Used by readBuildingData to read the data and build the data records
    protected BuildingData f_buildingRecordBuilder(RowReader r) {
        String buildingId = stripPanduid(r.getString("building_id"));
        return  BuildingData.builder()
                .address_id(r.getString("address_id"))
                .building_id(buildingId)
                .polygon_3d(map_building3D.get(buildingId))
                .roof_surfaces(buildingId == null ? List.of() : map_roofSurfaces.getOrDefault(buildingId, List.of()))
                .streetname(r.getString("streetname"))
                .house_number(r.getIntN("house_number"))
                .house_letter(r.getString("house_letter"))
                .house_addition(r.getString("house_addition"))
                .postalcode(r.getString("postalcode"))
                .city(r.getString("city"))
                .build_year(r.getIntN("build_year"))
                .status(r.getString("status"))
                .purpose(r.getString("purpose"))
                .address_floor_surface_m2(r.getDoubleN("address_floor_surface_m2"))
                .polygon_area_m2(r.getDoubleN("polygon_area_m2"))
                .gc_id(r.getString("gc_id"))
                .annotation(r.getString("annotation"))
                .extra_info(r.getString("extra_info"))
                .gridnode_id(r.getString("gridnode_id"))
                .heatnode_id(r.getString("heatnode_id"))
                .latitude(r.getDoubleN("latitude"))
                .longitude(r.getDoubleN("longitude"))
                .polygon(r.getString("polygon"))

                //Energy information (Currently only used by houses)
                .electricity_consumption_kwhpa(r.getDoubleN("electricity_consumption_kwhpa"))
                .gas_consumption_m3pa(r.getDoubleN("gas_consumption_m3pa"))
                .contracted_capacity_kw(r.getDoubleN("contracted_capacity_kw"))
                .energy_label(PBLUtil.getEnergyLabelOption(r.getString("energy_label")))
                .pv_installed_kwp(r.getDoubleN("pv_installed_kwp"))
                .pv_potential_kwp(r.getDoubleN("pv_potential_kwp"))
                .pv_orientation(r.getEnum(OL_PVOrientation.class, "pv_orientation"))
                .has_private_parking(r.getBooleanN("private_parking"))

                //For PBL heating
                .use_pbl_data(!Boolean.FALSE.equals(r.getBooleanN("use_pbl_data"))) // true when the column or the cell is absent
                .cooking_type(PBLUtil.getPBLCookingTypeOptionFromPBLData(r.getString("cooking_type")))//still needs to be updated
                .heating_type(PBLUtil.getHeatingTypeOptionFromPBLData(r.getString("heating_type")))
                .dwelling_type(PBLUtil.getPBLDwellingTypeOption(r.getString("dwelling_type")))
                .ownership_type(PBLUtil.getPBLOwnershipTypeOption(r.getString("ownership_type")))
                .insulation_label(PBLUtil.getInsulationLabelOption(r.getString("insulation_label")))
                .local_factor(r.getDoubleN("local_factor"))
                .regional_climate_correction_factor(r.getDoubleN("regional_climate_correction_factor"))

                .build();
    }

    protected void readGCNeighbourhoodData(Path dataDir, LoaderProjectSettings project) throws IOException {
        c_GCNeighbourhood_data.addAll(gcNeighbourhoodDataReader.read(dataDir, project, c_solarfarm_data, c_windfarm_data));
    }

    protected void readSolarfarmData(Path dataDir, LoaderProjectSettings project) throws IOException {
        try (RowReader r = openRowFile(dataDir, SOLARFARMS_DATA_FILE_NAME_PREFIX + project.project_name())) {
            while (r.next()) {
                c_solarfarm_data.add(SolarfarmData.builder()
                        .neighbourhoodcode(r.getString("neighbourhoodcode"))
                        .gc_id(r.getString("gc_id"))
                        .gc_name(r.getString("gc_name"))
                        .owner_id(r.getString("owner_id"))
                        .streetname(r.getString("streetname"))
                        .house_number(r.getIntN("house_number"))
                        .house_letter(r.getString("house_letter"))
                        .house_addition(r.getString("house_addition"))
                        .postalcode(r.getString("postalcode"))
                        .city(r.getString("city"))
                        .gridnode_id(r.getString("gridnode_id"))
                        .initially_active(r.getBoolean("initially_active"))
                        //Null when the column is absent, which every project file still is; both builders then fall back to avgc_data.defaultPVOrientation().
                        .orientation(r.getEnum(OL_PVOrientation.class, "orientation"))
                        .capacity_electric_kw(r.getDouble("capacity_electric_kw"))
                        .connection_capacity_kw(r.getDouble("connection_capacity_kw"))
                        .contracted_delivery_capacity_kw(r.getDoubleN("contracted_delivery_capacity_kw"))
                        .contracted_feed_in_capacity_kw(r.getDoubleN("contracted_feed_in_capacity_kw"))
                        .latitude(r.getDouble("latitude"))
                        .longitude(r.getDouble("longitude"))
                        .polygon(r.getString("polygon"))
                        .build());
            }
        }
    }

    protected void readWindfarmData(Path dataDir, LoaderProjectSettings project) throws IOException {
        try (RowReader r = openRowFile(dataDir, WINDFARMS_DATA_FILE_NAME_PREFIX + project.project_name())) {
            while (r.next()) {
                c_windfarm_data.add(WindfarmData.builder()
                        .neighbourhoodcode(r.getString("neighbourhoodcode"))
                        .gc_id(r.getString("gc_id"))
                        .gc_name(r.getString("gc_name"))
                        .owner_id(r.getString("owner_id"))
                        .streetname(r.getString("streetname"))
                        .house_number(r.getIntN("house_number"))
                        .house_letter(r.getString("house_letter"))
                        .house_addition(r.getString("house_addition"))
                        .postalcode(r.getString("postalcode"))
                        .city(r.getString("city"))
                        .gridnode_id(r.getString("gridnode_id"))
                        .initially_active(r.getBoolean("initially_active"))
                        .capacity_electric_kw(r.getDouble("capacity_electric_kw"))
                        .connection_capacity_kw(r.getDouble("connection_capacity_kw"))
                        .contracted_delivery_capacity_kw(r.getDoubleN("contracted_delivery_capacity_kw"))
                        .contracted_feed_in_capacity_kw(r.getDoubleN("contracted_feed_in_capacity_kw"))
                        .latitude(r.getDouble("latitude"))
                        .longitude(r.getDouble("longitude"))
                        .polygon(r.getString("polygon"))
                        .build());
            }
        }
    }

    protected void readElectrolyserData(Path dataDir, LoaderProjectSettings project) throws IOException {
        try (RowReader r = openRowFile(dataDir, ELECTROLYSERS_DATA_FILE_NAME_PREFIX + project.project_name())) {
            while (r.next()) {
                c_electrolyser_data.add(ElectrolyserData.builder()
                        .gc_id(r.getString("gc_id"))
                        .gc_name(r.getString("gc_name"))
                        .owner_id(r.getString("owner_id"))
                        .streetname(r.getString("streetname"))
                        .house_number(r.getIntN("house_number"))
                        .house_letter(r.getString("house_letter"))
                        .house_addition(r.getString("house_addition"))
                        .postalcode(r.getString("postalcode"))
                        .city(r.getString("city"))
                        .gridnode_id(r.getString("gridnode_id"))
                        .initially_active(r.getBoolean("initially_active"))
                        .capacity_electric_kw(r.getDouble("capacity_electric_kw"))
                        .connection_capacity_kw(r.getDouble("connection_capacity_kw"))
                        .contracted_delivery_capacity_kw(r.getDoubleN("contracted_delivery_capacity_kw"))
                        .contracted_feed_in_capacity_kw(r.getDoubleN("contracted_feed_in_capacity_kw"))
                        .default_operation_mode(r.getEnum(OL_ElectrolyserOperationMode.class, "default_operation_mode"))
                        .conversion_efficiency(r.getDouble("conversion_efficiency"))
                        .min_production_ratio(r.getDoubleN("min_production_ratio"))
                        .idle_consumption_power_ratio(r.getDoubleN("idle_consumption_power_ratio"))
                        .start_up_time_shutdown_h(r.getDoubleN("start_up_time_shutdown_h"))
                        .start_up_time_standby_h(r.getDoubleN("start_up_time_standby_h"))
                        .start_up_time_idle_h(r.getDoubleN("start_up_time_idle_h"))
                        .load_change_time_h(r.getDoubleN("load_change_time_h"))
                        .latitude(r.getDouble("latitude"))
                        .longitude(r.getDouble("longitude"))
                        .polygon(r.getString("polygon"))
                        .build());
            }
        }
    }

    protected void readBatteryData(Path dataDir, LoaderProjectSettings project) throws IOException {
        try (RowReader r = openRowFile(dataDir, BATTERIES_DATA_FILE_NAME_PREFIX + project.project_name())) {
            while (r.next()) {
                c_battery_data.add(BatteryData.builder()
                        .gc_id(r.getString("gc_id"))
                        .gc_name(r.getString("gc_name"))
                        .owner_id(r.getString("owner_id"))
                        .streetname(r.getString("streetname"))
                        .house_number(r.getIntN("house_number"))
                        .house_letter(r.getString("house_letter"))
                        .house_addition(r.getString("house_addition"))
                        .postalcode(r.getString("postalcode"))
                        .city(r.getString("city"))
                        .gridnode_id(r.getString("gridnode_id"))
                        .initially_active(r.getBoolean("initially_active"))
                        .storage_capacity_kwh(r.getDouble("storage_capacity_kwh"))
                        .capacity_electric_kw(r.getDouble("capacity_electric_kw"))
                        .connection_capacity_kw(r.getDouble("connection_capacity_kw"))
                        .contracted_delivery_capacity_kw(r.getDoubleN("contracted_delivery_capacity_kw"))
                        .contracted_feed_in_capacity_kw(r.getDoubleN("contracted_feed_in_capacity_kw"))
                        .operation_mode(r.getEnum(OL_BatteryOperationMode.class, "operation_mode"))
                        .latitude(r.getDouble("latitude"))
                        .longitude(r.getDouble("longitude"))
                        .polygon(r.getString("polygon"))
                        .build());
            }
        }
    }

    protected void readBackupGeneratorData(Path dataDir, LoaderProjectSettings project) throws IOException {
        try (RowReader r = openRowFile(dataDir, BACKUP_GENERATORS_DATA_FILE_NAME_PREFIX + project.project_name())) {
            while (r.next()) {
                c_backupGenerators.add(BackupGeneratorData.builder()
                        .gc_id(r.getString("gc_id"))
                        .gc_name(r.getString("gc_name"))
                        .owner_id(r.getString("owner_id"))
                        .streetname(r.getString("streetname"))
                        .house_number(r.getIntN("house_number"))
                        .house_letter(r.getString("house_letter"))
                        .house_addition(r.getString("house_addition"))
                        .postalcode(r.getString("postalcode"))
                        .city(r.getString("city"))
                        .gridnode_id(r.getString("gridnode_id"))
                        .initially_active(r.getBoolean("initially_active"))
                        .energycarrier(r.getEnum(OL_EnergyCarriers.class, "energycarrier"))
                        .efficiency(r.getDouble("efficiency"))
                        .capacity_electric_kw(r.getDouble("capacity_electric_kw"))
                        .connection_capacity_kw(r.getDouble("connection_capacity_kw"))
                        .contracted_delivery_capacity_kw(r.getDoubleN("contracted_delivery_capacity_kw"))
                        .contracted_feedin_capacity_kw(r.getDoubleN("contracted_feedin_capacity_kw"))
                        .latitude(r.getDouble("latitude"))
                        .longitude(r.getDouble("longitude"))
                        .polygon(r.getString("polygon"))
                        .build());
            }
        }
    }

    protected void readDistrictHeatingStationData(Path dataDir, LoaderProjectSettings project) throws IOException {
        try (RowReader r = openRowFile(dataDir, DISTRICTHEATINGSTATIONS_DATA_FILE_NAME_PREFIX + project.project_name())) {
            while (r.next()) {
                c_districtHeatingStation_data.add(DistrictHeatingStationData.builder()
                        .gc_id(r.getString("gc_id"))
                        .gc_name(r.getString("gc_name"))
                        .owner_id(r.getString("owner_id"))
                        .gridnode_id(r.getString("gridnode_id"))
                        .heatnode_id(r.getString("heatnode_id"))
                        .heating_type(r.getEnum(OL_GridConnectionHeatingType.class, "heating_type"))
                        .initially_active(r.getBoolean("initially_active"))
                        .capacity_electricity_kw(r.getDoubleN("capacity_electricity_kw"))
                        .connection_capacity_electricity_kw(r.getDoubleN("connection_capacity_electricity_kw"))
                        .contracted_delivery_capacity_electricity_kw(r.getDoubleN("contracted_delivery_capacity_electricity_kw"))
                        .contracted_feed_in_capacity_electricity_kw(r.getDoubleN("contracted_feed_in_capacity_electricity_kw"))
                        .capacity_heat_kw(r.getDoubleN("capacity_heat_kw"))
                        .storage_power_kw(r.getDoubleN("storage_power_kw"))
                        .storage_capacity_kwh(r.getDoubleN("storage_capacity_kwh"))
                        .latitude(r.getDouble("latitude"))
                        .longitude(r.getDouble("longitude"))
                        .polygon(r.getString("polygon"))
                        .build());
            }
        }
    }

    protected void readChargingstationData(Path dataDir, LoaderProjectSettings project) throws IOException {
        try (RowReader r = openRowFile(dataDir, CHARGINGSTATIONS_DATA_FILE_NAME_PREFIX + project.project_name())) {
            while (r.next()) {
                c_chargingstation_data.add(ChargingstationData.builder()
                        .gc_id(r.getString("gc_id"))
                        .gc_name(r.getString("gc_name"))
                        .owner_id(r.getString("owner_id"))
                        .streetname(r.getString("streetname"))
                        .house_number(r.getIntN("house_number"))
                        .house_letter(r.getString("house_letter"))
                        .house_addition(r.getString("house_addition"))
                        .postalcode(r.getString("postalcode"))
                        .city(r.getString("city"))
                        .gridnode_id(r.getString("gridnode_id"))
                        .connection_capacity_kw(r.getDoubleN("connection_capacity_kw"))
                        .vehicle_type(r.getEnum(OL_VehicleType.class, "vehicle_type"))
                        .uses_charging_sessions(r.getBoolean("uses_charging_sessions"))
                        .number_of_sockets(r.getIntN("number_of_sockets"))
                        .power_per_socket_kw(r.getDoubleN("power_per_socket_kw"))
                        .initially_active(r.getBoolean("initially_active"))
                        .latitude(r.getDouble("latitude"))
                        .longitude(r.getDouble("longitude"))
                        .polygon(r.getString("polygon"))
                        .build());
            }
        }
    }

    protected void readNeighbourhoodData(Path dataDir, LoaderProjectSettings project, User user) throws IOException {
        try (RowReader r = openRowFile(dataDir, NEIGHBOURHOOD_DATA_FILE_NAME_PREFIX + project.project_name())) {
            while (r.next()) {
                String code = r.getString("neighbourhoodcode");
                if (!NBHIsActive(code, user)) {
                    continue;
                }
                c_neighbourhood_data.add(NeighbourhoodData.builder()
                        .neighbourhoodcode(code)
                        .neighbourhoodname(r.getString("neighbourhoodname"))
                        .districtcode(r.getString("districtcode"))
                        .neighbourhoodtype(r.getEnum(OL_GISObjectType.class, "neighbourhoodtype"))
                        .latitude(r.getDouble("latitude"))
                        .longitude(r.getDouble("longitude"))
                        .polygon(r.getString("polygon"))

                        //Energy totals
                        .avg_house_elec_delivery_kwh_p_yr(r.getDoubleN("avg_house_elec_delivery_kwh_p_yr"))
                        .avg_house_gas_delivery_m3_p_yr(r.getDoubleN("avg_house_gas_delivery_m3_p_yr"))
                        .avg_number_of_cars_per_house(r.getDoubleN("avg_number_of_cars_per_house"))
                        .total_comp_elec_delivery_kwh_p_yr(r.getDoubleN("total_comp_elec_delivery_kwh_p_yr"))
                        .total_comp_gas_delivery_m3_p_yr(r.getDoubleN("total_comp_gas_delivery_m3_p_yr"))
                        .total_nr_comp_cars(r.getIntN("total_nr_comp_cars"))
                        .total_nr_comp_vans(r.getIntN("total_nr_comp_vans"))
                        .total_nr_comp_trucks(r.getIntN("total_nr_comp_trucks"))
                        .build());
            }
        }
    }

    protected void readCableData(Path dataDir, LoaderProjectSettings project) throws IOException {
        try (RowReader r = openRowFile(dataDir, CABLES_DATA_FILE_NAME_PREFIX + project.project_name())) {
            while (r.next()) {
                c_cable_data.add(CableData.builder()
                        .fid(r.getString("fid"))
                        .type(r.getEnum(OL_GISObjectType.class, "type"))
                        .status(r.getBoolean("status"))
                        .nominal_voltage_v(r.getDoubleN("nominal_voltage_v"))
                        .label(r.getString("label"))
                        .description(r.getString("description"))
                        .latitude(0)
                        .longitude(0)   // lat/lon intentionally not loaded
                        .line(r.getString("line"))
                        .build());
            }
        }
    }

    protected void readParcelData(Path dataDir, LoaderProjectSettings project) throws IOException {
        try (RowReader r = openRowFile(dataDir, PARCELS_DATA_FILE_NAME_PREFIX + project.project_name())) {
            while (r.next()) {
                c_parcel_data.add(ParcelData.builder()
                        .parcel_id(r.getString("parcel_id"))
                        .name(r.getString("name"))
                        .streetname(r.getString("streetname"))
                        .house_number(r.getIntN("house_number"))
                        .house_letter(r.getString("house_letter"))
                        .house_addition(r.getString("house_addition"))
                        .postalcode(r.getString("postalcode"))
                        .city(r.getString("city"))
                        .polygon_area_m2(r.getDouble("polygon_area_m2"))
                        .latitude(r.getDouble("latitude"))
                        .longitude(r.getDouble("longitude"))
                        .polygon(r.getString("polygon"))
                        .build());
            }
        }
    }

    protected void readParkingSpaceData(Path dataDir, LoaderProjectSettings project) throws IOException {
        try (RowReader r = openRowFile(dataDir, PARKING_SPACES_DATA_FILE_NAME_PREFIX + project.project_name())) {
            while (r.next()) {
                c_parkingSpace_data.add(ParkingSpaceData.builder()
                        .parking_id(r.getString("parking_id"))
                        .street(r.getString("street"))
                        .type(r.getEnum(OL_ParkingSpaceType.class, "type"))
                        .additional_info(r.getString("additional_info"))
                        .pv_potential_kwp(r.getDoubleN("pv_potential_kwp"))
                        .gridnode_id(r.getString("gridnode_id"))
                        .latitude(r.getDoubleN("latitude"))
                        .longitude(r.getDoubleN("longitude"))
                        .polygon(r.getString("polygon"))
                        .build());
            }
        }
    }

    // ---------------------------------------------------------------- file helpers

    /**
     * Looks for {baseName}.xlsx then {baseName}.csv in dataDir.
     * Returns an empty reader if neither exists.
     */
    protected static RowReader openRowFile(Path dataDir, String baseName) throws IOException {
        return openRowFile(dataDir, baseName, null);
    }

    protected static RowReader openRowFile(Path dataDir, String baseName, String sheetName) throws IOException {
        Path xlsx = dataDir.resolve(baseName + ".xlsx");
        if (Files.exists(xlsx)) {
            return RowReader.open(xlsx, sheetName);
        }
        Path csv = dataDir.resolve(baseName + ".csv");
        if (Files.exists(csv)) {
            return RowReader.open(csv);
        }
        return RowReader.empty();
    }

    /**
     * Looks for {baseName}.xlsx (using sheetName) then {baseName}.csv in dataDir.
     * Returns an empty reader if neither exists.
     */
    protected static ColumnReader openColumnFile(Path dataDir, String baseName, String sheetName) throws IOException {
        Path xlsx = dataDir.resolve(baseName + ".xlsx");
        if (Files.exists(xlsx)) {
            return ColumnReader.openExcel(xlsx, sheetName);
        }
        Path csv = dataDir.resolve(baseName + ".csv");
        if (Files.exists(csv)) {
            return ColumnReader.openCsv(csv);
        }
        return ColumnReader.empty();
    }

    protected static TextFile textFileIfPresent(Path csv) {
        return Files.exists(csv) ? new TextFile(csv.toString()) : null;
    }

    // ---------------------------------------------------------------- typed helpers

    /** Strips the "panduid." prefix that historic BAG exports prepend to building IDs. */
    protected static String stripPanduid(String id) {
        return (id != null) ? id.replace("panduid.", "") : null;
    }

    // ---------------------------------------------------------------- NBH access

    protected boolean NBHIsActive(String NBHCode, User user) {
        if (user.NBHAccessType() == OL_UserNBHAccessType.FULL) {
            return true;
        }
        return user.NBHAccessType() == OL_UserNBHAccessType.SPECIFIED
                && user.accessibleNBH().contains(NBHCode);
    }

    // ---------------------------------------------------------------- NBH filtering

    protected void f_removeObjectsNotInActiveNBH(User user) {
        c_gridNode_data.removeIf(d ->
                !d.gridnode_id().equals("T0") && !f_isLocatedInActiveNBH(d.latitude(), d.longitude(), user));
        c_districtHeatingNode_data.removeIf(d ->
                d.type() != OL_HeatNodeType.ROOT && !f_isLocatedInActiveNBH(d.latitude(), d.longitude(), user));
        c_companyBuilding_data.removeIf(d  -> !f_isLocatedInActiveNBH(d.latitude(), d.longitude(), user));
        c_houseBuilding_data.removeIf(d    -> !f_isLocatedInActiveNBH(d.latitude(), d.longitude(), user));
        c_remainingBuilding_data.removeIf(d -> !f_isLocatedInActiveNBH(d.latitude(), d.longitude(), user));
        c_solarfarm_data.removeIf(d        -> !f_isLocatedInActiveNBH(d.latitude(), d.longitude(), user));
        c_windfarm_data.removeIf(d         -> !f_isLocatedInActiveNBH(d.latitude(), d.longitude(), user));
        c_battery_data.removeIf(d          -> !f_isLocatedInActiveNBH(d.latitude(), d.longitude(), user));
        c_backupGenerators.removeIf(d      -> !f_isLocatedInActiveNBH(d.latitude(), d.longitude(), user));
        c_districtHeatingStation_data.removeIf(d -> !f_isLocatedInActiveNBH(d.latitude(), d.longitude(), user));
        c_chargingstation_data.removeIf(d  -> !f_isLocatedInActiveNBH(d.latitude(), d.longitude(), user));
        c_parkingSpace_data.removeIf(d     -> !f_isLocatedInActiveNBH(d.latitude(), d.longitude(), user));
        c_parcel_data.removeIf(d           -> !f_isLocatedInActiveNBH(d.latitude(), d.longitude(), user));
        c_cable_data.removeIf(d            -> !f_isLocatedInActiveNBH(d.latitude(), d.longitude(), user));
    }

    public boolean f_isLocatedInActiveNBH(double lat, double lon, User user) {
        if (user.NBHAccessType() == OL_UserNBHAccessType.FULL) {
            return true;
        }
        for (NeighbourhoodData activeNBH : c_neighbourhood_data) {
            throw new RuntimeException("FIX FOR NEW GIS SETUP");
            /*
            if (activeNBH.polygon().contains(lat, lon)) return true;
            */
        }
        return false;
    }

    @Override
    public void close() {} // no resources to release
}
