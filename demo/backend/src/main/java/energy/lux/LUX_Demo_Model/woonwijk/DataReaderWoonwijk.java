package energy.lux.LUX_Demo_Model.woonwijk;

import energy.lux.engine.optionlists.OL_ProfileUnits;
import energy.lux.loader.datareader.ColumnReader;
import energy.lux.loader.datareader.DataReader;
import energy.lux.loader.ProjectSettings;
import energy.lux.loader.datareader.RowReader;
import energy.lux.loader.datarecords.BuildingData;
import energy.lux.loader.datarecords.ChargingstationData;
import energy.lux.loader.datarecords.CustomProfileData;
import energy.lux.loader.datarecords.DefaultProfilesData;
import energy.lux.engine.optionlists.OL_VehicleType;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class DataReaderWoonwijk extends DataReader {

    //Only the PBL flag and the PV potential differ from the default building record; everything else comes from DataReader
    @Override
    protected BuildingData f_buildingRecordBuilder(RowReader r) {
        return super.f_buildingRecordBuilder(r).toBuilder()
                .use_pbl_data(false) // OVERRIDE
                .pv_potential_kwp(null) // OVERRIDE: the sheet says 0 for every house, which would suppress the roof-surface PV-potential backfill
                //.electricity_consumption_kwhpa(f_buildingVaryElectricityConsumption(r.getString("address_id"), r.getDoubleN("electricity_consumption_kwhpa")))
                .build();
    }

    private Double f_buildingVaryElectricityConsumption(String address_id, Double yearlyElectricityConsumption_kWh){
        String addressID = address_id != null ? address_id.replace("addressuid.","") : null;
        Double adjustedYearlyElectricityConsumption_kWh = yearlyElectricityConsumption_kWh;

        if (yearlyElectricityConsumption_kWh != null && addressID != null) {
            int hash = addressID.hashCode();
            // Deterministic variation between -500.0 and +500.0 kWh/pa based on the building ID
            double kWhVariation = (Math.abs(hash) % 1501) - 750.0;
            adjustedYearlyElectricityConsumption_kWh = yearlyElectricityConsumption_kWh + kWhVariation;
            
            // Prevent electricity from becoming negative
            if (adjustedYearlyElectricityConsumption_kWh < 0) adjustedYearlyElectricityConsumption_kWh = yearlyElectricityConsumption_kWh;
        }

        return adjustedYearlyElectricityConsumption_kWh;
    }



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
