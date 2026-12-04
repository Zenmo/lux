package energy.lux.uiservices.scenarios.regionscenarioutil;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

@lombok.experimental.SuperBuilder(toBuilder = true)
@lombok.Value
@lombok.experimental.Accessors(fluent = true)
public class ETMScenarioData {

    private static final String ETM_API_URL = "https://engine.energytransitionmodel.com/api/v3/";
    private static final String MY_ETM_API_URL = "https://my.energytransitionmodel.com/api/v1/";
    private static final int CONNECT_TIMEOUT_MS = 5000;
    private static final int READ_TIMEOUT_MS = 15000;
    private static final DateTimeFormatter INFO_DATE_FORMAT = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String[] TYPES = {"apartments", "terraced_houses", "semi_detached_houses", "detached_houses"};
    private static final String[] PERIODS = {"before_1945", "1945_1964", "1965_1984", "1985_2004", "2005_present", "future"};
    static final int NT = TYPES.length, NP = PERIODS.length;
    static final int P2005 = 4, FUT = 5;
    private static final String[] ETM_PERIOD_KEYS = {"before_1945", "1945_1964", "1965_1984", "1985_2004", "2005_present", "new_residences"};
    private static final String[] ETM_SHARE_KEYS = {"apartments", "terraced", "semi_detached", "detached"};
    private static final double ETM_DEFAULT_HYBRID_COP_CUTOFF = 2.6;
    private static final double BUILDINGS_PRESENT_DEMAND_CALIBRATION_FR = 0.541;
    private static final List<String> PRESENT_DEMAND_NODES = List.of("industry_final_demand_for_chemical_fertilizers_electricity", "industry_final_demand_for_chemical_other_electricity", "industry_final_demand_for_other_food_electricity", "industry_final_demand_for_other_paper_electricity", "industry_final_demand_for_other_non_specified_electricity", "industry_useful_demand_for_chemical_fertilizers_useable_heat", "industry_useful_demand_for_chemical_other_useable_heat", "industry_useful_demand_for_other_food_useable_heat", "industry_useful_demand_for_other_paper_useable_heat", "industry_useful_demand_for_other_non_specified_useable_heat", "households_final_demand_for_space_heating_network_gas", "households_final_demand_for_hot_water_network_gas", "households_final_demand_for_cooking_network_gas", "households_final_demand_for_appliances_electricity", "households_final_demand_for_lighting_electricity", "households_final_demand_for_cooling_electricity", "households_final_demand_for_cooking_electricity");
    private static final String HOUSEHOLD_BATTERY_NODE = "households_flexibility_p2p_electricity";
    private static final String[] GQUERY_KEYS = {"households_final_demand_for_electricity_excluding_space_heating_and_hot_water", "buildings_final_demand_for_electricity_excluding_space_heating", "buildings_useful_demand_for_space_heating", "electricity_used_for_cooling_in_households", "electricity_used_for_cooling_in_buildings"};

    //General
    int startYear;
    int endYear;
    String areaCode;
    String scenarioUrl;
    String municipalityCode;
    String scenarioVariant;
    @lombok.Builder.Default int scenarioId = -1;
    String savedScenarioTitle;
    String savedScenarioDate;
    String scenarioUpdatedDate;

    //Generation - PV
    double capacity_of_buildings_solar_pv_solar_radiation;
    double capacity_of_households_solar_pv_solar_radiation;
    double capacity_of_energy_power_solar_pv_solar_radiation;
    double capacity_of_energy_battery_solar_pv_solar_radiation;

    //Generation - Wind
    double capacity_of_energy_power_wind_turbine_inland;
    double capacity_of_energy_battery_wind_turbine_inland;

    //Households heat share
    double households_heater_combined_hydrogen_share;
    double households_heater_combined_network_gas_share;
    double households_heater_district_heating_ht_steam_hot_water_share;
    double households_heater_district_heating_lt_steam_hot_water_share;
    double households_heater_district_heating_mt_steam_hot_water_share;
    double households_heater_electricity_share;
    double households_heater_heatpump_air_water_electricity_share;
    double households_heater_heatpump_ground_water_electricity_share;
    double households_heater_heatpump_pvt_electricity_share;
    double households_heater_heatpump_surface_water_water_ts_electricity_share;
    double households_heater_hybrid_heatpump_air_water_electricity_share;
    double households_heater_hybrid_hydrogen_heatpump_air_water_electricity_share;
    double households_heater_network_gas_share;
    double households_heater_wood_pellets_share;
    double households_heater_coal_share;
    double households_heater_crude_oil_share;
    double households_heater_hybrid_crude_oil_heatpump_air_water_electricity_share;

    //Buildings heat share
    double buildings_space_heater_collective_heatpump_water_water_ts_electricity_share;
    double buildings_space_heater_combined_hydrogen_share;
    double buildings_space_heater_district_heating_ht_steam_hot_water_share;
    double buildings_space_heater_district_heating_lt_steam_hot_water_share;
    double buildings_space_heater_district_heating_mt_steam_hot_water_share;
    double buildings_space_heater_electricity_share;
    double buildings_space_heater_heatpump_air_water_electricity_share;
    double buildings_space_heater_heatpump_air_water_network_gas_share;
    double buildings_space_heater_heatpump_surface_water_water_ts_electricity_share;
    double buildings_space_heater_hybrid_heatpump_air_water_electricity_share;
    double buildings_space_heater_hybrid_hydrogen_heatpump_air_water_electricity_share;
    double buildings_space_heater_network_gas_share;
    double buildings_space_heater_wood_pellets_share;
    double buildings_space_heater_solar_thermal_share;
    double buildings_space_heater_coal_share;
    double buildings_space_heater_crude_oil_share;
    double buildings_space_heater_hybrid_crude_oil_heatpump_air_water_electricity_share;

    //Agriculture heat share
    double agriculture_geothermal_share;
    double agriculture_burner_crude_oil_share;
    double agriculture_burner_hydrogen_share;
    double agriculture_burner_network_gas_share;
    double agriculture_burner_wood_pellets_share;
    double agriculture_final_demand_ht_central_steam_hot_water_share;
    double agriculture_final_demand_local_steam_hot_water_share;
    double agriculture_final_demand_mt_central_steam_hot_water_share;
    double agriculture_heatpump_water_water_electricity_share;
    double agriculture_heatpump_water_water_ts_electricity_share;

