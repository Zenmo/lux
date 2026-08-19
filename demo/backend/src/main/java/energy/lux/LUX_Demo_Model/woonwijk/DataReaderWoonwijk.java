package energy.lux.LUX_Demo_Model.woonwijk;

import energy.lux.engine.optionlists.OL_ProfileUnits;
import energy.lux.loader.ColumnReader;
import energy.lux.loader.DataReader;
import energy.lux.loader.ProjectSettings;
import energy.lux.loader.RowReader;
import energy.lux.loader.datarecords.BuildingData;
import energy.lux.loader.datarecords.ChargingstationData;
import energy.lux.loader.datarecords.CustomProfileData;
import energy.lux.loader.datarecords.DefaultProfilesData;
import energy.lux.loader.utils.PBLUtil;
import energy.lux.engine.optionlists.OL_VehicleType;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class DataReaderWoonwijk extends DataReader {
    /*
    @Override
    protected void setBuilding_data() throws SQLException {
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
                        .electricity_consumption_kwhpa(dblN(rs, "ELECTRICITY_CONSUMPTION_KWHPA"))
                        .gas_consumption_m3pa(dblN(rs, "GAS_CONSUMPTION_M3PA"))
                        .pv_orientation(pvOrientationN(rs, "PV_ORIENTATION"))
                        .energy_label(PBLUtil.getEnergyLabelOption(str(rs, "ENERGY_LABEL")))
                        .has_private_parking(boolN(rs, "PRIVATE_PARKING"))
                        .gridnode_id(str(rs, "GRIDNODE_ID"))
                        .latitude(dblN(rs, "LATITUDE"))
                        .longitude(dblN(rs, "LONGITUDE"))
                        .polygon(str(rs, "POLYGON"))
                        .heating_type(PBLUtil.getHeatingTypeOptionFromPBLData(str(rs, "HEATING_TYPE")))
                        .use_pbl_data(false)
                        .cooking_type(PBLUtil.getPBLCookingTypeOptionFromPBLData(str(rs, "COOKING_TYPE")))
                        .insulation_label(PBLUtil.getInsulationLabelOption(str(rs, "INSULATION_LABEL")))
                        .build();
                if (purpose != null && !purpose.contains("woonfunctie")) c_companyBuilding_data.add(b);
                else if (purpose != null && purpose.contains("woonfunctie")) c_houseBuilding_data.add(b);
                else c_remainingBuilding_data.add(b);
            }
        }
    }
    */

    @Override
    protected void setChargingstation_data(Path dataDir, ProjectSettings project) throws IOException {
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
                        .uses_charging_sessions(false) // LUX_Demo_Woonwijk.alp:569 comments the column read out -> FALSE, whatever the db says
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

    @Override
    protected void setCustomProfiles_data(Path dataDir, ProjectSettings project) throws IOException {
        try (ColumnReader r = openColumnFile(dataDir, "CustomProfiles_Demo_Woonwijk", "custom_profiles")) {
            c_customProfiles_data.add(CustomProfileData.builder()
                    .customProfileID("school")
                    .argumentsList(r.readQuarterHourlyYearColumn("t_h"))
                    .valuesList(r.readQuarterHourlyYearColumn("school"))
                    .profileUnits(OL_ProfileUnits.KWHPQUARTERHOUR)
                    .build());
        }
    }
}
