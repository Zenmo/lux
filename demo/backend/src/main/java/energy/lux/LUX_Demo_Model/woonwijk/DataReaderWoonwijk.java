package energy.lux.LUX_Demo_Model.woonwijk;

import energy.lux.loader.DataReader;
import energy.lux.loader.datarecords.BuildingData;
import energy.lux.loader.datarecords.ChargingstationData;
import energy.lux.loader.utils.PBLUtil;
import energy.lux.engine.optionlists.OL_VehicleType;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class DataReaderWoonwijk extends DataReader {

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

    @Override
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
                        .uses_charging_sessions(false) // LUX_Demo_Woonwijk.alp:569 comments the column read out -> FALSE, whatever the db says
                        .number_of_sockets(integ(rs, "NUMBER_OF_SOCKETS"))
                        .power_per_socket_kw(dblN(rs, "POWER_PER_SOCKET_KW"))
                        .initially_active(rs.getBoolean("INITIALLY_ACTIVE"))
                        .latitude(rs.getDouble("LATITUDE"))
                        .longitude(rs.getDouble("LONGITUDE"))
                        .build());
            }
        }
    }
}
