package energy.lux.Loader;

import energy.lux.Loader.DataRecords.Battery_data;
import energy.lux.Loader.DataRecords.Building_data;
import energy.lux.Loader.DataRecords.Cable_data;
import energy.lux.Loader.DataRecords.ChargerProfile_data;
import energy.lux.Loader.DataRecords.Chargingstation_data;
import energy.lux.Loader.DataRecords.DefaultProfiles_data;
import energy.lux.Loader.DataRecords.Electrolyser_data;
import energy.lux.Loader.DataRecords.GridNode_data;
import energy.lux.Loader.DataRecords.Neighbourhood_data;
import energy.lux.Loader.DataRecords.Solarfarm_data;
import energy.lux.Loader.DataRecords.Windfarm_data;

import energy.lux.Engine.EnergyAssets.*;
import energy.lux.Engine.OptionLists.*;

import energy.lux.Engine.*;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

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
final class ZeroDatabase implements AutoCloseable {

    static { try { Class.forName("org.hsqldb.jdbc.JDBCDriver"); } catch (ClassNotFoundException e) { throw new RuntimeException(e); } }

    private final Connection conn;
    private final ProjectConfig project;

    // ---- the c_*_data collections, in creation order ----
    DefaultProfiles_data defaultProfiles_data;
    final List<ChargerProfile_data> c_chargerProfiles_data = new ArrayList<>();
    final List<GridNode_data> c_gridNode_data = new ArrayList<>();
    final List<Building_data> c_companyBuilding_data = new ArrayList<>();
    final List<Building_data> c_houseBuilding_data = new ArrayList<>();     // BUSINESSPARK f_setBuilding_data never fills this (2-way split -> houses stay empty; Woonwijk fills it)
    final List<Building_data> c_remainingBuilding_data = new ArrayList<>();
    // P3 (ZORM survey) pools (Zero_Loader.Variables). f_getSurveyGCBuildingData moves matched buildings out of
    // c_companyBuilding_data into c_surveyCompanyBuilding_data; the BAG/Vallum-created packages go to
    // c_vallumBuilding_data. Empty/no-op unless a survey fixture is present.
    final List<Building_data> c_surveyCompanyBuilding_data = new ArrayList<>();
    final List<Building_data> c_vallumBuilding_data = new ArrayList<>();
    // map_buildingData_Vallum (Zero_Loader.Variables): BAG panden keyed by pand-id, normally populated by
    // com.zenmo.vallum.PandKt.fetchBagPanden(surveys). Headless has NO live BAG API (rules: no external calls),
    // so this stays null -> the f_getSurveyGCBuildingData BAG branch is dormant. Typed faithfully.
    java.util.Map<String, com.zenmo.bag.Pand> map_buildingData_Vallum;
    final List<Solarfarm_data> c_solarfarm_data = new ArrayList<>();
    final List<Windfarm_data> c_windfarm_data = new ArrayList<>();
    final List<Electrolyser_data> c_electrolyser_data = new ArrayList<>();
    final List<Battery_data> c_battery_data = new ArrayList<>();
    final List<Chargingstation_data> c_chargingstation_data = new ArrayList<>();
    final List<Neighbourhood_data> c_neighbourhood_data = new ArrayList<>();
    final List<Cable_data> c_cable_data = new ArrayList<>();

    ZeroDatabase(String dbBasePath, ProjectConfig project) {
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

    // f_setCustomProfiles_data output (LUX_Demo_Woonwijk.alp:801-811): the school's measured quarter-hourly
    // demand profile — arguments T_H + values kWh-per-quarter (35 040 rows). Null when the table is absent.
    List<Double> customProfileArguments_h;
    List<Double> customProfileSchool_kWh;

    /** f_setCustomProfiles_data (LUX_Demo_Woonwijk.alp:801-811): CUSTOM_PROFILES(T_H, SCHOOL) verbatim. */
    private void setCustomProfiles_data() throws SQLException {
        List<Double> tH = new ArrayList<>(), school = new ArrayList<>();
        try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery("SELECT T_H, SCHOOL FROM CUSTOM_PROFILES")) {
            while (rs.next()) {
                tH.add(rs.getDouble(1));
                school.add(rs.getDouble(2));
            }
        }
        customProfileArguments_h = tH;
        customProfileSchool_kWh = school;
    }

