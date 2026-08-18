package energy.lux.loader;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import com.anylogic.engine.TextFile;
import energy.lux.engine.optionlists.*;
import energy.lux.loader.datarecords.*;
import energy.lux.loader.optionlists.OL_UserNBHAccessType;
import energy.lux.loader.utils.PBLUtil;


public class DataReader implements AutoCloseable {

    static { try { Class.forName("org.hsqldb.jdbc.JDBCDriver"); } catch (ClassNotFoundException e) { throw new RuntimeException(e); } }

    protected Connection conn;

    //The data collections
    public DefaultProfilesData defaultProfiles_data;
    public final List<ChargerProfileData> c_chargerProfiles_data = new ArrayList<>();
    public final List<NeighbourhoodData> c_neighbourhood_data = new ArrayList<>();
    public final List<GridNodeData> c_gridNode_data = new ArrayList<>();
    public final List<BuildingData> c_companyBuilding_data = new ArrayList<>();
    public final List<BuildingData> c_houseBuilding_data = new ArrayList<>();
    public final List<BuildingData> c_remainingBuilding_data = new ArrayList<>();
    public final List<BuildingData> c_surveyCompanyBuilding_data = new ArrayList<>();
    public final List<BuildingData> c_vallumBuilding_data = new ArrayList<>();
    public java.util.Map<String, com.zenmo.bag.Pand> map_buildingData_Vallum;
    public final List<SolarfarmData> c_solarfarm_data = new ArrayList<>();
    public final List<WindfarmData> c_windfarm_data = new ArrayList<>();
    public final List<ElectrolyserData> c_electrolyser_data = new ArrayList<>();
    public final List<BatteryData> c_battery_data = new ArrayList<>();
    public final List<ChargingstationData> c_chargingstation_data = new ArrayList<>();
    public final List<CableData> c_cable_data = new ArrayList<>();
    public final List<CustomProfileData> c_customProfiles_data = new ArrayList<>();
    public final List<ParcelData> c_parcel_data = new ArrayList<>();
    public final List<ParkingSpaceData> c_parkingSpace_data = new ArrayList<>();

    public DataReader() {
    }

    //ProjectSettings als input moet er nog uitgeschreven worden!!!
    public void readDatabase(String dbBasePath, User user) {

        String url = "jdbc:hsqldb:file:" + dbBasePath.replace('\\', '/') + ";readonly=true;shutdown=false";
        try {
            this.conn = DriverManager.getConnection(url, "SA", "");
        } catch (SQLException e) {
            throw new RuntimeException("Cannot open HSQLDB at " + dbBasePath, e);
        }
        try {
            setNeighbourhood_data(user); // Has to be first.
            setDefaultProfiles_data(dbBasePath);
            // f_setCustomProfiles_data (LUX_Demo_Woonwijk.alp:801-811) — Woonwijk-only Main-agent function.
            if (tableExists("CUSTOM_PROFILES")) setCustomProfiles_data();     // absent for Bedrijventerrein
            if (tableExists("CHARGERPROFILES")) setChargerProfiles_data();   // absent for Woonwijk
            setGridNode_data();
            setBuilding_data();
            if (tableExists("SOLARFARMS")) setSolarfarm_data();              // absent for Woonwijk
            setWindfarm_data();
            if (tableExists("ELECTROLYSERS")) setElectrolyser_data();        // absent for Woonwijk
            setBattery_data();
            setChargingstation_data();
            setCable_data();
        } catch (SQLException e) {
            throw new RuntimeException("f_readDatabase failed", e);
        }


        //Remove objects not in active NBH
        if(user.NBHAccessType != OL_UserNBHAccessType.FULL){
            f_removeObjectsNotInActiveNBH(user);
        }

    }

    /** True iff a base TABLE with this (upper-case) name exists in the PUBLIC schema. */
    protected boolean tableExists(String table) {
        try (ResultSet rs = conn.getMetaData().getTables(null, "PUBLIC", table, new String[]{"TABLE"})) {
            return rs.next();
        } catch (SQLException e) {
            return false;
        }
    }

