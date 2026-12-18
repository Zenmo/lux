package energy.lux.uiservices.charts;

import energy.lux.engine.optionlists.OL_BatteryOperationMode;
import energy.lux.engine.optionlists.OL_ChargingAttitude;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import static com.anylogic.engine.Utilities.roundToDecimal;

/**
 * RegionScenarioExportData
 */	
public class RegionScenarioExportData {
	Double final_demand_from_industry_PJ;
	Double final_demand_from_households_PJ;
	Double final_demand_from_buildings_PJ;
	Double final_demand_of_electricity_ict_TJ;
	// The cooling part of the households' and services' electricity (inside their totals above), as the ETM gqueries.
	Double electricity_used_for_cooling_in_households_TJ;
	Double electricity_used_for_cooling_in_buildings_TJ;
	Double final_demand_from_transport_PJ;
	Double final_demand_from_agriculture_PJ;
	Double final_demand_from_energy_sector_PJ;
	Double final_demand_from_other_sector_PJ;
	Double final_demand_of_electricity_in_households_TJ;
	Double final_demand_of_heat_from_heat_network_in_households_TJ;
	Double final_demand_of_natural_gas_in_households_TJ;
	Double final_demand_of_green_gas_in_households_TJ;
	Double final_demand_of_electricity_PJ;
	Double final_demand_of_heat_from_heat_network_PJ;
	Double final_demand_of_hydrogen_PJ;
	Double final_demand_of_natural_gas_PJ;
	Double final_demand_of_green_gas_PJ;
	Double final_demand_of_oil_and_derivatives_PJ;
	Double final_demand_of_ambient_energy_PJ;
	Double final_demand_of_electricity_in_transport_TJ;
	Double final_demand_of_oil_and_derivatives_in_transport_TJ;
	Double final_demand_of_hydrogen_in_transport_TJ;
	Double electricity_produced_from_solar_TJ;
	Double electricity_produced_from_wind_TJ;
	Double land_use_solar_wind_solar_pv_households_electricity_output_TJ;
	Double land_use_solar_wind_solar_pv_buildings_electricity_output_TJ;
	Double land_use_solar_wind_solar_pv_plants_onshore_electricity_output_TJ;
	Double land_use_solar_wind_wind_inland_large_electricity_output_TJ;
	Double natural_gas_net_imports_TJ;
	Double green_gas_net_imports_TJ;
	Double green_gas_net_exports_TJ;
	Double electricity_net_imports_TJ;
	Double hydrogen_net_imports_TJ;
	Double natural_gas_net_imports_2_TJ;
	Double oil_products_net_imports_TJ;
	Double electricity_imports_TJ;
	Double electricity_exports_TJ;
	Double hydrogen_imports_TJ;
	Double hydrogen_exports_TJ;
	Double electricity_storage_losses_TJ;
	Double electricity_grid_losses_TJ;
	Double electricity_curtailment_TJ;
	Double heat_network_losses_TJ;
	Double gas_boiler_losses_TJ;
	Double hydrogen_boiler_losses_TJ;
	Double electricity_grid_capacity_import_kW;//For ETM Capacity == Peak value. We keep name the same!
	Double electricity_grid_capacity_export_kW;//For ETM Capacity == Peak value. We keep name the same!
	Double heat_grid_capacity_kW;//For ETM Capacity == Peak value. We keep name the same!
	Double pv_rooftop_households_kWp;
	Double pv_rooftop_large_scale_kWp;
	Double wind_on_land_kW;
	Double home_battery_power_kW;
	Double home_battery_capacity_kWh;
	Double grid_battery_power_kW;
	Double grid_battery_capacity_kWh;
	Double heat_savings_households;
	Double electricity_savings_households;
	Double mobility_kilometers_savings_households;
	Double heat_supply_households_share_gas_boilers;
	Double heat_supply_households_share_all_electric_heat_pump;
	Double heat_supply_households_share_hybrid_heat_pump;
	Double heat_supply_households_share_district_heating;
	Double heat_supply_households_share_low_temp_district_heating;
	Double heat_supply_utility_share_gas_boilers;
	Double heat_supply_utility_share_all_electric_heat_pump;
	Double heat_supply_utility_share_hybrid_heat_pump;
	Double heat_supply_utility_share_district_heating;
	Double heat_supply_utility_share_low_temp_district_heating;
	Double heat_supply_agriculture_share_gas_boilers;
	Double heat_supply_agriculture_share_all_electric_heat_pump;
	Double heat_supply_agriculture_share_hybrid_heat_pump;
	Double heat_supply_agriculture_share_district_heating;
	Double heat_supply_industry_share_gas_boilers;
	Double heat_supply_industry_share_all_electric_heat_pump;
	Double heat_supply_industry_share_hybrid_heat_pump;
	Double heat_supply_industry_share_district_heating;
	Double heat_supply_industry_share_hydrogen_boilers;
	Double cars_share_electric;
	Double cars_share_fossil_fuels;
	Double cars_share_hybrid;
	Double vans_share_electric;
	Double vans_share_fossil_fuels;
	Double vans_share_hybrid;
	Double vans_share_hydrogen;
	Double trucks_share_electric;
	Double trucks_share_fossil_fuels;
	Double trucks_share_hybrid;
	Double trucks_share_hydrogen;
	OL_ChargingAttitude charging_strategy_electric_vehicles;
	OL_BatteryOperationMode charging_strategy_home_batteries;
	OL_BatteryOperationMode Charging_strategy_grid_batteries;
	Double heat_demand_growth_households;
	Double heat_demand_growth_utility;
	Double heat_demand_growth_industry;
	Double heat_savings_utility;
	Double heat_savings_industry;
	Double electricity_savings_utility;
	Double hybrid_heat_pump_cop_threshold;
	Double hybrid_heat_pump_gas_below_degC;
	Double heat_pump_output_temperature_degC;
	
	
	//Export functionality
	private String scenarioName;
	private int nrOfDecimalsForValues = 2;
	