    //Industry heat share
    double industry_chemicals_fertilizers_burner_coal_share;
    double industry_chemicals_fertilizers_burner_crude_oil_share;
    double industry_chemicals_fertilizers_burner_hydrogen_share;
    double industry_chemicals_fertilizers_burner_network_gas_share;
    double industry_chemicals_fertilizers_burner_wood_pellets_share;
    double industry_chemicals_other_burner_bionaphtha_share;
    double industry_chemicals_other_burner_coal_share;
    double industry_chemicals_other_burner_crude_oil_share;
    double industry_chemicals_other_burner_hydrogen_share;
    double industry_chemicals_other_burner_naphtha_share;
    double industry_chemicals_other_burner_network_gas_share;
    double industry_chemicals_other_burner_wood_pellets_share;
    double industry_chemicals_other_heatpump_water_water_electricity_share;
    double industry_chemicals_other_steam_recompression_electricity_share;
    double industry_chemicals_other_heater_electricity_share;
    double industry_other_food_burner_coal_share;
    double industry_other_food_burner_crude_oil_share;
    double industry_other_food_burner_network_gas_share;
    double industry_other_food_burner_wood_pellets_share;
    double industry_other_food_heater_electricity_share;
    double industry_other_food_burner_hydrogen_share;
    double industry_other_paper_burner_coal_share;
    double industry_other_paper_burner_crude_oil_share;
    double industry_other_paper_burner_hydrogen_share;
    double industry_other_paper_burner_network_gas_share;
    double industry_other_paper_burner_wood_pellets_share;
    double industry_other_paper_heater_electricity_share;
    double industry_aggregated_other_industry_coal_share_energetic;
    double industry_aggregated_other_industry_cokes_share_energetic;
    double industry_aggregated_other_industry_crude_oil_share_energetic;
    double industry_aggregated_other_industry_network_gas_share_energetic;
    double industry_aggregated_other_industry_useable_heat_share;
    double industry_aggregated_other_industry_wood_pellets_share_energetic;
    double industry_aggregated_other_industry_electricity_share;
    double industry_aggregated_other_industry_hydrogen_share_energetic;
    double industry_final_demand_for_chemical_fertilizers_steam_hot_water_share;
    double industry_final_demand_for_chemical_other_steam_hot_water_share;
    double industry_final_demand_for_other_food_steam_hot_water_share;
    double industry_final_demand_for_other_paper_steam_hot_water_share;
    double industry_chemicals_refineries_burner_coal_share;
    double industry_chemicals_refineries_burner_crude_oil_share;
    double industry_chemicals_refineries_burner_hydrogen_share;
    double industry_chemicals_refineries_burner_network_gas_share;
    double industry_chemicals_refineries_burner_wood_pellets_share;
    double industry_final_demand_for_chemical_refineries_steam_hot_water_share;

    //Transport cars
    double transport_car_using_compressed_natural_gas_share;
    double transport_car_using_diesel_mix_share;
    double transport_car_using_electricity_share;
    double transport_car_using_gasoline_mix_share;
    double transport_car_using_hydrogen_share;
    double transport_car_using_lpg_share;

    //Transport trucks and vans
    double transport_truck_using_compressed_natural_gas_share;
    double transport_truck_using_diesel_mix_share;
    double transport_truck_using_electricity_share;
    double transport_truck_using_gasoline_mix_share;
    double transport_truck_using_hydrogen_share;
    double transport_truck_using_lng_mix_share;
    double transport_useful_demand_freight_tonne_kms;
    double transport_useful_demand_passenger_kms;
    double transport_van_using_compressed_natural_gas_share;
    double transport_van_using_diesel_mix_share;
    double transport_van_using_electricity_share;
    double transport_van_using_gasoline_mix_share;
    double transport_van_using_hydrogen_share;
    double transport_van_using_lpg_share;

    //Transport ships
    double transport_ship_using_electricity_share;
    double transport_ship_using_hydrogen_share;

    //Flexibility
    double curtailment_of_buildings_solar_pv_solar_radiation;
    double curtailment_of_energy_power_solar_pv_offshore;
    double curtailment_of_energy_power_solar_pv_solar_radiation;
    double curtailment_of_households_solar_pv_solar_radiation;
    double transport_car_using_electricity_availability;
    double transport_car_using_electricity_custom_profile_charging_share;
    double households_flexibility_p2p_electricity_market_penetration;
    double volume_of_households_flexibility_p2p_electricity_h;
    @lombok.Builder.Default double households_flexibility_p2p_electricity_output_capacity_MW = Double.NaN;
    double flexibility_heat_pump_space_heating_cop_cutoff_gas;

    //Grid batteries (NaN until read from the ETM, so a missing value gives an error instead of 0)
    @lombok.Builder.Default double capacity_of_energy_flexibility_mv_batteries_electricity_MW = Double.NaN;
    @lombok.Builder.Default double volume_of_energy_flexibility_mv_batteries_electricity_h = Double.NaN;
    @lombok.Builder.Default double settings_enable_storage_optimisation_energy_flexibility_mv_batteries_electricity = Double.NaN;
    @lombok.Builder.Default double capacity_of_energy_flexibility_flow_batteries_electricity_MW = Double.NaN;
    @lombok.Builder.Default double volume_of_energy_flexibility_flow_batteries_electricity_h = Double.NaN;
    @lombok.Builder.Default double settings_enable_storage_optimisation_energy_flexibility_flow_batteries_electricity = Double.NaN;

    //Demand and savings
    double buildings_useful_demand_appliances;
    double buildings_useful_demand_cooling;
    double buildings_useful_demand_lighting;
    double households_useful_demand_for_cooling;
    double households_useful_demand_cooking_per_person;
    double households_useful_demand_electric_appliances;
    double households_useful_demand_lighting;
    double households_useful_demand_hot_water_share;
    double industry_useful_demand_for_chemical_fertilizers;
    double industry_useful_demand_for_chemical_other;
    double industry_useful_demand_for_other_food;
    double industry_useful_demand_for_other_paper;
    double industry_useful_demand_for_aggregated_other_energetic;
    double industry_useful_demand_for_other_ict;
    double agriculture_useful_demand_electricity_percPerYear;
    double agriculture_useful_demand_useable_heat_percPerYear;

    //Housing and buildings stock
    @lombok.Builder.Default double[] households_insulation_pct = new double[NP];
    @lombok.Builder.Default double[] households_demolished = new double[FUT];
    double households_number_of_residences_new;
    @lombok.Builder.Default double[] households_share_of_new_pct = new double[NT];
    double buildings_insulation_existing_pct;
    double buildings_insulation_new_pct;
    double buildings_number_new;
    double buildings_number_demolished;
    double flexibility_outdoor_temperature_degC;
    double households_number_of_inhabitants_mln;

    //ETM results
    @lombok.Builder.Default Map<String, double[]> gqueryResults = new HashMap<>();
    @lombok.Builder.Default Map<String, Double> presentDemand_MJ = new HashMap<>();
    JsonNode areaData;

    //Factories
    public static ETMScenarioData fromSavedScenarioId(int savedScenarioId, String scenarioVariantInput) {
        JsonNode savedScenario = fetchSavedScenario(savedScenarioId);
        ETMScenarioData scenario = fromScenarioId(savedScenario.get("scenario_id").asInt(), scenarioVariantInput);
        return scenario.toBuilder().savedScenarioTitle(savedScenario.get("title").asString()).savedScenarioDate(infoDate(savedScenario.get("updated_at").asString())).build();
    }

