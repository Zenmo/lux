package energy.lux.LUX_Demo_Model.businesspark;

import energy.lux.loader.DataReader;
import energy.lux.loader.ProjectSettings;
import energy.lux.loader.RowReader;
import energy.lux.loader.datarecords.BuildingData;
import energy.lux.loader.utils.PBLUtil;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class DataReaderBusinesspark extends DataReader {
    @Override
    protected void setBuilding_data(Path dataDir, ProjectSettings project) throws IOException {
        try (RowReader r = openRowFile(dataDir, BUILDINGS_DATA_FILE_NAME_PREFIX + project.project_name())) {
            while (r.next()) {
                String purpose    = r.getString("purpose");
                String buildingId = stripPanduid(r.getString("building_id"));
                Double polygon_area_m2 = r.getDouble("polygon_area_m2");
                BuildingData b = BuildingData.builder()
                        .address_id(r.getString("address_id"))
                        .building_id(buildingId)
                        .streetname(r.getString("streetname"))
                        .house_number(r.getIntN("house_number"))
                        .house_letter(r.getString("house_letter"))
                        .house_addition(r.getString("house_addition"))
                        .postalcode(r.getString("postalcode"))
                        .city(r.getString("city"))
                        .build_year(r.getIntN("build_year"))
                        .status(r.getString("status"))
                        .purpose(purpose)
                        .address_floor_surface_m2(r.getDoubleN("address_floor_surface_m2"))
                        .polygon_area_m2(r.getDoubleN("polygon_area_m2"))
                        .annotation(r.getString("annotation"))
                        .extra_info(r.getString("extra_info"))
                        //.electricity_consumption_kwhpa(r.getDoubleN("electricity_consumption_kwhpa"))
                        //.gas_consumption_m3pa(r.getDoubleN("gas_consumption_m3pa"))
                        //.pv_orientation(pvOrientationN(r.getString("pv_orientation")))
                        //.energy_label(PBLUtil.getEnergyLabelOption(r.getString("energy_label")))
                        //.has_private_parking(r.getBooleanN("private_parking"))
                        .gridnode_id(r.getString("gridnode_id"))
                        .latitude(r.getDoubleN("latitude"))
                        .longitude(r.getDoubleN("longitude"))
                        .polygon(r.getString("polygon"))
                        //.heating_type(PBLUtil.getHeatingTypeOptionFromPBLData(r.getString("heating_type")))
                        //.use_pbl_data(false)
                        //.cooking_type(PBLUtil.getPBLCookingTypeOptionFromPBLData(r.getString("cooking_type")))
                        //.insulation_label(PBLUtil.getInsulationLabelOption(r.getString("insulation_label")))
                        .build();
                if (purpose != null && !purpose.contains("woonfunctie") && polygon_area_m2 > 150) {
                    c_companyBuilding_data.add(b);
                }
                else {
                    c_remainingBuilding_data.add(b);
                }
            }
        }
    }
}