	//Default export sheet parameters
	private static int sheetNumber = 1; // Sheet where the scenario should be written (index is 1 based!)
	private static List<Integer> scenarioNameRows = new ArrayList<>(List.of(1));//, 12, 23, 36, 47, 69, 66)); // Rows where the scenario name should be written!
	private static int startingRowOffset = 0; // 0 means the table starts at the first row of the sheet.
	private static int firstScenarioColumn = 5; 
	private static int maxNrOfScenarioExportsInOneFile = 50; //??
    /**
     * Default constructor
     */
    public RegionScenarioExportData(String scenarioName) {
    	this.scenarioName = scenarioName;
    }
    
    public static int getSheetNumber() {
    	return sheetNumber;
    }
    public static List<Integer> getScenarioNameRows(){
    	return new ArrayList<>(scenarioNameRows);
    }
    public static int getStartingRowOffset() {
    	return startingRowOffset;
    }
    public static int getFirstScenarioColumn() {
    	return firstScenarioColumn;
    }
    public static int getMaxNrOfScenarioExportsInOneFile() {
    	return maxNrOfScenarioExportsInOneFile;
    }
    public static int getLastScenarioExportRow() {
    	return Collections.max(getExportRowNumberMap().values()) + startingRowOffset;
    }
    
    public LinkedHashMap<String, String> getExportValuesMap() {
    	LinkedHashMap<String, String> exportValuesMap = new LinkedHashMap<>();
    	exportValuesMap.put("final_demand_from_industry_PJ", valueToString(final_demand_from_industry_PJ));
    	exportValuesMap.put("final_demand_from_households_PJ", valueToString(final_demand_from_households_PJ));
    	exportValuesMap.put("final_demand_from_buildings_PJ", valueToString(final_demand_from_buildings_PJ));
    	exportValuesMap.put("final_demand_of_electricity_ict_TJ", valueToString(final_demand_of_electricity_ict_TJ));
    	exportValuesMap.put("electricity_used_for_cooling_in_households_TJ", valueToString(electricity_used_for_cooling_in_households_TJ));
    	exportValuesMap.put("electricity_used_for_cooling_in_buildings_TJ", valueToString(electricity_used_for_cooling_in_buildings_TJ));
    	exportValuesMap.put("final_demand_from_transport_PJ", valueToString(final_demand_from_transport_PJ));
    	exportValuesMap.put("final_demand_from_agriculture_PJ", valueToString(final_demand_from_agriculture_PJ));
    	exportValuesMap.put("final_demand_from_energy_sector_PJ", valueToString(final_demand_from_energy_sector_PJ));
    	exportValuesMap.put("final_demand_from_other_sector_PJ", valueToString(final_demand_from_other_sector_PJ));
    	exportValuesMap.put("final_demand_of_electricity_in_households_TJ", valueToString(final_demand_of_electricity_in_households_TJ));
    	exportValuesMap.put("final_demand_of_heat_from_heat_network_in_households_TJ", valueToString(final_demand_of_heat_from_heat_network_in_households_TJ));
    	exportValuesMap.put("final_demand_of_natural_gas_in_households_TJ", valueToString(final_demand_of_natural_gas_in_households_TJ));
    	exportValuesMap.put("final_demand_of_green_gas_in_households_TJ", valueToString(final_demand_of_green_gas_in_households_TJ));
    	exportValuesMap.put("final_demand_of_electricity_PJ", valueToString(final_demand_of_electricity_PJ));
    	exportValuesMap.put("final_demand_of_heat_from_heat_network_PJ", valueToString(final_demand_of_heat_from_heat_network_PJ));
    	exportValuesMap.put("final_demand_of_hydrogen_PJ", valueToString(final_demand_of_hydrogen_PJ));
    	exportValuesMap.put("final_demand_of_natural_gas_PJ", valueToString(final_demand_of_natural_gas_PJ));
    	exportValuesMap.put("final_demand_of_green_gas_PJ", valueToString(final_demand_of_green_gas_PJ));
    	exportValuesMap.put("final_demand_of_oil_and_derivatives_PJ", valueToString(final_demand_of_oil_and_derivatives_PJ));
    	exportValuesMap.put("final_demand_of_ambient_energy_PJ", valueToString(final_demand_of_ambient_energy_PJ));
    	exportValuesMap.put("final_demand_of_electricity_in_transport_TJ", valueToString(final_demand_of_electricity_in_transport_TJ));
    	exportValuesMap.put("final_demand_of_oil_and_derivatives_in_transport_TJ", valueToString(final_demand_of_oil_and_derivatives_in_transport_TJ));
    	exportValuesMap.put("final_demand_of_hydrogen_in_transport_TJ", valueToString(final_demand_of_hydrogen_in_transport_TJ));
    	exportValuesMap.put("electricity_produced_from_solar_TJ", valueToString(electricity_produced_from_solar_TJ));
    	exportValuesMap.put("electricity_produced_from_wind_TJ", valueToString(electricity_produced_from_wind_TJ));
    	exportValuesMap.put("land_use_solar_wind_solar_pv_households_electricity_output_TJ", valueToString(land_use_solar_wind_solar_pv_households_electricity_output_TJ));
    	exportValuesMap.put("land_use_solar_wind_solar_pv_buildings_electricity_output_TJ", valueToString(land_use_solar_wind_solar_pv_buildings_electricity_output_TJ));
    	exportValuesMap.put("land_use_solar_wind_solar_pv_plants_onshore_electricity_output_TJ", valueToString(land_use_solar_wind_solar_pv_plants_onshore_electricity_output_TJ));
    	exportValuesMap.put("land_use_solar_wind_wind_inland_large_electricity_output_TJ", valueToString(land_use_solar_wind_wind_inland_large_electricity_output_TJ));
    	exportValuesMap.put("natural_gas_net_imports_TJ", valueToString(natural_gas_net_imports_TJ));
    	exportValuesMap.put("green_gas_net_imports_TJ", valueToString(green_gas_net_imports_TJ));
    	exportValuesMap.put("green_gas_net_exports_TJ", valueToString(green_gas_net_exports_TJ));
    	exportValuesMap.put("electricity_net_imports_TJ", valueToString(electricity_net_imports_TJ));
    	exportValuesMap.put("hydrogen_net_imports_TJ", valueToString(hydrogen_net_imports_TJ));
    	exportValuesMap.put("natural_gas_net_imports_2_TJ", valueToString(natural_gas_net_imports_2_TJ));
    	exportValuesMap.put("oil_products_net_imports_TJ", valueToString(oil_products_net_imports_TJ));
    	exportValuesMap.put("electricity_imports_TJ", valueToString(electricity_imports_TJ));
    	exportValuesMap.put("electricity_exports_TJ", valueToString(electricity_exports_TJ));
    	exportValuesMap.put("hydrogen_imports_TJ", valueToString(hydrogen_imports_TJ));
    	exportValuesMap.put("hydrogen_exports_TJ", valueToString(hydrogen_exports_TJ));
    	exportValuesMap.put("electricity_grid_capacity_import_kW", valueToString(electricity_grid_capacity_import_kW));
    	exportValuesMap.put("electricity_grid_capacity_export_kW", valueToString(electricity_grid_capacity_export_kW));
    	exportValuesMap.put("heat_grid_capacity_kW", valueToString(heat_grid_capacity_kW));
    	exportValuesMap.put("pv_rooftop_households_kWp", valueToString(pv_rooftop_households_kWp));
    	exportValuesMap.put("pv_rooftop_large_scale_kWp", valueToString(pv_rooftop_large_scale_kWp));
    	exportValuesMap.put("wind_on_land_kW", valueToString(wind_on_land_kW));
    	exportValuesMap.put("home_battery_power_kW", valueToString(home_battery_power_kW));
    	exportValuesMap.put("home_battery_capacity_kWh", valueToString(home_battery_capacity_kWh));
    	exportValuesMap.put("grid_battery_power_kW", valueToString(grid_battery_power_kW));
    	exportValuesMap.put("grid_battery_capacity_kWh", valueToString(grid_battery_capacity_kWh));
    	exportValuesMap.put("heat_savings_households", valueToString(heat_savings_households));
    	exportValuesMap.put("electricity_savings_households", valueToString(electricity_savings_households));
    	exportValuesMap.put("mobility_kilometers_savings_households", valueToString(mobility_kilometers_savings_households));
    	exportValuesMap.put("heat_supply_households_share_gas_boilers", valueToString(heat_supply_households_share_gas_boilers));
    	exportValuesMap.put("heat_supply_households_share_all_electric_heat_pump", valueToString(heat_supply_households_share_all_electric_heat_pump));
    	exportValuesMap.put("heat_supply_households_share_hybrid_heat_pump", valueToString(heat_supply_households_share_hybrid_heat_pump));
    	exportValuesMap.put("heat_supply_households_share_district_heating", valueToString(heat_supply_households_share_district_heating));
    	exportValuesMap.put("heat_supply_households_share_low_temp_district_heating", valueToString(heat_supply_households_share_low_temp_district_heating));
    	exportValuesMap.put("heat_supply_utility_share_gas_boilers", valueToString(heat_supply_utility_share_gas_boilers));
    	exportValuesMap.put("heat_supply_utility_share_all_electric_heat_pump", valueToString(heat_supply_utility_share_all_electric_heat_pump));
    	exportValuesMap.put("heat_supply_utility_share_hybrid_heat_pump", valueToString(heat_supply_utility_share_hybrid_heat_pump));
    	exportValuesMap.put("heat_supply_utility_share_district_heating", valueToString(heat_supply_utility_share_district_heating));
    	exportValuesMap.put("heat_supply_utility_share_low_temp_district_heating", valueToString(heat_supply_utility_share_low_temp_district_heating));
    	exportValuesMap.put("heat_supply_agriculture_share_gas_boilers", valueToString(heat_supply_agriculture_share_gas_boilers));
    	exportValuesMap.put("heat_supply_agriculture_share_all_electric_heat_pump", valueToString(heat_supply_agriculture_share_all_electric_heat_pump));
    	exportValuesMap.put("heat_supply_agriculture_share_hybrid_heat_pump", valueToString(heat_supply_agriculture_share_hybrid_heat_pump));
    	exportValuesMap.put("heat_supply_agriculture_share_district_heating", valueToString(heat_supply_agriculture_share_district_heating));
    	exportValuesMap.put("heat_supply_industry_share_gas_boilers", valueToString(heat_supply_industry_share_gas_boilers));
    	exportValuesMap.put("heat_supply_industry_share_all_electric_heat_pump", valueToString(heat_supply_industry_share_all_electric_heat_pump));
    	exportValuesMap.put("heat_supply_industry_share_hybrid_heat_pump", valueToString(heat_supply_industry_share_hybrid_heat_pump));
    	exportValuesMap.put("heat_supply_industry_share_district_heating", valueToString(heat_supply_industry_share_district_heating));
    	exportValuesMap.put("heat_supply_industry_share_hydrogen_boilers", valueToString(heat_supply_industry_share_hydrogen_boilers));
    	exportValuesMap.put("cars_share_electric", valueToString(cars_share_electric));
    	exportValuesMap.put("cars_share_fossil_fuels", valueToString(cars_share_fossil_fuels));
    	exportValuesMap.put("cars_share_hybrid", valueToString(cars_share_hybrid));
    	exportValuesMap.put("vans_share_electric", valueToString(vans_share_electric));
    	exportValuesMap.put("vans_share_fossil_fuels", valueToString(vans_share_fossil_fuels));
    	exportValuesMap.put("vans_share_hybrid", valueToString(vans_share_hybrid));
    	exportValuesMap.put("vans_share_hydrogen", valueToString(vans_share_hydrogen));
    	exportValuesMap.put("trucks_share_electric", valueToString(trucks_share_electric));
    	exportValuesMap.put("trucks_share_fossil_fuels", valueToString(trucks_share_fossil_fuels));
    	exportValuesMap.put("trucks_share_hybrid", valueToString(trucks_share_hybrid));
    	exportValuesMap.put("trucks_share_hydrogen", valueToString(trucks_share_hydrogen));
    	exportValuesMap.put("charging_strategy_electric_vehicles", valueToString(charging_strategy_electric_vehicles));
    	exportValuesMap.put("charging_strategy_home_batteries", valueToString(charging_strategy_home_batteries));
    	exportValuesMap.put("Charging_strategy_grid_batteries", valueToString(Charging_strategy_grid_batteries));
    	exportValuesMap.put("heat_demand_growth_households", valueToString(heat_demand_growth_households));
    	exportValuesMap.put("heat_demand_growth_utility", valueToString(heat_demand_growth_utility));
    	exportValuesMap.put("heat_demand_growth_industry", valueToString(heat_demand_growth_industry));
    	exportValuesMap.put("heat_savings_utility", valueToString(heat_savings_utility));
    	exportValuesMap.put("heat_savings_industry", valueToString(heat_savings_industry));
    	exportValuesMap.put("electricity_savings_utility", valueToString(electricity_savings_utility));
    	exportValuesMap.put("hybrid_heat_pump_cop_threshold", valueToString(hybrid_heat_pump_cop_threshold));
    	exportValuesMap.put("hybrid_heat_pump_gas_below_degC", valueToString(hybrid_heat_pump_gas_below_degC));
    	exportValuesMap.put("heat_pump_output_temperature_degC", valueToString(heat_pump_output_temperature_degC));
    	exportValuesMap.put("electricity_storage_losses_TJ", valueToString(electricity_storage_losses_TJ));
    	exportValuesMap.put("electricity_grid_losses_TJ", valueToString(electricity_grid_losses_TJ));
    	exportValuesMap.put("electricity_curtailment_TJ", valueToString(electricity_curtailment_TJ));
    	exportValuesMap.put("heat_network_losses_TJ", valueToString(heat_network_losses_TJ));
    	exportValuesMap.put("gas_boiler_losses_TJ", valueToString(gas_boiler_losses_TJ));
    	exportValuesMap.put("hydrogen_boiler_losses_TJ", valueToString(hydrogen_boiler_losses_TJ));
    	return exportValuesMap;
    }
    