    public static ETMScenarioData fromScenarioId(int scenarioId, String scenarioVariantInput) {
        ETMScenarioDataBuilder<?, ?> b = builder().scenarioId(scenarioId).scenarioVariant(scenarioVariantInput);
        fetchData(b, scenarioId);
        b.gqueryResults(fetchGqueryResults(scenarioId));
        ETMScenarioData scenario = b.build();
        if (scenario.areaCode == null) {
            return scenario;
        }
        JsonNode nodeStats = fetchNodeStats(scenarioId);
        return scenario.toBuilder().areaData(fetchArea(scenario.areaCode)).presentDemand_MJ(presentDemand(nodeStats)).households_flexibility_p2p_electricity_output_capacity_MW(nodeStats.path(HOUSEHOLD_BATTERY_NODE).path("electricity_output_capacity").path("future").asDouble(Double.NaN)).build();
    }

    //ETM user values
    private static void readUserValues(ETMScenarioDataBuilder<?, ?> b, ToDoubleFunction<String> v) {
        b.capacity_of_buildings_solar_pv_solar_radiation(v.applyAsDouble("capacity_of_buildings_solar_pv_solar_radiation"));
        b.capacity_of_households_solar_pv_solar_radiation(v.applyAsDouble("capacity_of_households_solar_pv_solar_radiation"));
        b.capacity_of_energy_power_solar_pv_solar_radiation(v.applyAsDouble("capacity_of_energy_power_solar_pv_solar_radiation"));
        b.capacity_of_energy_battery_solar_pv_solar_radiation(v.applyAsDouble("capacity_of_energy_battery_solar_pv_solar_radiation"));
        b.capacity_of_energy_power_wind_turbine_inland(v.applyAsDouble("capacity_of_energy_power_wind_turbine_inland"));
        b.capacity_of_energy_battery_wind_turbine_inland(v.applyAsDouble("capacity_of_energy_battery_wind_turbine_inland"));

        b.households_heater_combined_hydrogen_share(v.applyAsDouble("households_heater_combined_hydrogen_share"));
        b.households_heater_combined_network_gas_share(v.applyAsDouble("households_heater_combined_network_gas_share"));
        b.households_heater_district_heating_ht_steam_hot_water_share(v.applyAsDouble("households_heater_district_heating_ht_steam_hot_water_share"));
        b.households_heater_district_heating_lt_steam_hot_water_share(v.applyAsDouble("households_heater_district_heating_lt_steam_hot_water_share"));
        b.households_heater_district_heating_mt_steam_hot_water_share(v.applyAsDouble("households_heater_district_heating_mt_steam_hot_water_share"));
        b.households_heater_electricity_share(v.applyAsDouble("households_heater_electricity_share"));
        b.households_heater_heatpump_air_water_electricity_share(v.applyAsDouble("households_heater_heatpump_air_water_electricity_share"));
        b.households_heater_heatpump_ground_water_electricity_share(v.applyAsDouble("households_heater_heatpump_ground_water_electricity_share"));
        b.households_heater_heatpump_pvt_electricity_share(v.applyAsDouble("households_heater_heatpump_pvt_electricity_share"));
        b.households_heater_heatpump_surface_water_water_ts_electricity_share(v.applyAsDouble("households_heater_heatpump_surface_water_water_ts_electricity_share"));
        b.households_heater_hybrid_heatpump_air_water_electricity_share(v.applyAsDouble("households_heater_hybrid_heatpump_air_water_electricity_share"));
        b.households_heater_hybrid_hydrogen_heatpump_air_water_electricity_share(v.applyAsDouble("households_heater_hybrid_hydrogen_heatpump_air_water_electricity_share"));
        b.households_heater_network_gas_share(v.applyAsDouble("households_heater_network_gas_share"));
        b.households_heater_wood_pellets_share(v.applyAsDouble("households_heater_wood_pellets_share"));
        b.households_heater_coal_share(v.applyAsDouble("households_heater_coal_share"));
        b.households_heater_crude_oil_share(v.applyAsDouble("households_heater_crude_oil_share"));
        b.households_heater_hybrid_crude_oil_heatpump_air_water_electricity_share(v.applyAsDouble("households_heater_hybrid_crude_oil_heatpump_air_water_electricity_share"));

        b.buildings_space_heater_collective_heatpump_water_water_ts_electricity_share(v.applyAsDouble("buildings_space_heater_collective_heatpump_water_water_ts_electricity_share"));
        b.buildings_space_heater_combined_hydrogen_share(v.applyAsDouble("buildings_space_heater_combined_hydrogen_share"));
        b.buildings_space_heater_district_heating_ht_steam_hot_water_share(v.applyAsDouble("buildings_space_heater_district_heating_ht_steam_hot_water_share"));
        b.buildings_space_heater_district_heating_lt_steam_hot_water_share(v.applyAsDouble("buildings_space_heater_district_heating_lt_steam_hot_water_share"));
        b.buildings_space_heater_district_heating_mt_steam_hot_water_share(v.applyAsDouble("buildings_space_heater_district_heating_mt_steam_hot_water_share"));
        b.buildings_space_heater_electricity_share(v.applyAsDouble("buildings_space_heater_electricity_share"));
        b.buildings_space_heater_heatpump_air_water_electricity_share(v.applyAsDouble("buildings_space_heater_heatpump_air_water_electricity_share"));
        b.buildings_space_heater_heatpump_air_water_network_gas_share(v.applyAsDouble("buildings_space_heater_heatpump_air_water_network_gas_share"));
        b.buildings_space_heater_heatpump_surface_water_water_ts_electricity_share(v.applyAsDouble("buildings_space_heater_heatpump_surface_water_water_ts_electricity_share"));
        b.buildings_space_heater_hybrid_heatpump_air_water_electricity_share(v.applyAsDouble("buildings_space_heater_hybrid_heatpump_air_water_electricity_share"));
        b.buildings_space_heater_hybrid_hydrogen_heatpump_air_water_electricity_share(v.applyAsDouble("buildings_space_heater_hybrid_hydrogen_heatpump_air_water_electricity_share"));
        b.buildings_space_heater_network_gas_share(v.applyAsDouble("buildings_space_heater_network_gas_share"));
        b.buildings_space_heater_wood_pellets_share(v.applyAsDouble("buildings_space_heater_wood_pellets_share"));
        b.buildings_space_heater_solar_thermal_share(v.applyAsDouble("buildings_space_heater_solar_thermal_share"));
        b.buildings_space_heater_coal_share(v.applyAsDouble("buildings_space_heater_coal_share"));
        b.buildings_space_heater_crude_oil_share(v.applyAsDouble("buildings_space_heater_crude_oil_share"));
        b.buildings_space_heater_hybrid_crude_oil_heatpump_air_water_electricity_share(v.applyAsDouble("buildings_space_heater_hybrid_crude_oil_heatpump_air_water_electricity_share"));

        b.agriculture_geothermal_share(v.applyAsDouble("agriculture_geothermal_share"));
        b.agriculture_burner_crude_oil_share(v.applyAsDouble("agriculture_burner_crude_oil_share"));
        b.agriculture_burner_hydrogen_share(v.applyAsDouble("agriculture_burner_hydrogen_share"));
        b.agriculture_burner_network_gas_share(v.applyAsDouble("agriculture_burner_network_gas_share"));
        b.agriculture_burner_wood_pellets_share(v.applyAsDouble("agriculture_burner_wood_pellets_share"));
        b.agriculture_final_demand_ht_central_steam_hot_water_share(v.applyAsDouble("agriculture_final_demand_ht_central_steam_hot_water_share"));
        b.agriculture_final_demand_local_steam_hot_water_share(v.applyAsDouble("agriculture_final_demand_local_steam_hot_water_share"));
        b.agriculture_final_demand_mt_central_steam_hot_water_share(v.applyAsDouble("agriculture_final_demand_mt_central_steam_hot_water_share"));
        b.agriculture_heatpump_water_water_electricity_share(v.applyAsDouble("agriculture_heatpump_water_water_electricity_share"));
        b.agriculture_heatpump_water_water_ts_electricity_share(v.applyAsDouble("agriculture_heatpump_water_water_ts_electricity_share"));

        b.industry_chemicals_fertilizers_burner_coal_share(v.applyAsDouble("industry_chemicals_fertilizers_burner_coal_share"));
        b.industry_chemicals_fertilizers_burner_crude_oil_share(v.applyAsDouble("industry_chemicals_fertilizers_burner_crude_oil_share"));
        b.industry_chemicals_fertilizers_burner_hydrogen_share(v.applyAsDouble("industry_chemicals_fertilizers_burner_hydrogen_share"));
        b.industry_chemicals_fertilizers_burner_network_gas_share(v.applyAsDouble("industry_chemicals_fertilizers_burner_network_gas_share"));
        b.industry_chemicals_fertilizers_burner_wood_pellets_share(v.applyAsDouble("industry_chemicals_fertilizers_burner_wood_pellets_share"));
        b.industry_chemicals_other_burner_bionaphtha_share(v.applyAsDouble("industry_chemicals_other_burner_bionaphtha_share"));
        b.industry_chemicals_other_burner_coal_share(v.applyAsDouble("industry_chemicals_other_burner_coal_share"));
        b.industry_chemicals_other_burner_crude_oil_share(v.applyAsDouble("industry_chemicals_other_burner_crude_oil_share"));
        b.industry_chemicals_other_burner_hydrogen_share(v.applyAsDouble("industry_chemicals_other_burner_hydrogen_share"));
        b.industry_chemicals_other_burner_naphtha_share(v.applyAsDouble("industry_chemicals_other_burner_naphtha_share"));
        b.industry_chemicals_other_burner_network_gas_share(v.applyAsDouble("industry_chemicals_other_burner_network_gas_share"));
        b.industry_chemicals_other_burner_wood_pellets_share(v.applyAsDouble("industry_chemicals_other_burner_wood_pellets_share"));
        b.industry_chemicals_other_heatpump_water_water_electricity_share(v.applyAsDouble("industry_chemicals_other_heatpump_water_water_electricity_share"));
        b.industry_chemicals_other_steam_recompression_electricity_share(v.applyAsDouble("industry_chemicals_other_steam_recompression_electricity_share"));
        b.industry_chemicals_other_heater_electricity_share(v.applyAsDouble("industry_chemicals_other_heater_electricity_share"));
        b.industry_other_food_burner_coal_share(v.applyAsDouble("industry_other_food_burner_coal_share"));
        b.industry_other_food_burner_crude_oil_share(v.applyAsDouble("industry_other_food_burner_crude_oil_share"));
        b.industry_other_food_burner_network_gas_share(v.applyAsDouble("industry_other_food_burner_network_gas_share"));
        b.industry_other_food_burner_wood_pellets_share(v.applyAsDouble("industry_other_food_burner_wood_pellets_share"));
        b.industry_other_food_heater_electricity_share(v.applyAsDouble("industry_other_food_heater_electricity_share"));
        b.industry_other_food_burner_hydrogen_share(v.applyAsDouble("industry_other_food_burner_hydrogen_share"));
        b.industry_other_paper_burner_coal_share(v.applyAsDouble("industry_other_paper_burner_coal_share"));
        b.industry_other_paper_burner_crude_oil_share(v.applyAsDouble("industry_other_paper_burner_crude_oil_share"));
        b.industry_other_paper_burner_hydrogen_share(v.applyAsDouble("industry_other_paper_burner_hydrogen_share"));
        b.industry_other_paper_burner_network_gas_share(v.applyAsDouble("industry_other_paper_burner_network_gas_share"));
        b.industry_other_paper_burner_wood_pellets_share(v.applyAsDouble("industry_other_paper_burner_wood_pellets_share"));
        b.industry_other_paper_heater_electricity_share(v.applyAsDouble("industry_other_paper_heater_electricity_share"));
        b.industry_aggregated_other_industry_coal_share_energetic(v.applyAsDouble("industry_aggregated_other_industry_coal_share_energetic"));
        b.industry_aggregated_other_industry_cokes_share_energetic(v.applyAsDouble("industry_aggregated_other_industry_cokes_share_energetic"));
        b.industry_aggregated_other_industry_crude_oil_share_energetic(v.applyAsDouble("industry_aggregated_other_industry_crude_oil_share_energetic"));
        b.industry_aggregated_other_industry_network_gas_share_energetic(v.applyAsDouble("industry_aggregated_other_industry_network_gas_share_energetic"));
        b.industry_aggregated_other_industry_useable_heat_share(v.applyAsDouble("industry_aggregated_other_industry_useable_heat_share"));
        b.industry_aggregated_other_industry_wood_pellets_share_energetic(v.applyAsDouble("industry_aggregated_other_industry_wood_pellets_share_energetic"));
        b.industry_aggregated_other_industry_electricity_share(v.applyAsDouble("industry_aggregated_other_industry_electricity_share"));
        b.industry_aggregated_other_industry_hydrogen_share_energetic(v.applyAsDouble("industry_aggregated_other_industry_hydrogen_share_energetic"));
        b.industry_final_demand_for_chemical_fertilizers_steam_hot_water_share(v.applyAsDouble("industry_final_demand_for_chemical_fertilizers_steam_hot_water_share"));
        b.industry_final_demand_for_chemical_other_steam_hot_water_share(v.applyAsDouble("industry_final_demand_for_chemical_other_steam_hot_water_share"));
        b.industry_final_demand_for_other_food_steam_hot_water_share(v.applyAsDouble("industry_final_demand_for_other_food_steam_hot_water_share"));
        b.industry_final_demand_for_other_paper_steam_hot_water_share(v.applyAsDouble("industry_final_demand_for_other_paper_steam_hot_water_share"));
        b.industry_chemicals_refineries_burner_coal_share(v.applyAsDouble("industry_chemicals_refineries_burner_coal_share"));
        b.industry_chemicals_refineries_burner_crude_oil_share(v.applyAsDouble("industry_chemicals_refineries_burner_crude_oil_share"));
        b.industry_chemicals_refineries_burner_hydrogen_share(v.applyAsDouble("industry_chemicals_refineries_burner_hydrogen_share"));
        b.industry_chemicals_refineries_burner_network_gas_share(v.applyAsDouble("industry_chemicals_refineries_burner_network_gas_share"));
        b.industry_chemicals_refineries_burner_wood_pellets_share(v.applyAsDouble("industry_chemicals_refineries_burner_wood_pellets_share"));
        b.industry_final_demand_for_chemical_refineries_steam_hot_water_share(v.applyAsDouble("industry_final_demand_for_chemical_refineries_steam_hot_water_share"));

        b.transport_car_using_compressed_natural_gas_share(v.applyAsDouble("transport_car_using_compressed_natural_gas_share"));
        b.transport_car_using_diesel_mix_share(v.applyAsDouble("transport_car_using_diesel_mix_share"));
        b.transport_car_using_electricity_share(v.applyAsDouble("transport_car_using_electricity_share"));
        b.transport_car_using_gasoline_mix_share(v.applyAsDouble("transport_car_using_gasoline_mix_share"));
        b.transport_car_using_hydrogen_share(v.applyAsDouble("transport_car_using_hydrogen_share"));
        b.transport_car_using_lpg_share(v.applyAsDouble("transport_car_using_lpg_share"));

        b.transport_truck_using_compressed_natural_gas_share(v.applyAsDouble("transport_truck_using_compressed_natural_gas_share"));
        b.transport_truck_using_diesel_mix_share(v.applyAsDouble("transport_truck_using_diesel_mix_share"));
        b.transport_truck_using_electricity_share(v.applyAsDouble("transport_truck_using_electricity_share"));
        b.transport_truck_using_gasoline_mix_share(v.applyAsDouble("transport_truck_using_gasoline_mix_share"));
        b.transport_truck_using_hydrogen_share(v.applyAsDouble("transport_truck_using_hydrogen_share"));
        b.transport_truck_using_lng_mix_share(v.applyAsDouble("transport_truck_using_lng_mix_share"));
        b.transport_useful_demand_freight_tonne_kms(v.applyAsDouble("transport_useful_demand_freight_tonne_kms"));
        b.transport_useful_demand_passenger_kms(v.applyAsDouble("transport_useful_demand_passenger_kms"));
        b.transport_van_using_compressed_natural_gas_share(v.applyAsDouble("transport_van_using_compressed_natural_gas_share"));
        b.transport_van_using_diesel_mix_share(v.applyAsDouble("transport_van_using_diesel_mix_share"));
        b.transport_van_using_electricity_share(v.applyAsDouble("transport_van_using_electricity_share"));
        b.transport_van_using_gasoline_mix_share(v.applyAsDouble("transport_van_using_gasoline_mix_share"));
        b.transport_van_using_hydrogen_share(v.applyAsDouble("transport_van_using_hydrogen_share"));
        b.transport_van_using_lpg_share(v.applyAsDouble("transport_van_using_lpg_share"));

        b.transport_ship_using_electricity_share(v.applyAsDouble("transport_ship_using_electricity_share"));
        b.transport_ship_using_hydrogen_share(v.applyAsDouble("transport_ship_using_hydrogen_share"));

        b.curtailment_of_buildings_solar_pv_solar_radiation(v.applyAsDouble("curtailment_of_buildings_solar_pv_solar_radiation"));
        b.curtailment_of_energy_power_solar_pv_offshore(v.applyAsDouble("curtailment_of_energy_power_solar_pv_offshore"));
        b.curtailment_of_energy_power_solar_pv_solar_radiation(v.applyAsDouble("curtailment_of_energy_power_solar_pv_solar_radiation"));
        b.curtailment_of_households_solar_pv_solar_radiation(v.applyAsDouble("curtailment_of_households_solar_pv_solar_radiation"));
        b.transport_car_using_electricity_availability(v.applyAsDouble("transport_car_using_electricity_availability"));
        b.transport_car_using_electricity_custom_profile_charging_share(v.applyAsDouble("transport_car_using_electricity_custom_profile_charging_share"));
        b.households_flexibility_p2p_electricity_market_penetration(v.applyAsDouble("households_flexibility_p2p_electricity_market_penetration"));
        b.volume_of_households_flexibility_p2p_electricity_h(v.applyAsDouble("volume_of_households_flexibility_p2p_electricity"));
        b.flexibility_heat_pump_space_heating_cop_cutoff_gas(v.applyAsDouble("flexibility_heat_pump_space_heating_cop_cutoff_gas"));

        b.buildings_useful_demand_appliances(v.applyAsDouble("buildings_useful_demand_appliances"));
        b.buildings_useful_demand_cooling(v.applyAsDouble("buildings_useful_demand_cooling"));
        b.buildings_useful_demand_lighting(v.applyAsDouble("buildings_useful_demand_lighting"));
        b.households_useful_demand_for_cooling(v.applyAsDouble("households_useful_demand_for_cooling"));
        b.households_useful_demand_cooking_per_person(v.applyAsDouble("households_useful_demand_cooking_per_person"));
        b.households_useful_demand_electric_appliances(v.applyAsDouble("households_useful_demand_electric_appliances"));
        b.households_useful_demand_lighting(v.applyAsDouble("households_useful_demand_lighting"));
        b.households_useful_demand_hot_water_share(v.applyAsDouble("households_useful_demand_hot_water_share"));
        b.industry_useful_demand_for_chemical_fertilizers(v.applyAsDouble("industry_useful_demand_for_chemical_fertilizers"));
        b.industry_useful_demand_for_chemical_other(v.applyAsDouble("industry_useful_demand_for_chemical_other"));
        b.industry_useful_demand_for_other_food(v.applyAsDouble("industry_useful_demand_for_other_food"));
        b.industry_useful_demand_for_other_paper(v.applyAsDouble("industry_useful_demand_for_other_paper"));
        b.industry_useful_demand_for_aggregated_other_energetic(v.applyAsDouble("industry_useful_demand_for_aggregated_other_energetic"));
        b.industry_useful_demand_for_other_ict(v.applyAsDouble("industry_useful_demand_for_other_ict"));
        b.agriculture_useful_demand_electricity_percPerYear(v.applyAsDouble("agriculture_useful_demand_electricity"));
        b.agriculture_useful_demand_useable_heat_percPerYear(v.applyAsDouble("agriculture_useful_demand_useable_heat"));
    }