    /** PROFILES: parallel column lists (hourly, 8760 rows) -> DefaultProfiles_data (alp:636-671). */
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
        defaultProfiles_data = new DefaultProfiles_data(tH, amb, pvS, pvEW, wind, epex, co2,
                houseE, houseHW, houseCook, officeE, buildingH);
    }

    /** CHARGERPROFILES loaded COLUMN-WISE: one ChargerProfile_data per column CS1..CS79 (alp:715-725). */
    private void setChargerProfiles_data() throws SQLException {
        for (int i = 1; i < 80; i++) {                          // i<80 => CS1..CS79 (79 columns)
            String col = "CS" + i;
            List<String> values = new ArrayList<>();
            try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery("SELECT " + col + " FROM CHARGERPROFILES")) {
                while (rs.next()) { String v = rs.getString(1); if (v != null) values.add(v); }  // removeIf(null)
            }
            c_chargerProfiles_data.add(new ChargerProfile_data("ChargerProfile: " + col, values));
        }
    }

    // ---------------------------------------------------------------- topology + assets

    /** GRIDNODES: only STATUS=TRUE rows, in PK order (alp:278 selectFrom(gridnodes).where(gridnodes.status)). */
    private void setGridNode_data() throws SQLException {
        try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery("SELECT * FROM GRIDNODES WHERE STATUS=TRUE")) {
            while (rs.next()) {
                c_gridNode_data.add(new GridNode_data(
                        str(rs, "GRIDNODE_ID"), str(rs, "FID"), rs.getBoolean("STATUS"),
                        enumOf(OL_GridNodeType.class, str(rs, "TYPE")), str(rs, "DESCRIPTION"),
                        rs.getDouble("LATITUDE"), rs.getDouble("LONGITUDE"), str(rs, "PARENT_NODE_ID"),
                        rs.getBoolean("IS_CAPACITY_AVAILABLE"), rs.getDouble("CAPACITY_KW"),
                        null, null, null));                     // subscope, service_area_polygon, profile_data_kWh not loaded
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
                Building_data b = new Building_data(
                        str(rs, "ADDRESS_ID"), buildingId, str(rs, "STREETNAME"), integ(rs, "HOUSE_NUMBER"),
                        str(rs, "HOUSE_LETTER"), str(rs, "HOUSE_ADDITION"), str(rs, "POSTALCODE"), str(rs, "CITY"),
                        integ(rs, "BUILD_YEAR"), str(rs, "STATUS"), purpose,
                        dblN(rs, "ADDRESS_FLOOR_SURFACE_M2"), area, null /*gc_id*/, str(rs, "ANNOTATION"), str(rs, "EXTRA_INFO"),
                        null, null, null, null, null, null /*contracted/consumption/pv/orientation*/,
                        null /*energy_label*/, null /*has_private_parking*/, str(rs, "GRIDNODE_ID"),
                        dblN(rs, "LATITUDE"), dblN(rs, "LONGITUDE"), str(rs, "POLYGON"),
                        null, null, false, null, null, null, null, null, null /*heating/PBL fields not loaded*/);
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
                Building_data b = new Building_data(
                        str(rs, "ADDRESS_ID"), buildingId, str(rs, "STREETNAME"), integ(rs, "HOUSE_NUMBER"),
                        str(rs, "HOUSE_LETTER"), str(rs, "HOUSE_ADDITION"), str(rs, "POSTALCODE"), str(rs, "CITY"),
                        integ(rs, "BUILD_YEAR"), str(rs, "STATUS"), purpose,
                        dblN(rs, "ADDRESS_FLOOR_SURFACE_M2"), dblN(rs, "POLYGON_AREA_M2"), null /*gc_id*/,
                        str(rs, "ANNOTATION"), str(rs, "EXTRA_INFO"),
                        null /*contracted_capacity_kw: builder comments it out*/,
                        dblN(rs, "ELECTRICITY_CONSUMPTION_KWHPA"), dblN(rs, "GAS_CONSUMPTION_M3PA"),
                        null /*pv_installed_kwp: builder comments it out*/,
                        null /*pv_potential_kwp: builder comments it out*/,
                        pvOrientationN(rs, "PV_ORIENTATION"),
                        J_PBLUtil.getEnergyLabelOption(str(rs, "ENERGY_LABEL")),   // heat (Phase 2b): "A"->A, "x"/""/null->UNKNOWN
                        boolN(rs, "PRIVATE_PARKING"), str(rs, "GRIDNODE_ID"),
                        dblN(rs, "LATITUDE"), dblN(rs, "LONGITUDE"), str(rs, "POLYGON"),
                        J_PBLUtil.getHeatingTypeOptionFromPBLData(str(rs, "HEATING_TYPE")),  // "HR"->GAS_BURNER (all Woonwijk houses)
                        null /*heatnode_id*/, false /*use_pbl_data: hardcoded false*/,
                        null /*dwelling_type: PBL-only, use_pbl_data=false*/, null /*ownership_type: PBL-only*/,
                        J_PBLUtil.getPBLCookingTypeOptionFromPBLData(str(rs, "COOKING_TYPE")),  // "GAS"->GAS (all Woonwijk houses)
                        J_PBLUtil.getInsulationLabelOption(str(rs, "INSULATION_LABEL")),  // "A"->A, ""/null->UNKNOWN (307/705)
                        null /*local_factor: PBL-only*/, null /*regional_climate_correction_factor: PBL-only*/);
                if (purpose != null && !purpose.contains("woonfunctie")) c_companyBuilding_data.add(b);
                else if (purpose != null && purpose.contains("woonfunctie")) c_houseBuilding_data.add(b);
                else c_remainingBuilding_data.add(b);
            }
        }
    }

    private void setSolarfarm_data() throws SQLException {
        try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery("SELECT * FROM SOLARFARMS")) {
            while (rs.next()) {
                c_solarfarm_data.add(new Solarfarm_data(
                        str(rs, "GC_ID"), str(rs, "GC_NAME"), str(rs, "OWNER_ID"), str(rs, "STREETNAME"), integ(rs, "HOUSE_NUMBER"),
                        str(rs, "HOUSE_LETTER"), str(rs, "HOUSE_ADDITION"), str(rs, "POSTALCODE"), str(rs, "CITY"), str(rs, "GRIDNODE_ID"),
                        rs.getBoolean("INITIALLY_ACTIVE"), null /*orientation not loaded*/, false /*isSliderGC not loaded*/,
                        rs.getDouble("CAPACITY_ELECTRIC_KW"), rs.getDouble("CONNECTION_CAPACITY_KW"),
                        dblN(rs, "CONTRACTED_DELIVERY_CAPACITY_KW"), dblN(rs, "CONTRACTED_FEED_IN_CAPACITY_KW"),
                        rs.getDouble("LATITUDE"), rs.getDouble("LONGITUDE"), str(rs, "POLYGON")));
            }
        }
    }

    private void setWindfarm_data() throws SQLException {
        try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery("SELECT * FROM WINDFARMS")) {
            while (rs.next()) {
                c_windfarm_data.add(new Windfarm_data(
                        str(rs, "GC_ID"), str(rs, "GC_NAME"), str(rs, "OWNER_ID"), str(rs, "STREETNAME"), integ(rs, "HOUSE_NUMBER"),
                        str(rs, "HOUSE_LETTER"), str(rs, "HOUSE_ADDITION"), str(rs, "POSTALCODE"), str(rs, "CITY"), str(rs, "GRIDNODE_ID"),
                        rs.getBoolean("INITIALLY_ACTIVE"), false /*isSliderGC not loaded*/,
                        rs.getDouble("CAPACITY_ELECTRIC_KW"), rs.getDouble("CONNECTION_CAPACITY_KW"),
                        dblN(rs, "CONTRACTED_DELIVERY_CAPACITY_KW"), dblN(rs, "CONTRACTED_FEED_IN_CAPACITY_KW"),
                        rs.getDouble("LATITUDE"), rs.getDouble("LONGITUDE"), str(rs, "POLYGON")));
            }
        }
    }

    private void setElectrolyser_data() throws SQLException {
        try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery("SELECT * FROM ELECTROLYSERS")) {
            while (rs.next()) {
                c_electrolyser_data.add(new Electrolyser_data(
                        str(rs, "GC_ID"), str(rs, "GC_NAME"), str(rs, "OWNER_ID"), str(rs, "STREETNAME"), integ(rs, "HOUSE_NUMBER"),
                        str(rs, "HOUSE_LETTER"), str(rs, "HOUSE_ADDITION"), str(rs, "POSTALCODE"), str(rs, "CITY"), str(rs, "GRIDNODE_ID"),
                        rs.getBoolean("INITIALLY_ACTIVE"), rs.getDouble("CAPACITY_ELECTRIC_KW"), rs.getDouble("CONNECTION_CAPACITY_KW"),
                        dblN(rs, "CONTRACTED_DELIVERY_CAPACITY_KW"), dblN(rs, "CONTRACTED_FEED_IN_CAPACITY_KW"),
                        enumOf(OL_ElectrolyserOperationMode.class, str(rs, "DEFAULT_OPERATION_MODE")), rs.getDouble("CONVERSION_EFFICIENCY"),
                        false /*detailedElectrolyserModel not loaded*/, dblN(rs, "MIN_PRODUCTION_RATIO"), dblN(rs, "IDLE_CONSUMPTION_POWER_RATIO"),
                        dblN(rs, "START_UP_TIME_SHUTDOWN_H"), dblN(rs, "START_UP_TIME_STANDBY_H"), dblN(rs, "START_UP_TIME_IDLE_H"),
                        dblN(rs, "LOAD_CHANGE_TIME_H"), rs.getDouble("LATITUDE"), rs.getDouble("LONGITUDE"), str(rs, "POLYGON")));
            }
        }
    }

    private void setBattery_data() throws SQLException {
        try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery("SELECT * FROM BATTERIES")) {
            while (rs.next()) {
                c_battery_data.add(new Battery_data(
                        str(rs, "GC_ID"), str(rs, "GC_NAME"), str(rs, "OWNER_ID"), str(rs, "STREETNAME"), integ(rs, "HOUSE_NUMBER"),
                        str(rs, "HOUSE_LETTER"), str(rs, "HOUSE_ADDITION"), str(rs, "POSTALCODE"), str(rs, "CITY"), str(rs, "GRIDNODE_ID"),
                        rs.getBoolean("INITIALLY_ACTIVE"), false /*isSliderGC not loaded*/, rs.getDouble("STORAGE_CAPACITY_KWH"),
                        rs.getDouble("CAPACITY_ELECTRIC_KW"), rs.getDouble("CONNECTION_CAPACITY_KW"),
                        dblN(rs, "CONTRACTED_DELIVERY_CAPACITY_KW"), dblN(rs, "CONTRACTED_FEED_IN_CAPACITY_KW"),
                        enumOf(OL_BatteryOperationMode.class, str(rs, "OPERATION_MODE")),
                        rs.getDouble("LATITUDE"), rs.getDouble("LONGITUDE"), str(rs, "POLYGON")));
            }
        }
    }

    private void setChargingstation_data() throws SQLException {
        try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery("SELECT * FROM CHARGINGSTATIONS")) {
            while (rs.next()) {
                c_chargingstation_data.add(new Chargingstation_data(
                        str(rs, "GC_ID"), str(rs, "GC_NAME"), str(rs, "OWNER_ID"), str(rs, "STREETNAME"), integ(rs, "HOUSE_NUMBER"),
                        str(rs, "HOUSE_LETTER"), str(rs, "HOUSE_ADDITION"), str(rs, "POSTALCODE"), str(rs, "CITY"), str(rs, "GRIDNODE_ID"),
                        dblN(rs, "CONNECTION_CAPACITY_KW"), enumOf(OL_VehicleType.class, str(rs, "VEHICLE_TYPE")),
                        // WOONWIJK BUG-COMPAT: the demo's builder never reads this column — LUX_Demo_Woonwijk.alp:569
                        // comments .uses_charging_sessions(...) out, and Chargingstation_data is a bare boolean in a
                        // @lombok.Builder class (Class.Chargingstation_data.java:22, no @Builder.Default) -> FALSE,
                        // even though the db says TRUE for all 20 rows. FALSE routes f_createChargingStations into the
                        // default-EV branch (numberOfSockets x p_defaultNrOfVehiclesPerChargerSocket = 4 EVs per
                        // charger) — exactly what the RESIDENTIAL_Huidige golden shows (G1..G8 nAssets=4, ~54.6
                        // MWh/yr). BUSINESSPARK's .alp DOES read the column (LUX_Demo_Bedrijventerrein.alp:549).
                        project.residential() ? false : rs.getBoolean("USES_CHARGING_SESSIONS"),
                        integ(rs, "NUMBER_OF_SOCKETS"), dblN(rs, "POWER_PER_SOCKET_KW"),
                        rs.getBoolean("INITIALLY_ACTIVE"), rs.getDouble("LATITUDE"), rs.getDouble("LONGITUDE"), str(rs, "POLYGON")));
            }
        }
    }

    private void setNeighbourhood_data() throws SQLException {
        try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery("SELECT * FROM NEIGHBOURHOODS")) {
            while (rs.next()) {
                c_neighbourhood_data.add(new Neighbourhood_data(
                        str(rs, "NEIGHBOURHOODCODE"), str(rs, "NEIGHBOURHOODNAME"), str(rs, "DISTRICTCODE"),
                        enumOf(OL_GISObjectType.class, str(rs, "NEIGHBOURHOODTYPE")),
                        rs.getDouble("LATITUDE"), rs.getDouble("LONGITUDE"), str(rs, "POLYGON"),
                        null, null, null, null, null, null, null, null));  // energy totals not loaded by the demo override
            }
        }
    }

    private void setCable_data() throws SQLException {
        try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery("SELECT * FROM CABLES")) {
            while (rs.next()) {
                c_cable_data.add(new Cable_data(
                        str(rs, "FID"), enumOf(OL_GISObjectType.class, str(rs, "TYPE")), rs.getBoolean("STATUS"),
                        dblN(rs, "NOMINAL_VOLTAGE_V"), str(rs, "LABEL"), str(rs, "DESCRIPTION"),
                        0, 0, str(rs, "LINE")));  // lat/lon not loaded by the demo override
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