    public static LinkedHashMap<String, Integer> getExportRowNumberMap() {// Row number of where the value should be placed. (Table starting offset will be added to this!).
		LinkedHashMap<String, Integer> exportRowNumberMap = new LinkedHashMap<>();
		exportRowNumberMap.put("final_demand_from_industry_PJ", 3);
		exportRowNumberMap.put("final_demand_from_households_PJ", 4);
		exportRowNumberMap.put("final_demand_from_buildings_PJ", 5);
		exportRowNumberMap.put("final_demand_from_transport_PJ", 6);
		exportRowNumberMap.put("final_demand_from_agriculture_PJ", 7);
		exportRowNumberMap.put("final_demand_from_energy_sector_PJ", 8);
		exportRowNumberMap.put("final_demand_from_other_sector_PJ", 9);
		exportRowNumberMap.put("final_demand_of_electricity_in_households_TJ", 14);
		exportRowNumberMap.put("final_demand_of_heat_from_heat_network_in_households_TJ", 16);
		exportRowNumberMap.put("final_demand_of_natural_gas_in_households_TJ", 17);
		exportRowNumberMap.put("final_demand_of_green_gas_in_households_TJ", 18);
		exportRowNumberMap.put("final_demand_of_electricity_PJ", 25);
		exportRowNumberMap.put("final_demand_of_heat_from_heat_network_PJ", 27);
		exportRowNumberMap.put("final_demand_of_hydrogen_PJ", 28);
		exportRowNumberMap.put("final_demand_of_natural_gas_PJ", 29);
		exportRowNumberMap.put("final_demand_of_green_gas_PJ", 30);
		exportRowNumberMap.put("final_demand_of_oil_and_derivatives_PJ", 31);
		exportRowNumberMap.put("final_demand_of_ambient_energy_PJ", 33);
		exportRowNumberMap.put("final_demand_of_electricity_in_transport_TJ", 38);
		exportRowNumberMap.put("final_demand_of_oil_and_derivatives_in_transport_TJ", 42);
		exportRowNumberMap.put("final_demand_of_hydrogen_in_transport_TJ", 43);
		exportRowNumberMap.put("electricity_produced_from_solar_TJ", 48);
		exportRowNumberMap.put("electricity_produced_from_wind_TJ", 49);
		exportRowNumberMap.put("land_use_solar_wind_solar_pv_households_electricity_output_TJ", 50);
		exportRowNumberMap.put("land_use_solar_wind_solar_pv_buildings_electricity_output_TJ", 51);
		exportRowNumberMap.put("land_use_solar_wind_solar_pv_plants_onshore_electricity_output_TJ", 52);
		exportRowNumberMap.put("land_use_solar_wind_wind_inland_large_electricity_output_TJ", 53);
		exportRowNumberMap.put("natural_gas_net_imports_TJ", 60);
		exportRowNumberMap.put("green_gas_net_imports_TJ", 61);
		exportRowNumberMap.put("green_gas_net_exports_TJ", 62);
		exportRowNumberMap.put("electricity_net_imports_TJ", 68);
		exportRowNumberMap.put("hydrogen_net_imports_TJ", 69);
		exportRowNumberMap.put("natural_gas_net_imports_2_TJ", 70);
		exportRowNumberMap.put("oil_products_net_imports_TJ", 71);
		exportRowNumberMap.put("electricity_imports_TJ", 75);
		exportRowNumberMap.put("electricity_exports_TJ", 76);
		exportRowNumberMap.put("hydrogen_imports_TJ", 77);
		exportRowNumberMap.put("hydrogen_exports_TJ", 78);
		exportRowNumberMap.put("electricity_grid_capacity_import_kW", 81);
		exportRowNumberMap.put("electricity_grid_capacity_export_kW", 82);
		exportRowNumberMap.put("heat_grid_capacity_kW", 83);
		exportRowNumberMap.put("pv_rooftop_households_kWp", 85);
		exportRowNumberMap.put("pv_rooftop_large_scale_kWp", 86);
		exportRowNumberMap.put("wind_on_land_kW", 87);
		exportRowNumberMap.put("home_battery_power_kW", 89);
		exportRowNumberMap.put("home_battery_capacity_kWh", 90);
		exportRowNumberMap.put("grid_battery_power_kW", 91);
		exportRowNumberMap.put("grid_battery_capacity_kWh", 92);
		exportRowNumberMap.put("heat_savings_households", 94);
		exportRowNumberMap.put("electricity_savings_households", 95);
		exportRowNumberMap.put("mobility_kilometers_savings_households", 96);
		exportRowNumberMap.put("heat_supply_households_share_gas_boilers", 98);
		exportRowNumberMap.put("heat_supply_households_share_all_electric_heat_pump", 99);
		exportRowNumberMap.put("heat_supply_households_share_hybrid_heat_pump", 100);
		exportRowNumberMap.put("heat_supply_households_share_district_heating", 101);
		exportRowNumberMap.put("heat_supply_households_share_low_temp_district_heating", 102);
		exportRowNumberMap.put("heat_supply_utility_share_gas_boilers", 104);
		exportRowNumberMap.put("heat_supply_utility_share_all_electric_heat_pump", 105);
		exportRowNumberMap.put("heat_supply_utility_share_hybrid_heat_pump", 106);
		exportRowNumberMap.put("heat_supply_utility_share_district_heating", 107);
		exportRowNumberMap.put("heat_supply_utility_share_low_temp_district_heating", 108);
		exportRowNumberMap.put("heat_supply_agriculture_share_gas_boilers", 110);
		exportRowNumberMap.put("heat_supply_agriculture_share_all_electric_heat_pump", 111);
		exportRowNumberMap.put("heat_supply_agriculture_share_hybrid_heat_pump", 112);
		exportRowNumberMap.put("heat_supply_agriculture_share_district_heating", 113);
		exportRowNumberMap.put("heat_supply_industry_share_gas_boilers", 115);
		exportRowNumberMap.put("heat_supply_industry_share_all_electric_heat_pump", 116);
		exportRowNumberMap.put("heat_supply_industry_share_hybrid_heat_pump", 117);
		exportRowNumberMap.put("heat_supply_industry_share_district_heating", 118);
		exportRowNumberMap.put("heat_supply_industry_share_hydrogen_boilers", 119);
		exportRowNumberMap.put("cars_share_electric", 121);
		exportRowNumberMap.put("cars_share_fossil_fuels", 122);
		exportRowNumberMap.put("cars_share_hybrid", 123);
		exportRowNumberMap.put("vans_share_electric", 125);
		exportRowNumberMap.put("vans_share_fossil_fuels", 126);
		exportRowNumberMap.put("vans_share_hybrid", 127);
		exportRowNumberMap.put("vans_share_hydrogen", 128);
		exportRowNumberMap.put("trucks_share_electric", 130);
		exportRowNumberMap.put("trucks_share_fossil_fuels", 131);
		exportRowNumberMap.put("trucks_share_hybrid", 132);
		exportRowNumberMap.put("trucks_share_hydrogen", 133);
		exportRowNumberMap.put("charging_strategy_electric_vehicles", 135);
		exportRowNumberMap.put("charging_strategy_home_batteries", 136);
		exportRowNumberMap.put("Charging_strategy_grid_batteries", 137);
		exportRowNumberMap.put("final_demand_of_electricity_ict_TJ", 138);
		exportRowNumberMap.put("heat_demand_growth_households", 140);
		exportRowNumberMap.put("heat_demand_growth_utility", 141);
		exportRowNumberMap.put("heat_demand_growth_industry", 142);
		exportRowNumberMap.put("heat_savings_utility", 143);
		exportRowNumberMap.put("heat_savings_industry", 144);
		exportRowNumberMap.put("electricity_savings_utility", 145);
		exportRowNumberMap.put("hybrid_heat_pump_cop_threshold", 146);
		exportRowNumberMap.put("hybrid_heat_pump_gas_below_degC", 147);
		exportRowNumberMap.put("heat_pump_output_temperature_degC", 148);
		exportRowNumberMap.put("electricity_used_for_cooling_in_households_TJ", 149);
		exportRowNumberMap.put("electricity_used_for_cooling_in_buildings_TJ", 150);
		exportRowNumberMap.put("electricity_storage_losses_TJ", 153);
		exportRowNumberMap.put("electricity_grid_losses_TJ", 154);
		exportRowNumberMap.put("electricity_curtailment_TJ", 155);
		exportRowNumberMap.put("heat_network_losses_TJ", 156);
		exportRowNumberMap.put("gas_boiler_losses_TJ", 157);
		exportRowNumberMap.put("hydrogen_boiler_losses_TJ", 158);
		return exportRowNumberMap;
	}
    
