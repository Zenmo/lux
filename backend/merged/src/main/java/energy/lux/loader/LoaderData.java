package energy.lux.loader;

import energy.lux.model.*;
import energy.lux.model.*;

import java.util.List;

/**
 * PHASE 2 headless-loader DTOs — faithful ports of the AnyLogic loader's Lombok {@code *_data} value
 * classes (zero_Interface-Loader/_alp/Classes/Class.*_data.java). Those used
 * {@code @lombok.Value @lombok.Builder @lombok.experimental.Accessors(fluent=true)}; Java records are an
 * exact drop-in — immutable, and record accessors are already fluent ({@code gridnode_id()},
 * {@code capacity_kw()}), so no Lombok dependency is needed. Field NAMES, TYPES and ORDER mirror the
 * source DTOs verbatim (Double/Integer = nullable columns; double/int/boolean = non-null). Column→field
 * mapping and which fields the DB actually populates live in {@link ZeroDatabase}.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
final class LoaderData {
    private LoaderData() {}
}

/** Class.GridNode_data.java. subscope/service_area_polygon/profile_data_kWh are declared but NOT loaded from db.script. */
record GridNode_data(
        String gridnode_id, String fid, boolean status, OL_GridNodeType type, String description,
        double latitude, double longitude, String parent_node_id, boolean is_capacity_available,
        double capacity_kw, String subscope, String service_area_polygon, double[] profile_data_kWh) {}

/** Class.Windfarm_data.java. */
record Windfarm_data(
        String gc_id, String gc_name, String owner_id, String streetname, Integer house_number,
        String house_letter, String house_addition, String postalcode, String city, String gridnode_id,
        boolean initially_active, boolean isSliderGC, double capacity_electric_kw, double connection_capacity_kw,
        Double contracted_delivery_capacity_kw, Double contracted_feed_in_capacity_kw,
        double latitude, double longitude, String polygon) {}

/** Class.Solarfarm_data.java. orientation/isSliderGC declared but NOT loaded (null/false). */
record Solarfarm_data(
        String gc_id, String gc_name, String owner_id, String streetname, Integer house_number,
        String house_letter, String house_addition, String postalcode, String city, String gridnode_id,
        boolean initially_active, OL_PVOrientation orientation, boolean isSliderGC,
        double capacity_electric_kw, double connection_capacity_kw,
        Double contracted_delivery_capacity_kw, Double contracted_feed_in_capacity_kw,
        double latitude, double longitude, String polygon) {}

/** Class.Battery_data.java. isSliderGC declared but NOT loaded. */
record Battery_data(
        String gc_id, String gc_name, String owner_id, String streetname, Integer house_number,
        String house_letter, String house_addition, String postalcode, String city, String gridnode_id,
        boolean initially_active, boolean isSliderGC, double storage_capacity_kwh, double capacity_electric_kw,
        double connection_capacity_kw, Double contracted_delivery_capacity_kw, Double contracted_feed_in_capacity_kw,
        OL_BatteryOperationMode operation_mode, double latitude, double longitude, String polygon) {}

/** Class.Electrolyser_data.java. detailedElectrolyserModel declared but NOT loaded (false). */
record Electrolyser_data(
        String gc_id, String gc_name, String owner_id, String streetname, Integer house_number,
        String house_letter, String house_addition, String postalcode, String city, String gridnode_id,
        boolean initially_active, double capacity_electric_kw, double connection_capacity_kw,
        Double contracted_delivery_capacity_kw, Double contracted_feed_in_capacity_kw,
        OL_ElectrolyserOperationMode default_operation_mode, double conversion_efficiency,
        boolean detailedElectrolyserModel, Double min_production_ratio, Double idle_consumption_power_ratio,
        Double start_up_time_shutdown_h, Double start_up_time_standby_h, Double start_up_time_idle_h,
        Double load_change_time_h, double latitude, double longitude, String polygon) {}

/** Class.Chargingstation_data.java. DB column IS_CHARGING_CENTRE is present but NOT mapped by the loader. */
record Chargingstation_data(
        String gc_id, String gc_name, String owner_id, String streetname, Integer house_number,
        String house_letter, String house_addition, String postalcode, String city, String gridnode_id,
        Double connection_capacity_kw, OL_VehicleType vehicle_type, boolean uses_charging_sessions,
        Integer number_of_sockets, Double power_per_socket_kw, boolean initially_active,
        double latitude, double longitude, String polygon) {}

/** Class.Building_data.java. Only a subset is loaded from BUILDINGS; gc_id/energy_label/PBL/heating fields are null. */
record Building_data(
        String address_id, String building_id, String streetname, Integer house_number, String house_letter,
        String house_addition, String postalcode, String city, Integer build_year, String status, String purpose,
        Double address_floor_surface_m2, Double polygon_area_m2, String gc_id, String annotation, String extra_info,
        Double contracted_capacity_kw, Double electricity_consumption_kwhpa, Double gas_consumption_m3pa,
        Double pv_installed_kwp, Double pv_potential_kwp, OL_PVOrientation pv_orientation,
        OL_GridConnectionEnergyLabel energy_label, Boolean has_private_parking, String gridnode_id,
        Double latitude, Double longitude, String polygon,
        OL_GridConnectionHeatingType heating_type, String heatnode_id,
        boolean use_pbl_data, OL_PBL_DwellingType dwelling_type, OL_PBL_OwnershipType ownership_type,
        OL_HouseholdCookingMethod cooking_type, OL_GridConnectionInsulationLabel insulation_label,
        Double local_factor, Double regional_climate_correction_factor) {}

/** Class.Neighbourhood_data.java. Energy-total columns are declared but NOT loaded by the Demo override. */
record Neighbourhood_data(
        String neighbourhoodcode, String neighbourhoodname, String districtcode, OL_GISObjectType neighbourhoodtype,
        double latitude, double longitude, String polygon,
        Double avg_house_elec_delivery_kwh_p_yr, Double avg_house_gas_delivery_m3_p_yr, Double avg_number_of_cars_per_house,
        Double total_comp_elec_delivery_kwh_p_yr, Double total_comp_gas_delivery_m3_p_yr,
        Integer total_nr_comp_cars, Integer total_nr_comp_vans, Integer total_nr_comp_trucks) {}

/** Class.Cable_data.java. */
record Cable_data(
        String fid, OL_GISObjectType type, boolean status, Double nominal_voltage_v, String label,
        String description, double latitude, double longitude, String line) {}

/** Class.ChargerProfile_data.java — one per CS column; valuesList = non-null cells top-to-bottom. */
record ChargerProfile_data(String chargerProfileID, List<String> valuesList) {}

/**
 * Class.DefaultProfiles_data.java — the model-wide reference profiles as parallel HOURLY column lists
 * (8760 rows). arguments_hr is the time axis. These get upsampled to 0.25h by {@link ProfileUpsampler}.
 */
record DefaultProfiles_data(
        List<Double> arguments_hr,
        List<Double> ambientTemperatureProfile_degC,
        List<Double> PVProductionProfile35DegSouth_fr,
        List<Double> PVProductionProfile15DegEastWest_fr,
        List<Double> windProductionProfile_fr,
        List<Double> epexProfile_eurpMWh,
        List<Double> CO2EmissionFactorElectricityImport_kgpkWh,
        List<Double> defaultHouseElectricityDemandProfile_fr,
        List<Double> defaultHouseHotWaterDemandProfile_fr,
        List<Double> defaultHouseCookingDemandProfile_fr,
        List<Double> defaultOfficeElectricityDemandProfile_fr,
        List<Double> defaultBuildingHeatDemandProfile_fr) {}