    //ETM API
    private static JsonNode fetchSavedScenario(int savedScenarioId) {
        try {
            HttpURLConnection connection = (HttpURLConnection) URI.create(MY_ETM_API_URL + "saved_scenarios/" + savedScenarioId).toURL().openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw new IllegalStateException("Saved ETM scenario " + savedScenarioId + " returned response code " + responseCode);
            }
            return JSON.readTree(readBody(connection));
        } catch (IOException e) {
            throw new IllegalStateException("Saved ETM scenario " + savedScenarioId + " could not be fetched", e);
        }
    }

    private static String infoDate(String timestamp) {
        return OffsetDateTime.parse(timestamp).format(INFO_DATE_FORMAT);
    }

    private static void fetchData(ETMScenarioDataBuilder<?, ?> b, int scenarioId) {
        try {
            HttpURLConnection connection = (HttpURLConnection) URI.create(ETM_API_URL + "scenarios/" + scenarioId + "?detailed=true").toURL().openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                System.out.println("GET request failed, response code: " + responseCode);
                return;
            }

            JsonNode jsonResponse = JSON.readTree(readBody(connection));
            JsonNode inputs = fetchInputs(scenarioId);
            String areaCode = jsonResponse.get("area_code").asString();
            b.startYear(jsonResponse.get("start_year").asInt());
            b.endYear(jsonResponse.get("end_year").asInt());
            b.areaCode(areaCode);
            b.scenarioUrl(jsonResponse.get("url").asString());
            b.municipalityCode(areaCode.substring(0, 6));

            readUserValues(b, key -> inputValue(inputs, key));
            readGridBatteries(b, inputs);

            double[] insulationPct = new double[NP];
            for (int p = 0; p < NP; p++) {
                insulationPct[p] = inputValue(inputs, "households_insulation_" + ETM_PERIOD_KEYS[p]);
            }
            double[] demolished = new double[FUT];
            for (int p = 0; p < FUT; p++) {
                demolished[p] = inputValue(inputs, "households_demolished_" + ETM_PERIOD_KEYS[p]);
            }
            double[] shareOfNewPct = new double[NT];
            for (int t = 0; t < NT; t++) {
                shareOfNewPct[t] = inputValue(inputs, "households_share_of_" + ETM_SHARE_KEYS[t]);
            }
            b.households_insulation_pct(insulationPct);
            b.households_demolished(demolished);
            b.households_share_of_new_pct(shareOfNewPct);
            b.households_number_of_residences_new(inputValue(inputs, "households_number_of_residences_new"));
            b.households_number_of_inhabitants_mln(inputValue(inputs, "households_number_of_inhabitants"));
            b.buildings_insulation_existing_pct(inputValue(inputs, "buildings_insulation_existing_buildings"));
            b.buildings_insulation_new_pct(inputValue(inputs, "buildings_insulation_new_buildings"));
            b.buildings_number_new(inputValue(inputs, "buildings_number_of_buildings_new"));
            b.buildings_number_demolished(inputValue(inputs, "buildings_number_of_buildings_demolished"));
            b.flexibility_outdoor_temperature_degC(inputValue(inputs, "flexibility_outdoor_temperature"));
            b.scenarioUpdatedDate(infoDate(jsonResponse.get("updated_at").asString()));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static JsonNode fetchInputs(int scenarioId) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) URI.create(ETM_API_URL + "scenarios/" + scenarioId + "/inputs").toURL().openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(READ_TIMEOUT_MS);
        if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
            throw new IllegalStateException("Inputs of ETM scenario " + scenarioId + " returned response code " + connection.getResponseCode());
        }
        return JSON.readTree(readBody(connection));
    }

    /** MV and flow batteries: power (MW), volume (hours) and steering per type. A missing input stays NaN, so its getter fails. */
    private static void readGridBatteries(ETMScenarioDataBuilder<?, ?> b, JsonNode inputs) {
        b.capacity_of_energy_flexibility_mv_batteries_electricity_MW(inputValueOrNaN(inputs, "capacity_of_energy_flexibility_mv_batteries_electricity"));
        b.volume_of_energy_flexibility_mv_batteries_electricity_h(inputValueOrNaN(inputs, "volume_of_energy_flexibility_mv_batteries_electricity"));
        b.settings_enable_storage_optimisation_energy_flexibility_mv_batteries_electricity(inputValueOrNaN(inputs, "settings_enable_storage_optimisation_energy_flexibility_mv_batteries_electricity"));
        b.capacity_of_energy_flexibility_flow_batteries_electricity_MW(inputValueOrNaN(inputs, "capacity_of_energy_flexibility_flow_batteries_electricity"));
        b.volume_of_energy_flexibility_flow_batteries_electricity_h(inputValueOrNaN(inputs, "volume_of_energy_flexibility_flow_batteries_electricity"));
        b.settings_enable_storage_optimisation_energy_flexibility_flow_batteries_electricity(inputValueOrNaN(inputs, "settings_enable_storage_optimisation_energy_flexibility_flow_batteries_electricity"));
    }

    private static double inputValueOrNaN(JsonNode inputs, String key) {
        JsonNode input = inputs.path(key);
        JsonNode value = input.has("user") ? input.get("user") : input.path("default");
        return value.isMissingNode() || value.isNull() ? Double.NaN : value.asDouble();
    }

    private static double inputValue(JsonNode inputs, String key) {
        JsonNode input = inputs.path(key);
        JsonNode value = input.has("user") ? input.get("user") : input.path("default");
        if (value.isMissingNode() || value.isNull()) {
            System.out.println("ETMScenarioData: ETM has no input " + key + ", using 0");
            return 0.0;
        }
        return value.asDouble();
    }

    private static Map<String, double[]> fetchGqueryResults(int scenarioId) {
        Map<String, double[]> results = new HashMap<>();
        try {
            HttpURLConnection connection = (HttpURLConnection) URI.create(ETM_API_URL + "scenarios/" + scenarioId).toURL().openConnection();
            connection.setRequestMethod("PUT");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setDoOutput(true);
            ObjectNode body = JSON.createObjectNode();
            ArrayNode keys = body.putArray("gqueries");
            for (String key : GQUERY_KEYS) {
                keys.add(key);
            }
            try (OutputStream os = connection.getOutputStream()) {
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                System.out.println("ETMScenarioData: gqueries for scenario " + scenarioId + " returned response code " + connection.getResponseCode() + "; falling back to sliders.");
                return results;
            }
            JsonNode gqueries = JSON.readTree(readBody(connection)).get("gqueries");
            for (String key : GQUERY_KEYS) {
                if (!gqueries.has(key)) {
                    continue;
                }
                JsonNode g = gqueries.get(key);
                double toMJ = toMJ(g.path("unit").asText(""));
                results.put(key, new double[] {g.path("present").asDouble(Double.NaN) * toMJ, g.path("future").asDouble(Double.NaN) * toMJ});
            }
        } catch (Exception e) {
            System.out.println("ETMScenarioData: gqueries for scenario " + scenarioId + " could not be fetched: " + e.getMessage());
        }
        return results;
    }

    /** Gqueries come in different energy units (cooling in MJ, sector totals in PJ); stored in MJ. */
    static double toMJ(String unit) {
        return switch (unit) {
            case "PJ" -> 1e9;
            case "TJ" -> 1e6;
            case "GJ" -> 1e3;
            default -> 1.0;
        };
    }

    private static JsonNode fetchArea(String areaCode) {
        try {
            HttpURLConnection connection = (HttpURLConnection) URI.create(ETM_API_URL + "areas/" + areaCode).toURL().openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                throw new IllegalStateException("ETM area " + areaCode + " returned response code " + connection.getResponseCode());
            }
            return JSON.readTree(readBody(connection));
        } catch (IOException e) {
            throw new IllegalStateException("ETM area " + areaCode + " could not be fetched", e);
        }
    }

    /** Present demand of PRESENT_DEMAND_NODES and the power per home battery, in one request. */
    private static JsonNode fetchNodeStats(int scenarioId) {
        try {
            HttpURLConnection connection = (HttpURLConnection) URI.create(ETM_API_URL + "scenarios/" + scenarioId + "/nodes/stats").toURL().openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setDoOutput(true);
            ObjectNode body = JSON.createObjectNode();
            ObjectNode keys = body.putObject("keys");
            for (String node : PRESENT_DEMAND_NODES) {
                keys.putArray(node).add("demand");
            }
            keys.putArray(HOUSEHOLD_BATTERY_NODE).add("electricity_output_capacity");
            try (OutputStream os = connection.getOutputStream()) {
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                throw new IllegalStateException("Node stats of ETM scenario " + scenarioId + " returned response code " + connection.getResponseCode());
            }
            return JSON.readTree(readBody(connection)).get("nodes");
        } catch (IOException e) {
            throw new IllegalStateException("Node stats of ETM scenario " + scenarioId + " could not be fetched", e);
        }
    }

    private static Map<String, Double> presentDemand(JsonNode nodes) {
        Map<String, Double> presentDemand = new HashMap<>();
        for (String node : PRESENT_DEMAND_NODES) {
            JsonNode present = nodes.path(node).path("demand").path("present");
            if (!present.isMissingNode() && !present.isNull()) {
                presentDemand.put(node, present.asDouble());
            }
        }
        return presentDemand;
    }

    private static String readBody(HttpURLConnection connection) throws IOException {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(connection.getInputStream()))) {
            StringBuilder response = new StringBuilder();
            String line;
            while ((line = in.readLine()) != null) {
                response.append(line);
            }
            return response.toString();
        }
    }

    //Derived values
    public double getPresentDemand_TJ(String node) {
        Double demand_MJ = presentDemand_MJ.get(node);
        if (demand_MJ == null) {
            throw new IllegalStateException("Node " + node + " has no present demand in ETM scenario " + scenarioId);
        }
        return demand_MJ / 1e6;
    }

    /** Power of one home battery: the ETM gives it per unit as the node's electricity output capacity. */
    public double getHouseholdBatteryPower_kW() {
        if (!(households_flexibility_p2p_electricity_output_capacity_MW > 0)) {
            throw new IllegalStateException("ETM scenario " + scenarioId + " has no power per home battery (" + HOUSEHOLD_BATTERY_NODE + " electricity_output_capacity)");
        }
        return households_flexibility_p2p_electricity_output_capacity_MW * 1000;
    }

    /** Storage of one home battery: its power times the volume in hours, as the ETM defines it. */
    public double getHouseholdBatteryStorage_kWh() {
        if (!(volume_of_households_flexibility_p2p_electricity_h > 0)) {
            throw new IllegalStateException("ETM scenario " + scenarioId + " has no volume for home batteries (volume_of_" + HOUSEHOLD_BATTERY_NODE + ")");
        }
        return getHouseholdBatteryPower_kW() * volume_of_households_flexibility_p2p_electricity_h;
    }

    /** Power of all MV batteries in the area. */
    public double getMVBatteryPower_kW() {
        return gridBatteryPower_kW(capacity_of_energy_flexibility_mv_batteries_electricity_MW, "capacity_of_energy_flexibility_mv_batteries_electricity");
    }

    /** Storage of all MV batteries in the area: power times the volume in hours, as the ETM defines it. */
    public double getMVBatteryStorage_kWh() {
        return getMVBatteryPower_kW() * getMVBatteryVolume_h();
    }

    /** Hours an MV battery takes to fill at full power. */
    public double getMVBatteryVolume_h() {
        return gridBatteryVolume_h(volume_of_energy_flexibility_mv_batteries_electricity_h, "volume_of_energy_flexibility_mv_batteries_electricity");
    }

    /** True if the ETM steers the MV batteries on a forecast of the residual load, false if on price (merit order). */
    public boolean mvBatteriesUseForecast() {
        return usesForecast(settings_enable_storage_optimisation_energy_flexibility_mv_batteries_electricity, "settings_enable_storage_optimisation_energy_flexibility_mv_batteries_electricity");
    }

    /** Power of all flow batteries in the area. */
    public double getFlowBatteryPower_kW() {
        return gridBatteryPower_kW(capacity_of_energy_flexibility_flow_batteries_electricity_MW, "capacity_of_energy_flexibility_flow_batteries_electricity");
    }

    /** Storage of all flow batteries in the area: power times the volume in hours. */
    public double getFlowBatteryStorage_kWh() {
        return getFlowBatteryPower_kW() * gridBatteryVolume_h(volume_of_energy_flexibility_flow_batteries_electricity_h, "volume_of_energy_flexibility_flow_batteries_electricity");
    }

    /** True if the ETM steers the flow batteries on a forecast of the residual load, false if on price (merit order). */
    public boolean flowBatteriesUseForecast() {
        return usesForecast(settings_enable_storage_optimisation_energy_flexibility_flow_batteries_electricity, "settings_enable_storage_optimisation_energy_flexibility_flow_batteries_electricity");
    }

    private double gridBatteryPower_kW(double capacity_MW, String key) {
        if (Double.isNaN(capacity_MW) || capacity_MW < 0) {
            throw new IllegalStateException("ETM scenario " + scenarioId + " has no valid " + key + " (" + capacity_MW + " MW)");
        }
        return capacity_MW * 1000;
    }

    private double gridBatteryVolume_h(double volume_h, String key) {
        if (!(volume_h > 0)) {
            throw new IllegalStateException("ETM scenario " + scenarioId + " has no valid " + key + " (" + volume_h + " h)");
        }
        return volume_h;
    }

    private boolean usesForecast(double setting, String key) {
        if (setting != 0 && setting != 1) {
            throw new IllegalStateException("ETM scenario " + scenarioId + " has no valid " + key + " (" + setting + ", expected 0 or 1)");
        }
        return setting == 1;
    }

    public double getAreaTotal(String key) {
        JsonNode value = areaData.path(key);
        if (value.isMissingNode() || value.isNull()) {
            throw new IllegalStateException("ETM area " + areaCode + " has no value for " + key);
        }
        return value.asDouble();
    }

    public double[][] getAreaDwellings() {
        return areaTypePeriodMatrix("present_number_of_");
    }

    public double[][] getAreaIntensity() {
        return areaTypePeriodMatrix("typical_useful_demand_for_space_heating_");
    }

    private double[][] areaTypePeriodMatrix(String keyPrefix) {
        double[][] matrix = new double[NT][NP];
        for (int t = 0; t < NT; t++) {
            for (int p = 0; p < NP; p++) {
                matrix[t][p] = areaData.path(keyPrefix + TYPES[t] + "_" + PERIODS[p]).asDouble(0.0);
            }
        }
        return matrix;
    }

    public double getHybridHeatPumpCOPCutoff() {
        return flexibility_heat_pump_space_heating_cop_cutoff_gas > 0 ? flexibility_heat_pump_space_heating_cop_cutoff_gas : ETM_DEFAULT_HYBRID_COP_CUTOFF;
    }

    public double[][] getHouseholdSpaceHeatRelativeChange() {
        double[][] f = new double[NT][NP];
        for (int t = 0; t < NT; t++) {
            for (int p = 0; p < NP; p++) {
                f[t][p] = 1.0 - households_insulation_pct[p] / 100.0;
            }
        }
        return f;
    }

    public double[][] getHouseholdRemainingFraction(double[][] nPresentArea) {
        double[][] r = new double[NT][FUT];
        for (int p = 0; p < FUT; p++) {
            double nPeriod = 0;
            for (int t = 0; t < NT; t++) {
                nPeriod += nPresentArea[t][p];
            }
            for (int t = 0; t < NT; t++) {
                r[t][p] = nPeriod > 0 ? Math.max(0.0, 1.0 - households_demolished[p] / nPeriod) : 1.0;
            }
        }
        return r;
    }

    public double getAreaDwellingFactor(double[][] nPresentArea) {
        if (nPresentArea == null) {
            return 1.0;
        }
        double[][] r = getHouseholdRemainingFraction(nPresentArea);
        double[] g = getNewDwellingsPerExistingDwelling(nPresentArea);
        double now = 0, future = 0;
        for (int t = 0; t < NT; t++) {
            double existing = 0;
            for (int p = 0; p < FUT; p++) {
                existing += nPresentArea[t][p];
                future += nPresentArea[t][p] * r[t][p];
            }
            now += existing;
            future += g[t] * existing;
        }
        return now > 0 ? future / now : 1.0;
    }

    public double[] getNewDwellingsPerExistingDwelling(double[][] nPresentArea) {
        double[] newOfType = new double[NT];
        double shareSum = 0;
        for (double s : households_share_of_new_pct) {
            shareSum += s;
        }
        double[] share = new double[NT];
        if (shareSum > 0) {
            for (int t = 0; t < NT; t++) {
                share[t] = households_share_of_new_pct[t] / shareSum;
            }
        } else {
            double s = 0;
            for (int t = 0; t < NT; t++) {
                s += nPresentArea[t][P2005];
            }
            for (int t = 0; t < NT; t++) {
                share[t] = s > 0 ? nPresentArea[t][P2005] / s : 1.0 / NT;
            }
        }
        for (int t = 0; t < NT; t++) {
            newOfType[t] = households_number_of_residences_new * share[t];
        }
        double[] g = new double[NT];
        for (int t = 0; t < NT; t++) {
            double existing = 0;
            for (int p = 0; p < FUT; p++) {
                existing += nPresentArea[t][p];
            }
            g[t] = existing > 0 ? newOfType[t] / existing : 0.0;
        }
        return g;
    }

    public double getPopulationGrowthFactor(double inhabitantsPresent) {
        if (households_number_of_inhabitants_mln <= 0 || inhabitantsPresent <= 0) {
            return 1.0;
        }
        return households_number_of_inhabitants_mln * 1e6 / inhabitantsPresent;
    }

    public double getBuildingsStockFactor(double buildingsPresent) {
        if (buildingsPresent <= 0) {
            return 1.0;
        }
        return (getBuildingsRemaining(buildingsPresent) + buildings_number_new) / buildingsPresent;
    }

    public double getBuildingsSpaceHeatFactor(double buildingsPresent, double qPresent, double qFuture, double usefulPresent_kWh, double m2PerBuilding) {
        if (buildingsPresent <= 0 || qPresent <= 0) {
            return 1.0;
        }
        double fExisting = 1.0 - buildings_insulation_existing_pct / 100.0;
        double qNew = qFuture * (1.0 - buildings_insulation_new_pct / 100.0);
        double existing = getBuildingsRemaining(buildingsPresent) / buildingsPresent * fExisting;
        double newBuildings = (usefulPresent_kWh > 0 && m2PerBuilding > 0) ? buildings_number_new * m2PerBuilding * qNew / usefulPresent_kWh : buildings_number_new / buildingsPresent * qNew / qPresent / BUILDINGS_PRESENT_DEMAND_CALIBRATION_FR;
        return existing + newBuildings;
    }

    private double getBuildingsRemaining(double buildingsPresent) {
        return Math.max(0.0, buildingsPresent - buildings_number_demolished);
    }

    public double getGqueryRatio(String key) {
        double[] v = gqueryResults.get(key);
        return (v == null || !(v[0] > 0) || Double.isNaN(v[1])) ? Double.NaN : v[1] / v[0];
    }

    /** Future/present of a total without one of its parts, e.g. a sector's electricity without its cooling. */
    public double getGqueryRatioWithout(String totalKey, String partKey) {
        double[] total = gqueryResults.get(totalKey);
        double[] part = gqueryResults.get(partKey);
        if (total == null || part == null) {
            return Double.NaN;
        }
        double present = total[0] - part[0];
        double future = total[1] - part[1];
        return (!(present > 0) || Double.isNaN(future)) ? Double.NaN : future / present;
    }

    public double getGqueryPresent(String key) {
        double[] v = gqueryResults.get(key);
        return (v == null || Double.isNaN(v[0])) ? 0.0 : v[0];
    }
}