    // ---------------------------------------------------------------- profiles
    protected void setCustomProfiles_data() throws SQLException {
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
    protected void setDefaultProfiles_data(String dbBasePath) throws SQLException {

        //Trips
        java.nio.file.Path dataGeneric = java.nio.file.Path.of(dbBasePath).getParent().getParent().resolve("data_Generic");
        TextFile truckTripsCSV = textFileIfPresent(dataGeneric.resolve("inputTruckTripPatterns.csv"));
        TextFile householdTripsCSV = textFileIfPresent(dataGeneric.resolve("AlbatrossProcessedVehicleTrips.csv"));
        TextFile cookingPatternCSV = textFileIfPresent(dataGeneric.resolve("inputECookerPatterns.csv"));

        //Profiles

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
                .truckTripsCSV(truckTripsCSV)
                .householdTripsCSV(householdTripsCSV)
                .cookingPatternCSV(cookingPatternCSV)
                .build();
    }
        /** Construct a TextFile from a data_Generic CSV if it exists on disk, else null (gate stays off gracefully). */
        protected static TextFile textFileIfPresent(java.nio.file.Path csv) {
            return java.nio.file.Files.exists(csv) ? new TextFile(csv.toString()) : null;
        }

    /** CHARGERPROFILES loaded COLUMN-WISE: one ChargerProfileData per column CS1..CS79 (alp:715-725). */
    protected void setChargerProfiles_data() throws SQLException {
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
    protected void setGridNode_data() throws SQLException {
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

    protected void setBuilding_data() throws SQLException {
        try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery("SELECT * FROM BUILDINGS")) {
            while (rs.next()) {
                String purpose = str(rs, "PURPOSE");
                BuildingData b = f_buildingRecord(rs, purpose);
                if (purpose == null) {
                    c_remainingBuilding_data.add(b);
                } else if (purpose.contains("woonfunctie")) {
                    c_houseBuilding_data.add(b);
                } else {
                    c_companyBuilding_data.add(b);
                }
            }
        }
    }

    protected BuildingData f_buildingRecord(ResultSet rs, String purpose) throws SQLException {
        String buildingId = str(rs, "BUILDING_ID");
        if (buildingId != null) buildingId = buildingId.replace("panduid.", "");
        return BuildingData.builder()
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
                .gridnode_id(str(rs, "GRIDNODE_ID"))
                .latitude(dblN(rs, "LATITUDE"))
                .longitude(dblN(rs, "LONGITUDE"))
                .polygon(str(rs, "POLYGON"))
                .use_pbl_data(false)
                .build();
    }

    protected void setSolarfarm_data() throws SQLException {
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

    protected void setWindfarm_data() throws SQLException {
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

    protected void setElectrolyser_data() throws SQLException {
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

    protected void setBattery_data() throws SQLException {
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

    protected void setChargingstation_data() throws SQLException {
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
                        .uses_charging_sessions(rs.getBoolean("USES_CHARGING_SESSIONS"))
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

    protected void setNeighbourhood_data(User user) throws SQLException {
        try (Statement s = conn.createStatement(); ResultSet rs = s.executeQuery("SELECT * FROM NEIGHBOURHOODS")) {
            while (rs.next()) {
                String NBHCode = str(rs, "NEIGHBOURHOODCODE");
                if(NBHIsActive(NBHCode, user)){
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
    }
        protected boolean NBHIsActive(String NBHCode, User user){
            if(user.NBHAccessType == OL_UserNBHAccessType.FULL){
                return true;
            }
            else if(user.NBHAccessType == OL_UserNBHAccessType.SPECIFIED && user.accessibleNBH.contains(NBHCode)){
                return true;
            }
            else{
                return false;
            }
        }

    protected void setCable_data() throws SQLException {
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

    protected static String str(ResultSet rs, String col) throws SQLException { return rs.getString(col); }
    protected static Double dblN(ResultSet rs, String col) throws SQLException { double v = rs.getDouble(col); return rs.wasNull() ? null : v; }
    protected static Integer integ(ResultSet rs, String col) throws SQLException { int v = rs.getInt(col); return rs.wasNull() ? null : v; }
    protected static Boolean boolN(ResultSet rs, String col) throws SQLException { boolean v = rs.getBoolean(col); return rs.wasNull() ? null : v; }
    protected static <E extends Enum<E>> E enumOf(Class<E> type, String name) { return name == null ? null : Enum.valueOf(type, name); }

    /** Null-safe OL_PVOrientation read: the Woonwijk data is "SOUTH"/"EASTWEST"; unknown/null -> null (the
     *  f_createHouses caller then falls back to avgc_data.p_defaultPVOrientation). Orientation only picks a PV
     *  profile pointer, and no house PV asset is created ("Huidige situatie" has no installed house PV), so
     *  this has zero electricity impact — it is kept only for object-graph metadata fidelity. */
    protected static OL_PVOrientation pvOrientationN(ResultSet rs, String col) throws SQLException {
        String name = rs.getString(col);
        if (name == null) return null;
        for (OL_PVOrientation o : OL_PVOrientation.values()) if (o.name().equals(name)) return o;
        return null;
    }

    @Override public void close() { try { conn.close(); } catch (SQLException ignored) {} }


    //NBH filtering
    protected void f_removeObjectsNotInActiveNBH(User user){
        //GridNodes
        for(GridNodeData dataGN : new ArrayList<GridNodeData>(c_gridNode_data)){
            if(!dataGN.gridnode_id().equals("T0") && !f_isLocatedInActiveNBH(dataGN.latitude(), dataGN.longitude(), user)){
                c_gridNode_data.remove(dataGN);
            }
        }

        //Buildings
        for(BuildingData dataCompanyBuilding : new ArrayList<BuildingData>(c_companyBuilding_data)){
            if(!f_isLocatedInActiveNBH(dataCompanyBuilding.latitude(), dataCompanyBuilding.longitude(), user)){
                c_companyBuilding_data.remove(dataCompanyBuilding);
            }
        }
        for(BuildingData dataCompanyBuilding : new ArrayList<BuildingData>(c_houseBuilding_data)){
            if(!f_isLocatedInActiveNBH(dataCompanyBuilding.latitude(), dataCompanyBuilding.longitude(), user)){
                c_houseBuilding_data.remove(dataCompanyBuilding);
            }
        }
        for(BuildingData dataCompanyBuilding : new ArrayList<BuildingData>(c_remainingBuilding_data)){
            if(!f_isLocatedInActiveNBH(dataCompanyBuilding.latitude(), dataCompanyBuilding.longitude(), user)){
                c_remainingBuilding_data.remove(dataCompanyBuilding);
            }
        }

        //EA GCs
        for(SolarfarmData dataSF : new ArrayList<SolarfarmData>(c_solarfarm_data)){
            if(!f_isLocatedInActiveNBH(dataSF.latitude(), dataSF.longitude(), user)){
                c_solarfarm_data.remove(dataSF);
            }
        }
        for(WindfarmData dataWF : new ArrayList<WindfarmData>(c_windfarm_data)){
            if(!f_isLocatedInActiveNBH(dataWF.latitude(), dataWF.longitude(), user)){
                c_windfarm_data.remove(dataWF);
            }
        }
        for(BatteryData dataBattery : new ArrayList<BatteryData>(c_battery_data)){
            if(!f_isLocatedInActiveNBH(dataBattery.latitude(), dataBattery.longitude(), user)){
                c_battery_data.remove(dataBattery);
            }
        }
        for(ChargingstationData dataCS : new ArrayList<ChargingstationData>(c_chargingstation_data)){
            if(!f_isLocatedInActiveNBH(dataCS.latitude(), dataCS.longitude(), user)){
                c_chargingstation_data.remove(dataCS);
            }
        }

        //Additional GIS Objects
        for(ParkingSpaceData dataParking : new ArrayList<ParkingSpaceData>(c_parkingSpace_data)){
            if(!f_isLocatedInActiveNBH(dataParking.latitude(), dataParking.longitude(), user)){
                c_parkingSpace_data.remove(dataParking);
            }
        }
        for(ParcelData dataParcel : new ArrayList<ParcelData>(c_parcel_data)){
            if(!f_isLocatedInActiveNBH(dataParcel.latitude(), dataParcel.longitude(), user)){
                c_parcel_data.remove(dataParcel);
            }
        }
        for(CableData dataCable : new ArrayList<CableData>(c_cable_data)){
            if(!f_isLocatedInActiveNBH(dataCable.latitude(), dataCable.longitude(), user)){
                c_cable_data.remove(dataCable);
            }
        }
    }

    public boolean f_isLocatedInActiveNBH(double lat, double lon, User user){
        if(user.NBHAccessType == OL_UserNBHAccessType.FULL){
            return true;
        }
        else{
            for(NeighbourhoodData activeNBH : c_neighbourhood_data){
                throw new RuntimeException("FIX FOR NEW GIS SETUP");
                /*
                if(activeNBH.polygon().contains(lat, lon)){
                    return true;
                }*/
            }
            return false;
        }
    }
}
