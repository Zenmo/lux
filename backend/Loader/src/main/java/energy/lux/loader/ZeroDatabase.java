package energy.lux.loader;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import energy.lux.engine.optionlists.OL_BatteryOperationMode;
import energy.lux.engine.optionlists.OL_ElectrolyserOperationMode;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.engine.optionlists.OL_GridNodeType;
import energy.lux.engine.optionlists.OL_PVOrientation;
import energy.lux.engine.optionlists.OL_ProfileUnits;
import energy.lux.engine.optionlists.OL_VehicleType;
import energy.lux.loader.datarecords.BatteryData;
import energy.lux.loader.datarecords.BuildingData;
import energy.lux.loader.datarecords.CableData;
import energy.lux.loader.datarecords.ChargerProfileData;
import energy.lux.loader.datarecords.ChargingstationData;
import energy.lux.loader.datarecords.CustomProfileData;
import energy.lux.loader.datarecords.DefaultProfilesData;
import energy.lux.loader.datarecords.ElectrolyserData;
import energy.lux.loader.datarecords.GridNodeData;
import energy.lux.loader.datarecords.NeighbourhoodData;
import energy.lux.loader.datarecords.ProjectData;
import energy.lux.loader.datarecords.SolarfarmData;
import energy.lux.loader.datarecords.WindfarmData;