    public record ExportRowLabel(String etmKey, String luxName, String label, String unit, boolean heading) {
    }

    public static LinkedHashMap<Integer, ExportRowLabel> getExportRowLabelMap() {
        LinkedHashMap<Integer, ExportRowLabel> exportRowLabelMap = new LinkedHashMap<>();
        exportRowLabelMap.put(1, new ExportRowLabel(null, null, null, "unit", false));
        exportRowLabelMap.put(2, new ExportRowLabel("In ETM", "In Lux", "Eindverbruik per sector", null, true));
        exportRowLabelMap.put(3, new ExportRowLabel("final_demand_from_industry_energetic", "final_demand_from_industry", "Industrie", "PJ", false));
        exportRowLabelMap.put(4, new ExportRowLabel("final_demand_from_households_energetic", "final_demand_from_households", "Huishoudens", "PJ", false));
        exportRowLabelMap.put(5, new ExportRowLabel("final_demand_from_buildings_energetic", "final_demand_from_buildings", "Gebouwen", "PJ", false));
        exportRowLabelMap.put(6, new ExportRowLabel("final_demand_from_transport_energetic", "final_demand_from_transport", "Transport", "PJ", false));
        exportRowLabelMap.put(7, new ExportRowLabel("final_demand_from_agriculture_energetic", "final_demand_from_agriculture", "Land- en tuinbouw", "PJ", false));
        exportRowLabelMap.put(8, new ExportRowLabel("final_demand_from_energy_sector_energetic", "final_demand_from_energy_sector", null, "PJ", false));
        exportRowLabelMap.put(9, new ExportRowLabel("final_demand_from_other_sector_energetic", "final_demand_from_other_sector", null, "PJ", false));
        exportRowLabelMap.put(10, new ExportRowLabel(null, null, "Totaal", "PJ", false));
        exportRowLabelMap.put(12, new ExportRowLabel(null, null, "Eindgebruik energie huishoudens", null, true));
        exportRowLabelMap.put(13, new ExportRowLabel("final_demand_of_biomass_products_in_households_energetic", null, "Biomassa", "TJ", false));
        exportRowLabelMap.put(14, new ExportRowLabel("final_demand_of_electricity_in_households_energetic", "final_demand_of_electricity_in_households", "Elektriciteit", "TJ", false));
        exportRowLabelMap.put(15, new ExportRowLabel("final_demand_of_geothermal_in_households_energetic", null, "Geothermie", "TJ", false));
        exportRowLabelMap.put(16, new ExportRowLabel("final_demand_of_heat_in_households_energetic", "final_demand_of_heat_from_heat_network_in_households", "Warmte", "TJ", false));
        exportRowLabelMap.put(17, new ExportRowLabel("final_demand_of_natural_gas_and_derivatives_in_households_energetic", "final_demand_of_natural_gas_in_households", "Netwerkgas", "TJ", false));
        exportRowLabelMap.put(18, new ExportRowLabel("final_demand_of_oil_and_derivatives_in_households_energetic", "final_demand_of_green_gas_in_households", "Olie", "TJ", false));
        exportRowLabelMap.put(19, new ExportRowLabel("final_demand_of_hydrogen_in_households_energetic", null, "Waterstof", "TJ", false));
        exportRowLabelMap.put(20, new ExportRowLabel("final_demand_of_solar_in_households_energetic", null, "Zonthermie", "TJ", false));
        exportRowLabelMap.put(21, new ExportRowLabel(null, null, "Totaal", "TJ", false));
        exportRowLabelMap.put(23, new ExportRowLabel(null, null, "Eindgebruik per drager", null, true));
        exportRowLabelMap.put(24, new ExportRowLabel("final_demand_of_biomass_products_energetic", null, "Biomassa", "PJ", false));
        exportRowLabelMap.put(25, new ExportRowLabel("final_demand_of_electricity_energetic", "final_demand_of_electricity", "Elektriciteit", "PJ", false));
        exportRowLabelMap.put(26, new ExportRowLabel("final_demand_of_geothermal_energetic", null, "Geothermie", "PJ", false));
        exportRowLabelMap.put(27, new ExportRowLabel("final_demand_of_heat_energetic", "final_demand_of_heat_from_heat_network", "Warmte", "PJ", false));
        exportRowLabelMap.put(28, new ExportRowLabel("final_demand_of_hydrogen_energetic", "final_demand_of_hydrogen", "Waterstof", "PJ", false));
        exportRowLabelMap.put(29, new ExportRowLabel("final_demand_of_natural_gas_and_derivatives_energetic", "final_demand_of_natural_gas", "Netwerkgas", "PJ", false));
        exportRowLabelMap.put(30, new ExportRowLabel("final_demand_of_oil_and_derivatives_energetic", "final_demand_of_green_gas", "Olie", "PJ", false));
        exportRowLabelMap.put(31, new ExportRowLabel("final_demand_of_solar_energetic", "final_demand_of_oil_and_derivatives", "Zon", "PJ", false));
        exportRowLabelMap.put(32, new ExportRowLabel("final_demand_of_waste_mix_energetic", null, "Afval", "PJ", false));
        exportRowLabelMap.put(33, new ExportRowLabel("final_demand_of_ambient_energetic", "final_demand_of_ambient_energy", "Omgeving", "PJ", false));
        exportRowLabelMap.put(34, new ExportRowLabel(null, null, "Totaal", "PJ", false));
        exportRowLabelMap.put(36, new ExportRowLabel(null, null, "Brandstofgebruik in transport", null, true));
        exportRowLabelMap.put(37, new ExportRowLabel("final_demand_of_biomass_products_in_transport_energetic", null, "Biomassa", "TJ", false));
        exportRowLabelMap.put(38, new ExportRowLabel("final_demand_of_electricity_in_transport_energetic", "final_demand_of_electricity_in_transport", "Elektriciteit", "TJ", false));
        exportRowLabelMap.put(39, new ExportRowLabel("final_demand_of_geothermal_in_transport_energetic", null, "Geothermie", "TJ", false));
        exportRowLabelMap.put(40, new ExportRowLabel("final_demand_of_heat_in_transport_energetic", null, "Warmte", "TJ", false));
        exportRowLabelMap.put(41, new ExportRowLabel("final_demand_of_natural_gas_and_derivatives_in_transport_energetic", null, "Aardgas", "TJ", false));
        exportRowLabelMap.put(42, new ExportRowLabel("final_demand_of_oil_and_derivatives_in_transport_energetic", "final_demand_of_oil_and_derivatives_in_transport", "Olie", "TJ", false));
        exportRowLabelMap.put(43, new ExportRowLabel("final_demand_of_hydrogen_in_transport_energetic", "final_demand_of_hydrogen_in_transport", "Waterstof", "TJ", false));
        exportRowLabelMap.put(44, new ExportRowLabel("final_demand_of_solar_in_transport_energetic", null, "Zon", "TJ", false));
        exportRowLabelMap.put(45, new ExportRowLabel(null, null, "totaal", "TJ", false));
        exportRowLabelMap.put(47, new ExportRowLabel(null, null, "Duurzame elektriciteitsproductie", null, true));
        exportRowLabelMap.put(48, new ExportRowLabel("electricity_produced_from_solar", "electricity_produced_from_solar", "Zon", "TJ", false));
        exportRowLabelMap.put(49, new ExportRowLabel("electricity_produced_from_wind", "electricity_produced_from_wind", "Wind", "TJ", false));
        exportRowLabelMap.put(50, new ExportRowLabel("land_use_solar_wind_solar_pv_households_electricity_output", "land_use_solar_wind_solar_pv_households_electricity_output", "Zon op dak huishoudens", "TJ", false));
        exportRowLabelMap.put(51, new ExportRowLabel("land_use_solar_wind_solar_pv_buildings_electricity_output", "land_use_solar_wind_solar_pv_buildings_electricity_output", "Zon op dak gebouwen", "TJ", false));
        exportRowLabelMap.put(52, new ExportRowLabel("land_use_solar_wind_solar_pv_plants_onshore_electricity_output", "land_use_solar_wind_solar_pv_plants_onshore_electricity_output", "Zon op land", "TJ", false));
        exportRowLabelMap.put(53, new ExportRowLabel("land_use_solar_wind_wind_inland_large_electricity_output", "land_use_solar_wind_wind_inland_large_electricity_output", "Wind op land", "TJ", false));
        exportRowLabelMap.put(54, new ExportRowLabel(null, null, "Totaal", "TJ", false));
        exportRowLabelMap.put(55, new ExportRowLabel(null, null, "Omrekenfactor", null, false));
        exportRowLabelMap.put(56, new ExportRowLabel(null, null, "GWh -> TJ", null, false));
        exportRowLabelMap.put(57, new ExportRowLabel(null, null, "3.6", null, false));
        exportRowLabelMap.put(59, new ExportRowLabel(null, null, "Groen gas in gasnet", null, true));
        exportRowLabelMap.put(60, new ExportRowLabel("natural_gas_in_future_energy_net_imports", "natural_gas_net_imports", "Aardgas", "TJ", false));
        exportRowLabelMap.put(61, new ExportRowLabel("greengas_network_gas_output", "green_gas_net_imports", "Groen gas", "TJ", false));
        exportRowLabelMap.put(62, new ExportRowLabel(null, "green_gas_net_exports", "Totaal", null, false));
        exportRowLabelMap.put(66, new ExportRowLabel(null, null, "Import", null, true));
        exportRowLabelMap.put(67, new ExportRowLabel("biomass_products_in_future_energy_net_imports", null, "Biomassa", "TJ", false));
        exportRowLabelMap.put(68, new ExportRowLabel("electricity_in_future_energy_net_imports", "electricity_net_imports", "Elektriciteit", "TJ", false));
        exportRowLabelMap.put(69, new ExportRowLabel("hydrogen_in_future_energy_net_imports", "hydrogen_net_imports", "Waterstof", "TJ", false));
        exportRowLabelMap.put(70, new ExportRowLabel("natural_gas_in_future_energy_net_imports", "natural_gas_net_imports", "Aardgas", "TJ", false));
        exportRowLabelMap.put(71, new ExportRowLabel("oil_products_in_future_energy_net_imports", "oil_products_net_imports", "Olie", "TJ", false));
        exportRowLabelMap.put(73, new ExportRowLabel("import_of_biomass_products", null, "Import biomassa", "TJ", false));
        exportRowLabelMap.put(74, new ExportRowLabel("biomass_products_in_future_energy_exports", null, "Export biomassa", "TJ", false));
        exportRowLabelMap.put(75, new ExportRowLabel("electricity_in_future_energy_imports", "electricity_imports", "Import", "TJ", false));
        exportRowLabelMap.put(76, new ExportRowLabel("electricity_in_future_energy_exports", "electricity_exports", "Export", "TJ", false));
        exportRowLabelMap.put(77, new ExportRowLabel("hydrogen_in_future_energy_imports", "hydrogen_imports", "Import waterstof", "TJ", false));
        exportRowLabelMap.put(78, new ExportRowLabel("hydrogen_in_future_energy_exports", "hydrogen_exports", "Export waterstof", "TJ", false));
        exportRowLabelMap.put(81, new ExportRowLabel(null, "electricity_grid_capacity_import", null, "kW", false));
        exportRowLabelMap.put(82, new ExportRowLabel(null, "electricity_grid_capacity_export", null, "kW", false));
        exportRowLabelMap.put(83, new ExportRowLabel(null, "heat_grid_capacity", null, "kW", false));
        exportRowLabelMap.put(85, new ExportRowLabel(null, "pv_rooftop_households", null, "kWp", false));
        exportRowLabelMap.put(86, new ExportRowLabel(null, "pv_rooftop_large_scale", null, "kWp", false));
        exportRowLabelMap.put(87, new ExportRowLabel(null, "wind_on_land", null, "kW", false));
        exportRowLabelMap.put(89, new ExportRowLabel(null, "home_battery_power", null, "kW", false));
        exportRowLabelMap.put(90, new ExportRowLabel(null, "home_battery_capacity", null, "kWh", false));
        exportRowLabelMap.put(91, new ExportRowLabel(null, "grid_battery_power", null, "kW", false));
        exportRowLabelMap.put(92, new ExportRowLabel(null, "grid_battery_capacity", null, "kWh", false));
        exportRowLabelMap.put(94, new ExportRowLabel(null, "heat_savings_households", null, null, false));
        exportRowLabelMap.put(95, new ExportRowLabel(null, "electricity_savings_households", null, null, false));
        exportRowLabelMap.put(96, new ExportRowLabel(null, "mobility_kilometers_savings_households", null, null, false));
        exportRowLabelMap.put(98, new ExportRowLabel(null, "heat_supply_households_share_gas_boilers", null, null, false));
        exportRowLabelMap.put(99, new ExportRowLabel(null, "heat_supply_households_share_all_electric_heat_pump", null, null, false));
        exportRowLabelMap.put(100, new ExportRowLabel(null, "heat_supply_households_share_hybrid_heat_pump", null, null, false));
        exportRowLabelMap.put(101, new ExportRowLabel(null, "heat_supply_households_share_district_heating", null, null, false));
        exportRowLabelMap.put(102, new ExportRowLabel(null, "heat_supply_households_share_low_temp_district_heating", null, null, false));
        exportRowLabelMap.put(104, new ExportRowLabel(null, "heat_supply_utility_share_gas_boilers", null, null, false));
        exportRowLabelMap.put(105, new ExportRowLabel(null, "heat_supply_utility_share_all_electric_heat_pump", null, null, false));
        exportRowLabelMap.put(106, new ExportRowLabel(null, "heat_supply_utility_share_hybrid_heat_pump", null, null, false));
        exportRowLabelMap.put(107, new ExportRowLabel(null, "heat_supply_utility_share_district_heating", null, null, false));
        exportRowLabelMap.put(108, new ExportRowLabel(null, "heat_supply_utility_share_low_temp_district_heating", null, null, false));
        exportRowLabelMap.put(110, new ExportRowLabel(null, "heat_supply_agriculture_share_gas_boilers", null, null, false));
        exportRowLabelMap.put(111, new ExportRowLabel(null, "heat_supply_agriculture_share_all_electric_heat_pump", null, null, false));
        exportRowLabelMap.put(112, new ExportRowLabel(null, "heat_supply_agriculture_share_hybrid_heat_pump", null, null, false));
        exportRowLabelMap.put(113, new ExportRowLabel(null, "heat_supply_agriculture_share_district_heating", null, null, false));
        exportRowLabelMap.put(115, new ExportRowLabel(null, "heat_supply_industry_share_gas_boilers", null, null, false));
        exportRowLabelMap.put(116, new ExportRowLabel(null, "heat_supply_industry_share_all_electric_heat_pump", null, null, false));
        exportRowLabelMap.put(117, new ExportRowLabel(null, "heat_supply_industry_share_hybrid_heat_pump", null, null, false));
        exportRowLabelMap.put(118, new ExportRowLabel(null, "heat_supply_industry_share_district_heating", null, null, false));
        exportRowLabelMap.put(119, new ExportRowLabel(null, "heat_supply_industry_share_hydrogen_boilers", null, null, false));
        exportRowLabelMap.put(121, new ExportRowLabel(null, "cars_share_electric", null, null, false));
        exportRowLabelMap.put(122, new ExportRowLabel(null, "cars_share_fossil_fuels", null, null, false));
        exportRowLabelMap.put(123, new ExportRowLabel(null, "cars_share_hybrid", null, null, false));
        exportRowLabelMap.put(125, new ExportRowLabel(null, "vans_share_electric", null, null, false));
        exportRowLabelMap.put(126, new ExportRowLabel(null, "vans_share_fossil_fuels", null, null, false));
        exportRowLabelMap.put(127, new ExportRowLabel(null, "vans_share_hybrid", null, null, false));
        exportRowLabelMap.put(128, new ExportRowLabel(null, "vans_share_hydrogen", null, null, false));
        exportRowLabelMap.put(130, new ExportRowLabel(null, "trucks_share_electric", null, null, false));
        exportRowLabelMap.put(131, new ExportRowLabel(null, "trucks_share_fossil_fuels", null, null, false));
        exportRowLabelMap.put(132, new ExportRowLabel(null, "trucks_share_hybrid", null, null, false));
        exportRowLabelMap.put(133, new ExportRowLabel(null, "trucks_share_hydrogen", null, null, false));
        exportRowLabelMap.put(135, new ExportRowLabel(null, "charging_strategy_electric_vehicles", null, null, false));
        exportRowLabelMap.put(136, new ExportRowLabel(null, "charging_strategy_home_batteries", null, null, false));
        exportRowLabelMap.put(137, new ExportRowLabel(null, "Charging_strategy_grid_batteries", null, null, false));
        exportRowLabelMap.put(138, new ExportRowLabel(null, "final_demand_of_electricity_ict", null, "TJ", false));
        exportRowLabelMap.put(140, new ExportRowLabel(null, "heat_demand_growth_households", null, "fr", false));
        exportRowLabelMap.put(141, new ExportRowLabel(null, "heat_demand_growth_utility", null, "fr", false));
        exportRowLabelMap.put(142, new ExportRowLabel(null, "heat_demand_growth_industry", null, "fr", false));
        exportRowLabelMap.put(143, new ExportRowLabel(null, "heat_savings_utility", null, null, false));
        exportRowLabelMap.put(144, new ExportRowLabel(null, "heat_savings_industry", null, null, false));
        exportRowLabelMap.put(145, new ExportRowLabel(null, "electricity_savings_utility", null, null, false));
        exportRowLabelMap.put(146, new ExportRowLabel(null, "hybrid_heat_pump_cop_threshold", null, "COP", false));
        exportRowLabelMap.put(147, new ExportRowLabel(null, "hybrid_heat_pump_gas_below_degC", null, "degC", false));
        exportRowLabelMap.put(148, new ExportRowLabel(null, "heat_pump_output_temperature_degC", null, "degC", false));
        exportRowLabelMap.put(149, new ExportRowLabel("electricity_used_for_cooling_in_households", "electricity_used_for_cooling_in_households", "Waarvan koeling huishoudens", "TJ", false));
        exportRowLabelMap.put(150, new ExportRowLabel("electricity_used_for_cooling_in_buildings", "electricity_used_for_cooling_in_buildings", "Waarvan koeling gebouwen", "TJ", false));
        exportRowLabelMap.put(152, new ExportRowLabel(null, null, "Verliezen", null, true));
        exportRowLabelMap.put(153, new ExportRowLabel("electricity_storage_losses", "electricity_storage_losses", "Elektriciteit: batterijen", "TJ", false));
        exportRowLabelMap.put(154, new ExportRowLabel("electricity_distribution_losses", "electricity_grid_losses", "Elektriciteit: net", "TJ", false));
        exportRowLabelMap.put(155, new ExportRowLabel(null, "electricity_curtailment", "Elektriciteit: aftopping", "TJ", false));
        exportRowLabelMap.put(156, new ExportRowLabel(null, "heat_network_losses", "Warmte: warmtenet", "TJ", false));
        exportRowLabelMap.put(157, new ExportRowLabel(null, "gas_boiler_losses", "Aardgas: ketels (zit in eindgebruik)", "TJ", false));
        exportRowLabelMap.put(158, new ExportRowLabel(null, "hydrogen_boiler_losses", "Waterstof: ketels (zit in eindgebruik)", "TJ", false));
        return exportRowLabelMap;
    }

    private String valueToString(Double value) {
    	if(value != null) {
    		return String.valueOf(roundToDecimal(value, nrOfDecimalsForValues));
    	}
    	else {
    		return "ONBEKEND";
    	}
    }
    private String valueToString(OL_ChargingAttitude chargingAttitude) {
    	if(chargingAttitude != null) {
    		return chargingAttitude.toString();
    	}
    	else {
    		return "ONBEKEND";
    	}
    }
    private String valueToString(OL_BatteryOperationMode batteryMode) {
    	if(batteryMode != null) {
    		return batteryMode.toString();
    	}
    	else {
    		return "ONBEKEND";
    	}
    }
	@Override
	public String toString() {
		return super.toString();
	}
}