/**
 * PHASE 2: headless faithful port of the loader's data-read path
 * ({@code f_readDatabase_Demo_Bedrijventerrein} + the {@code f_set*_data} functions).
 *
 * <p>Ingest strategy (recon: dataset-dto): the demo dataset is a plain HSQLDB {@code db.script}, and
 * AnyLogic itself embeds HSQLDB 2.7.1 to read it. We open the SAME database via JDBC read-only and run the
 * SAME unordered {@code SELECT * FROM <table>} queries the loader's QueryDSL {@code selectFrom(t).list()}
 * runs. HSQLDB returns unordered scans of a MEMORY/IDENTITY-PK table in PK (= insertion = db.script file)
 * order, which is the CREATION ORDER the engine depends on (verified: GRIDNODES AL_IDs 2079..2116 ascending).
 * This is more faithful and robust than hand-parsing the SQL (JDBC handles the {@code E0} literals, NULLs and
 * type coercion for free). {@code settings.reloadDatabase()} is false for this project, so db.script is
 * authoritative and no Excel re-import happens.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class ZeroDatabase implements AutoCloseable {

    static { try { Class.forName("org.hsqldb.jdbc.JDBCDriver"); } catch (ClassNotFoundException e) { throw new RuntimeException(e); } }

    private final Connection conn;
    private final ProjectData project;

    // ---- the c_*_data collections, in creation order ----
    public DefaultProfilesData defaultProfiles_data;
    public final List<ChargerProfileData> c_chargerProfiles_data = new ArrayList<>();
    public final List<GridNodeData> c_gridNode_data = new ArrayList<>();
    public final List<BuildingData> c_companyBuilding_data = new ArrayList<>();
    public final List<BuildingData> c_houseBuilding_data = new ArrayList<>();     // BUSINESSPARK f_setBuilding_data never fills this (2-way split -> houses stay empty; Woonwijk fills it)
    public final List<BuildingData> c_remainingBuilding_data = new ArrayList<>();
    // P3 (ZORM survey) pools (Zero_Loader.Variables). f_getSurveyGCBuildingData moves matched buildings out of
    // c_companyBuilding_data into c_surveyCompanyBuilding_data; the BAG/Vallum-created packages go to
    // c_vallumBuilding_data. Empty/no-op unless a survey fixture is present.
    public final List<BuildingData> c_surveyCompanyBuilding_data = new ArrayList<>();
    public final List<BuildingData> c_vallumBuilding_data = new ArrayList<>();
    // map_buildingData_Vallum (Zero_Loader.Variables): BAG panden keyed by pand-id, normally populated by
    // com.zenmo.vallum.PandKt.fetchBagPanden(surveys). Headless has NO live BAG API (rules: no external calls),
    // so this stays null -> the f_getSurveyGCBuildingData BAG branch is dormant. Typed faithfully.
    public java.util.Map<String, com.zenmo.bag.Pand> map_buildingData_Vallum;
    public final List<SolarfarmData> c_solarfarm_data = new ArrayList<>();
    public final List<WindfarmData> c_windfarm_data = new ArrayList<>();
    public final List<ElectrolyserData> c_electrolyser_data = new ArrayList<>();
    public final List<BatteryData> c_battery_data = new ArrayList<>();
    public final List<ChargingstationData> c_chargingstation_data = new ArrayList<>();
    public final List<NeighbourhoodData> c_neighbourhood_data = new ArrayList<>();
    public final List<CableData> c_cable_data = new ArrayList<>();
    public final List<CustomProfileData> c_customProfiles_data = new ArrayList<>();

    
    ZeroDatabase(String dbBasePath, ProjectData project) {
        this.project = project;
        String url = "jdbc:hsqldb:file:" + dbBasePath.replace('\\', '/') + ";readonly=true;shutdown=false";
        try {
            this.conn = DriverManager.getConnection(url, "SA", "");
        } catch (SQLException e) {
            throw new RuntimeException("Cannot open HSQLDB at " + dbBasePath, e);
        }
    }

    /**
     * Mirrors the fixed f_set*_data call sequence in the demo's f_readDatabase (BUSINESSPARK alp:183-205 /
     * WOONWIJK alp:192-216). The three EA tables SOLARFARMS / ELECTROLYSERS / CHARGERPROFILES are
     * <b>project-optional</b>: Demo_Woonwijk's db.script has none of them (and its f_readDatabase comments the
     * matching setters out), so we guard each read on the table actually existing rather than eating a
     * "table not found" SQLException. DHW_PROFILES is <b>not</b> read — and that is FAITHFUL, not a shortcut:
     * its loader {@code f_setDHWProfile_data} is {@code ExcludeFromBuild=true} AND commented out at its only
     * call site (WOONWIJK alp:216), exactly like {@code f_setChargerProfiles_data} — so AnyLogic never populates
     * {@code map_nrOfResidentsToDHWProfiles_data} either, and DHW hot water falls back to the default profile
     * (see f_getDHWProfile). CUSTOM_PROFILES <b>IS</b> read for Woonwijk (corrected 2026-07-14): the earlier
     * "feeds only deferred paths" claim was wrong — the school's measured quarter-hourly demand profile lives
     * there (35 040 rows, kWh per quarter) and the Woonwijk Main agent routes the school GC onto it via its
     * f_addElectricityDemandProfile override (LUX_Demo_Woonwijk.alp:886-889); without it the school got the
     * uniform pool rate (+4.75 MWh vs golden, bit-stable). The two PBL tables stay unread ({@code
     * use_pbl_data=false}). The per-table row order is PK order (no ORDER BY), i.e. db.script = insertion =
     * creation order.
     */
    void readDatabase() {
        try {
            setDefaultProfiles_data();
            // f_setCustomProfiles_data (LUX_Demo_Woonwijk.alp:801-811) — Woonwijk-only Main-agent function.
            if (project.residential() && tableExists("CUSTOM_PROFILES")) setCustomProfiles_data();
            if (tableExists("CHARGERPROFILES")) setChargerProfiles_data();   // absent for Woonwijk
            setGridNode_data();
            setBuilding_data();
            if (tableExists("SOLARFARMS")) setSolarfarm_data();              // absent for Woonwijk
            setWindfarm_data();
            if (tableExists("ELECTROLYSERS")) setElectrolyser_data();        // absent for Woonwijk
            setBattery_data();
            setChargingstation_data();
            setNeighbourhood_data();
            setCable_data();
        } catch (SQLException e) {
            throw new RuntimeException("f_readDatabase failed", e);
        }
    }

    /** True iff a base TABLE with this (upper-case) name exists in the PUBLIC schema. */
    private boolean tableExists(String table) {
        try (ResultSet rs = conn.getMetaData().getTables(null, "PUBLIC", table, new String[]{"TABLE"})) {
            return rs.next();
        } catch (SQLException e) {
            return false;
        }
    }

    // ---------------------------------------------------------------- profiles
    private void setCustomProfiles_data() throws SQLException {
        List<Double> arguments_h = new ArrayList<>(), valuesList = new ArrayList<>();
        try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery("SELECT T_H, SCHOOL FROM CUSTOM_PROFILES")) {
            while (rs.next()) {
                arguments_h.add(rs.getDouble(1));
                valuesList.add(rs.getDouble(2));
            }
        }
            c_customProfiles_data.add(CustomProfileData.builder().
            customProfileID("school").
            argumentsList(arguments_h).
            valuesList(valuesList).
            profileUnits(OL_ProfileUnits.KWHPQUARTERHOUR).
            build());
    }

    /** PROFILES: parallel column lists (hourly, 8760 rows) -> DefaultProfilesData (alp:636-671). */
    private void setDefaultProfiles_data() throws SQLException {
        List<Double> tH = new ArrayList<>(), amb = new ArrayList<>(), pvS = new ArrayList<>(), pvEW = new ArrayList<>(),
                wind = new ArrayList<>(), epex = new ArrayList<>(), co2 = new ArrayList<>(), houseE = new ArrayList<>(),
                houseHW = new ArrayList<>(), houseCook = new ArrayList<>(), officeE = new ArrayList<>(), buildingH = new ArrayList<>();
        String sql = "SELECT T_H, AMBIENT_TEMPERATURE_DEG_C, SOLAR_E_PROD_SOUTH35DEG_NORMALIZED, "
                + "SOLAR_E_PROD_EASTWEST15DEG_NORMALIZED, WIND_E_PROD_NORMALIZED, DAY_AHEAD_PRICE_EUR_P_MWH, "
                + "CO2_FACTOR_KG_PER_KWH, HOUSE_E_DEMAND_OTHER, HOUSE_H_DEMAND_HOT_WATER, HOUSE_COOKING_DEMAND, "
                + "BUILDING_E_DEMAND_OTHER, BUILDING_H_DEMAND FROM PROFILES";
        try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery(sql)) {
            while (rs.next()) {
                tH.add(rs.getDouble(1)); amb.add(rs.getDouble(2)); pvS.add(rs.getDouble(3)); pvEW.add(rs.getDouble(4));
                wind.add(rs.getDouble(5)); epex.add(rs.getDouble(6)); co2.add(rs.getDouble(7)); houseE.add(rs.getDouble(8));
                houseHW.add(rs.getDouble(9)); houseCook.add(rs.getDouble(10)); officeE.add(rs.getDouble(11)); buildingH.add(rs.getDouble(12));
            }
        }
        defaultProfiles_data = DefaultProfilesData.builder()
                .arguments_hr(tH)
                .ambientTemperatureProfile_degC(amb)
                .PVProductionProfile35DegSouth_fr(pvS)
                .PVProductionProfile15DegEastWest_fr(pvEW)
                .windProductionProfile_fr(wind)
                .epexProfile_eurpMWh(epex)
                .CO2EmissionFactorElectricityImport_kgpkWh(co2)
                .defaultHouseElectricityDemandProfile_fr(houseE)
                .defaultHouseHotWaterDemandProfile_fr(houseHW)
                .defaultHouseCookingDemandProfile_fr(houseCook)
                .defaultOfficeElectricityDemandProfile_fr(officeE)
                .defaultBuildingHeatDemandProfile_fr(buildingH)
                .build();
    }

    /** CHARGERPROFILES loaded COLUMN-WISE: one ChargerProfileData per column CS1..CS79 (alp:715-725). */
    private void setChargerProfiles_data() throws SQLException {
        for (int i = 1; i < 80; i++) {                          // i<80 => CS1..CS79 (79 columns)
            String col = "CS" + i;
            List<String> values = new ArrayList<>();
            try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery("SELECT " + col + " FROM CHARGERPROFILES")) {
                while (rs.next()) { String v = rs.getString(1); if (v != null) values.add(v); }  // removeIf(null)
            }
            c_chargerProfiles_data.add(ChargerProfileData.builder()
                    .chargerProfileID("ChargerProfile: " + col)
                    .valuesList(values)
                    .build());
        }
    }

    // ---------------------------------------------------------------- topology + assets

    /** GRIDNODES: only STATUS=TRUE rows, in PK order (alp:278 selectFrom(gridnodes).where(gridnodes.status)). */
    private void setGridNode_data() throws SQLException {
        try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery("SELECT * FROM GRIDNODES WHERE STATUS=TRUE")) {
            while (rs.next()) {
                c_gridNode_data.add(GridNodeData.builder()
                        .gridnode_id(str(rs, "GRIDNODE_ID"))
                        .fid(str(rs, "FID"))
                        .status(rs.getBoolean("STATUS"))
                        .type(enumOf(OL_GridNodeType.class, str(rs, "TYPE")))
                        .description(str(rs, "DESCRIPTION"))
                        .latitude(rs.getDouble("LATITUDE"))
                        .longitude(rs.getDouble("LONGITUDE"))
                        .parent_node_id(str(rs, "PARENT_NODE_ID"))
                        .is_capacity_available(rs.getBoolean("IS_CAPACITY_AVAILABLE"))
                        .capacity_kw(rs.getDouble("CAPACITY_KW"))
                        // subscope, service_area_polygon, profile_data_kWh not loaded -> left null
                        .build());
            }
        }
    }

    /**
     * BUILDINGS split — <b>project-parameterized</b> (the split rule lives in the demo's f_setBuilding_data,
     * NOT in the generic loader). {@code building_id} has the literal "panduid." prefix stripped in both.
     * <ul>
     *   <li><b>BUSINESSPARK</b> (LUX_Demo_Bedrijventerrein.alp:610-620): 2-way. company iff
     *       {@code purpose != null && !contains("woonfunctie") && polygon_area_m2 > 150}; else remaining.
     *       {@code c_houseBuilding_data} is never filled (the ~552 residential buildings become GIS-only
     *       "remaining" buildings with no grid connection / demand).</li>
     *   <li><b>RESIDENTIAL</b> (LUX_Demo_Woonwijk.alp:634-648): 3-way, <b>NO area threshold</b>. company iff
     *       {@code purpose != null && !contains("woonfunctie")}; house iff
     *       {@code purpose != null && contains("woonfunctie")}; else remaining. This is where the house
     *       chain actually runs.</li>
     * </ul>
     */
    private void setBuilding_data() throws SQLException {
        if (project.residential()) setBuilding_data_residential();
        else setBuilding_data_businesspark();
    }

    /** BUSINESSPARK 2-way split (company iff non-woonfunctie AND area>150). Only a subset of columns loaded. */
    private void setBuilding_data_businesspark() throws SQLException {
        try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery("SELECT * FROM BUILDINGS")) {
            while (rs.next()) {
                String purpose = str(rs, "PURPOSE");
                String buildingId = str(rs, "BUILDING_ID");
                if (buildingId != null) buildingId = buildingId.replace("panduid.", "");
                Double area = dblN(rs, "POLYGON_AREA_M2");
                BuildingData b = BuildingData.builder()
                        .address_id(str(rs, "ADDRESS_ID"))
                        .building_id(buildingId)
                        .streetname(str(rs, "STREETNAME"))
                        .house_number(integ(rs, "HOUSE_NUMBER"))
                        .house_letter(str(rs, "HOUSE_LETTER"))
                        .house_addition(str(rs, "HOUSE_ADDITION"))
                        .postalcode(str(rs, "POSTALCODE"))
                        .city(str(rs, "CITY"))
                        .build_year(integ(rs, "BUILD_YEAR"))
                        .status(str(rs, "STATUS"))
                        .purpose(purpose)
                        .address_floor_surface_m2(dblN(rs, "ADDRESS_FLOOR_SURFACE_M2"))
                        .polygon_area_m2(area)
                        .annotation(str(rs, "ANNOTATION"))
                        .extra_info(str(rs, "EXTRA_INFO"))
                        .gridnode_id(str(rs, "GRIDNODE_ID"))
                        .latitude(dblN(rs, "LATITUDE"))
                        .longitude(dblN(rs, "LONGITUDE"))
                        .polygon(str(rs, "POLYGON"))
                        .use_pbl_data(false)
                        // NOT loaded by the BUSINESSPARK override -> left null: gc_id, contracted_capacity_kw,
                        // electricity_consumption_kwhpa, gas_consumption_m3pa, pv_installed_kwp, pv_potential_kwp,
                        // pv_orientation, energy_label, has_private_parking, heating_type, heatnode_id and the PBL
                        // fields (dwelling_type, ownership_type, cooking_type, insulation_label, local_factor,
                        // regional_climate_correction_factor)
                        .build();
                boolean isCompany = purpose != null && !purpose.contains("woonfunctie") && area != null && area > 150;
                if (isCompany) c_companyBuilding_data.add(b); else c_remainingBuilding_data.add(b);
            }
        }
    }

    /**
     * RESIDENTIAL (Demo_Woonwijk) 3-way split + column read, faithful to f_buildingRecordBuilder
     * (LUX_Demo_Woonwijk.alp:232-284). Loads the <b>electricity-relevant</b> extra columns the residential
     * builder reads: {@code ELECTRICITY_CONSUMPTION_KWHPA} (populated per-house -> deterministic house
     * demand, so the uniform(2479±1000) fallback is NOT hit), {@code PRIVATE_PARKING} (drives EV-vs-petroleum),
     * {@code PV_ORIENTATION}. Faithful to the builder, {@code pv_installed_kwp}/{@code pv_potential_kwp} are
     * <b>NOT</b> read (commented out in the .alp -> null -> no house PV asset; the PVPotential backfill only
     * writes slider metadata). The <b>heat</b> columns {@code ENERGY_LABEL}/{@code INSULATION_LABEL}/
     * {@code HEATING_TYPE}/{@code COOKING_TYPE} <b>are</b> read (via the ported {@link J_PBLUtil} mappers, as the
     * builder does) — they feed the residential heat path (Phase 2b); {@code GAS_CONSUMPTION_M3PA} was already
     * read. The PBL-only columns (dwelling/ownership/local/regional) stay null: {@code use_pbl_data} is hardcoded
     * false in the builder, so the PBL branch of f_createHouses / f_addHeatAssetsToHouses never fires.
     */
    private void setBuilding_data_residential() throws SQLException {
        try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery("SELECT * FROM BUILDINGS")) {
            while (rs.next()) {
                String purpose = str(rs, "PURPOSE");
                String buildingId = str(rs, "BUILDING_ID");
                if (buildingId != null) buildingId = buildingId.replace("panduid.", "");
                BuildingData b = BuildingData.builder()
                        .address_id(str(rs, "ADDRESS_ID"))
                        .building_id(buildingId)
                        .streetname(str(rs, "STREETNAME"))
                        .house_number(integ(rs, "HOUSE_NUMBER"))
                        .house_letter(str(rs, "HOUSE_LETTER"))
                        .house_addition(str(rs, "HOUSE_ADDITION"))
                        .postalcode(str(rs, "POSTALCODE"))
                        .city(str(rs, "CITY"))
                        .build_year(integ(rs, "BUILD_YEAR"))
                        .status(str(rs, "STATUS"))
                        .purpose(purpose)
                        .address_floor_surface_m2(dblN(rs, "ADDRESS_FLOOR_SURFACE_M2"))
                        .polygon_area_m2(dblN(rs, "POLYGON_AREA_M2"))
                        .annotation(str(rs, "ANNOTATION"))
                        .extra_info(str(rs, "EXTRA_INFO"))
                        //.contracted_capacity_kw(...)   builder comments it out
                        .electricity_consumption_kwhpa(dblN(rs, "ELECTRICITY_CONSUMPTION_KWHPA"))
                        .gas_consumption_m3pa(dblN(rs, "GAS_CONSUMPTION_M3PA"))
                        //.pv_installed_kwp(...)         builder comments it out
                        //.pv_potential_kwp(...)         builder comments it out
                        .pv_orientation(pvOrientationN(rs, "PV_ORIENTATION"))
                        .energy_label(J_PBLUtil.getEnergyLabelOption(str(rs, "ENERGY_LABEL")))   // heat (Phase 2b): "A"->A, "x"/""/null->UNKNOWN
                        .has_private_parking(boolN(rs, "PRIVATE_PARKING"))
                        .gridnode_id(str(rs, "GRIDNODE_ID"))
                        .latitude(dblN(rs, "LATITUDE"))
                        .longitude(dblN(rs, "LONGITUDE"))
                        .polygon(str(rs, "POLYGON"))
                        .heating_type(J_PBLUtil.getHeatingTypeOptionFromPBLData(str(rs, "HEATING_TYPE")))  // "HR"->GAS_BURNER (all Woonwijk houses)
                        // heatnode_id not loaded -> null
                        .use_pbl_data(false)   // hardcoded false in the builder
                        // dwelling_type / ownership_type are PBL-only (use_pbl_data=false) -> null
                        .cooking_type(J_PBLUtil.getPBLCookingTypeOptionFromPBLData(str(rs, "COOKING_TYPE")))  // "GAS"->GAS (all Woonwijk houses)
                        .insulation_label(J_PBLUtil.getInsulationLabelOption(str(rs, "INSULATION_LABEL")))  // "A"->A, ""/null->UNKNOWN (307/705)
                        // gc_id, local_factor and regional_climate_correction_factor not loaded -> null
                        .build();
                if (purpose != null && !purpose.contains("woonfunctie")) c_companyBuilding_data.add(b);
                else if (purpose != null && purpose.contains("woonfunctie")) c_houseBuilding_data.add(b);
                else c_remainingBuilding_data.add(b);
            }
        }
    }

    private void setSolarfarm_data() throws SQLException {
        try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery("SELECT * FROM SOLARFARMS")) {
            while (rs.next()) {
                c_solarfarm_data.add(SolarfarmData.builder()
                        .gc_id(str(rs, "GC_ID"))
                        .gc_name(str(rs, "GC_NAME"))
                        .owner_id(str(rs, "OWNER_ID"))
                        .streetname(str(rs, "STREETNAME"))
                        .house_number(integ(rs, "HOUSE_NUMBER"))
                        .house_letter(str(rs, "HOUSE_LETTER"))
                        .house_addition(str(rs, "HOUSE_ADDITION"))
                        .postalcode(str(rs, "POSTALCODE"))
                        .city(str(rs, "CITY"))
                        .gridnode_id(str(rs, "GRIDNODE_ID"))
                        .initially_active(rs.getBoolean("INITIALLY_ACTIVE"))
                        // orientation not loaded -> null; isSliderGC not loaded -> false
                        .capacity_electric_kw(rs.getDouble("CAPACITY_ELECTRIC_KW"))
                        .connection_capacity_kw(rs.getDouble("CONNECTION_CAPACITY_KW"))
                        .contracted_delivery_capacity_kw(dblN(rs, "CONTRACTED_DELIVERY_CAPACITY_KW"))
                        .contracted_feed_in_capacity_kw(dblN(rs, "CONTRACTED_FEED_IN_CAPACITY_KW"))
                        .latitude(rs.getDouble("LATITUDE"))
                        .longitude(rs.getDouble("LONGITUDE"))
                        .polygon(str(rs, "POLYGON"))
                        .build());
            }
        }
    }

    private void setWindfarm_data() throws SQLException {
        try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery("SELECT * FROM WINDFARMS")) {
            while (rs.next()) {
                c_windfarm_data.add(WindfarmData.builder()
                        .gc_id(str(rs, "GC_ID"))
                        .gc_name(str(rs, "GC_NAME"))
                        .owner_id(str(rs, "OWNER_ID"))
                        .streetname(str(rs, "STREETNAME"))
                        .house_number(integ(rs, "HOUSE_NUMBER"))
                        .house_letter(str(rs, "HOUSE_LETTER"))
                        .house_addition(str(rs, "HOUSE_ADDITION"))
                        .postalcode(str(rs, "POSTALCODE"))
                        .city(str(rs, "CITY"))
                        .gridnode_id(str(rs, "GRIDNODE_ID"))
                        .initially_active(rs.getBoolean("INITIALLY_ACTIVE"))
                        // isSliderGC not loaded -> false
                        .capacity_electric_kw(rs.getDouble("CAPACITY_ELECTRIC_KW"))
                        .connection_capacity_kw(rs.getDouble("CONNECTION_CAPACITY_KW"))
                        .contracted_delivery_capacity_kw(dblN(rs, "CONTRACTED_DELIVERY_CAPACITY_KW"))
                        .contracted_feed_in_capacity_kw(dblN(rs, "CONTRACTED_FEED_IN_CAPACITY_KW"))
                        .latitude(rs.getDouble("LATITUDE"))
                        .longitude(rs.getDouble("LONGITUDE"))
                        .polygon(str(rs, "POLYGON"))
                        .build());
            }
        }
    }

    private void setElectrolyser_data() throws SQLException {
        try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery("SELECT * FROM ELECTROLYSERS")) {
            while (rs.next()) {
                c_electrolyser_data.add(ElectrolyserData.builder()
                        .gc_id(str(rs, "GC_ID"))
                        .gc_name(str(rs, "GC_NAME"))
                        .owner_id(str(rs, "OWNER_ID"))
                        .streetname(str(rs, "STREETNAME"))
                        .house_number(integ(rs, "HOUSE_NUMBER"))
                        .house_letter(str(rs, "HOUSE_LETTER"))
                        .house_addition(str(rs, "HOUSE_ADDITION"))
                        .postalcode(str(rs, "POSTALCODE"))
                        .city(str(rs, "CITY"))
                        .gridnode_id(str(rs, "GRIDNODE_ID"))
                        .initially_active(rs.getBoolean("INITIALLY_ACTIVE"))
                        .capacity_electric_kw(rs.getDouble("CAPACITY_ELECTRIC_KW"))
                        .connection_capacity_kw(rs.getDouble("CONNECTION_CAPACITY_KW"))
                        .contracted_delivery_capacity_kw(dblN(rs, "CONTRACTED_DELIVERY_CAPACITY_KW"))
                        .contracted_feed_in_capacity_kw(dblN(rs, "CONTRACTED_FEED_IN_CAPACITY_KW"))
                        .default_operation_mode(enumOf(OL_ElectrolyserOperationMode.class, str(rs, "DEFAULT_OPERATION_MODE")))
                        .conversion_efficiency(rs.getDouble("CONVERSION_EFFICIENCY"))
                        // detailedElectrolyserModel not loaded -> false
                        .min_production_ratio(dblN(rs, "MIN_PRODUCTION_RATIO"))
                        .idle_consumption_power_ratio(dblN(rs, "IDLE_CONSUMPTION_POWER_RATIO"))
                        .start_up_time_shutdown_h(dblN(rs, "START_UP_TIME_SHUTDOWN_H"))
                        .start_up_time_standby_h(dblN(rs, "START_UP_TIME_STANDBY_H"))
                        .start_up_time_idle_h(dblN(rs, "START_UP_TIME_IDLE_H"))
                        .load_change_time_h(dblN(rs, "LOAD_CHANGE_TIME_H"))
                        .latitude(rs.getDouble("LATITUDE"))
                        .longitude(rs.getDouble("LONGITUDE"))
                        .polygon(str(rs, "POLYGON"))
                        .build());
            }
        }
    }

    private void setBattery_data() throws SQLException {
        try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery("SELECT * FROM BATTERIES")) {
            while (rs.next()) {
                c_battery_data.add(BatteryData.builder()
                        .gc_id(str(rs, "GC_ID"))
                        .gc_name(str(rs, "GC_NAME"))
                        .owner_id(str(rs, "OWNER_ID"))
                        .streetname(str(rs, "STREETNAME"))
                        .house_number(integ(rs, "HOUSE_NUMBER"))
                        .house_letter(str(rs, "HOUSE_LETTER"))
                        .house_addition(str(rs, "HOUSE_ADDITION"))
                        .postalcode(str(rs, "POSTALCODE"))
                        .city(str(rs, "CITY"))
                        .gridnode_id(str(rs, "GRIDNODE_ID"))
                        .initially_active(rs.getBoolean("INITIALLY_ACTIVE"))
                        // isSliderGC not loaded -> false
                        .storage_capacity_kwh(rs.getDouble("STORAGE_CAPACITY_KWH"))
                        .capacity_electric_kw(rs.getDouble("CAPACITY_ELECTRIC_KW"))
                        .connection_capacity_kw(rs.getDouble("CONNECTION_CAPACITY_KW"))
                        .contracted_delivery_capacity_kw(dblN(rs, "CONTRACTED_DELIVERY_CAPACITY_KW"))
                        .contracted_feed_in_capacity_kw(dblN(rs, "CONTRACTED_FEED_IN_CAPACITY_KW"))
                        .operation_mode(enumOf(OL_BatteryOperationMode.class, str(rs, "OPERATION_MODE")))
                        .latitude(rs.getDouble("LATITUDE"))
                        .longitude(rs.getDouble("LONGITUDE"))
                        .polygon(str(rs, "POLYGON"))
                        .build());
            }
        }
    }

    private void setChargingstation_data() throws SQLException {
        try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery("SELECT * FROM CHARGINGSTATIONS")) {
            while (rs.next()) {
                c_chargingstation_data.add(ChargingstationData.builder()
                        .gc_id(str(rs, "GC_ID"))
                        .gc_name(str(rs, "GC_NAME"))
                        .owner_id(str(rs, "OWNER_ID"))
                        .streetname(str(rs, "STREETNAME"))
                        .house_number(integ(rs, "HOUSE_NUMBER"))
                        .house_letter(str(rs, "HOUSE_LETTER"))
                        .house_addition(str(rs, "HOUSE_ADDITION"))
                        .postalcode(str(rs, "POSTALCODE"))
                        .city(str(rs, "CITY"))
                        .gridnode_id(str(rs, "GRIDNODE_ID"))
                        .connection_capacity_kw(dblN(rs, "CONNECTION_CAPACITY_KW"))
                        .vehicle_type(enumOf(OL_VehicleType.class, str(rs, "VEHICLE_TYPE")))
                        // WOONWIJK BUG-COMPAT: the demo's builder never reads this column — LUX_Demo_Woonwijk.alp:569
                        // comments .uses_charging_sessions(...) out, and ChargingstationData is a bare boolean in a
                        // @lombok.Builder class (Class.ChargingstationData.java:22, no @Builder.Default) -> FALSE,
                        // even though the db says TRUE for all 20 rows. FALSE routes f_createChargingStations into the
                        // default-EV branch (numberOfSockets x p_defaultNrOfVehiclesPerChargerSocket = 4 EVs per
                        // charger) — exactly what the RESIDENTIAL_Huidige golden shows (G1..G8 nAssets=4, ~54.6
                        // MWh/yr). BUSINESSPARK's .alp DOES read the column (LUX_Demo_Bedrijventerrein.alp:549).
                        .uses_charging_sessions(project.residential() ? false : rs.getBoolean("USES_CHARGING_SESSIONS"))
                        .number_of_sockets(integ(rs, "NUMBER_OF_SOCKETS"))
                        .power_per_socket_kw(dblN(rs, "POWER_PER_SOCKET_KW"))
                        .initially_active(rs.getBoolean("INITIALLY_ACTIVE"))
                        .latitude(rs.getDouble("LATITUDE"))
                        .longitude(rs.getDouble("LONGITUDE"))
                        .polygon(str(rs, "POLYGON"))
                        .build());
            }
        }
    }

    private void setNeighbourhood_data() throws SQLException {
        try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery("SELECT * FROM NEIGHBOURHOODS")) {
            while (rs.next()) {
                c_neighbourhood_data.add(NeighbourhoodData.builder()
                        .neighbourhoodcode(str(rs, "NEIGHBOURHOODCODE"))
                        .neighbourhoodname(str(rs, "NEIGHBOURHOODNAME"))
                        .districtcode(str(rs, "DISTRICTCODE"))
                        .neighbourhoodtype(enumOf(OL_GISObjectType.class, str(rs, "NEIGHBOURHOODTYPE")))
                        .latitude(rs.getDouble("LATITUDE"))
                        .longitude(rs.getDouble("LONGITUDE"))
                        .polygon(str(rs, "POLYGON"))
                        // energy totals not loaded by the demo override -> left null
                        .build());
            }
        }
    }

    private void setCable_data() throws SQLException {
        try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery("SELECT * FROM CABLES")) {
            while (rs.next()) {
                c_cable_data.add(CableData.builder()
                        .fid(str(rs, "FID"))
                        .type(enumOf(OL_GISObjectType.class, str(rs, "TYPE")))
                        .status(rs.getBoolean("STATUS"))
                        .nominal_voltage_v(dblN(rs, "NOMINAL_VOLTAGE_V"))
                        .label(str(rs, "LABEL"))
                        .description(str(rs, "DESCRIPTION"))
                        .latitude(0)
                        .longitude(0)   // lat/lon not loaded by the demo override
                        .line(str(rs, "LINE"))
                        .build());
            }
        }
    }

    // ---------------------------------------------------------------- typed column helpers

    private static String str(ResultSet rs, String col) throws SQLException { return rs.getString(col); }
    private static Double dblN(ResultSet rs, String col) throws SQLException { double v = rs.getDouble(col); return rs.wasNull() ? null : v; }
    private static Integer integ(ResultSet rs, String col) throws SQLException { int v = rs.getInt(col); return rs.wasNull() ? null : v; }
    private static Boolean boolN(ResultSet rs, String col) throws SQLException { boolean v = rs.getBoolean(col); return rs.wasNull() ? null : v; }
    private static <E extends Enum<E>> E enumOf(Class<E> type, String name) { return name == null ? null : Enum.valueOf(type, name); }

    /** Null-safe OL_PVOrientation read: the Woonwijk data is "SOUTH"/"EASTWEST"; unknown/null -> null (the
     *  f_createHouses caller then falls back to avgc_data.p_defaultPVOrientation). Orientation only picks a PV
     *  profile pointer, and no house PV asset is created ("Huidige situatie" has no installed house PV), so
     *  this has zero electricity impact — it is kept only for object-graph metadata fidelity. */
    private static OL_PVOrientation pvOrientationN(ResultSet rs, String col) throws SQLException {
        String name = rs.getString(col);
        if (name == null) return null;
        for (OL_PVOrientation o : OL_PVOrientation.values()) if (o.name().equals(name)) return o;
        return null;
    }

    @Override public void close() { try { conn.close(); } catch (SQLException ignored) {} }
}
