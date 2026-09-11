package energy.lux.loader;

import java.nio.file.Path;
import java.util.List;

import energy.lux.engine.optionlists.OL_GridOperator;
import energy.lux.loader.optionlists.OL_SurveyType;

/**
 * Class that holds all project specific loader settings. Mandatory to build for each project.
 */
@lombok.experimental.SuperBuilder(toBuilder = true)
@lombok.Getter
@lombok.experimental.FieldDefaults(makeFinal = true, level = lombok.AccessLevel.PRIVATE)
@lombok.experimental.Accessors(fluent = true)
public abstract class LoaderProjectSettings {

		//Project settings
		String project_name;
		OL_SurveyType survey_type;

		//Zorm project names
		String[] zorm_project_names;

		// Base path of the HSQLDB dataset this project loads ("<...>/database/db", no extension). Read by
		// DataReader.readDatabase, which also derives the sibling data_Generic folder from it. Was a separate
		// Loader constructor argument until it moved here — a project and its dataset always travelled together.

		Path dataPath;

		//Project specific actors
		OL_GridOperator grid_operator;
		Boolean has_congestion_pricing;
		String energy_coop;
		String energy_supplier;

		//Project totals
		Double total_electricity_consumption_companies_kWh_p_yr;
		Double total_gas_consumption_companies_m3_p_yr;
		Double avg_electricity_consumption_house_kWh_p_yr;
		Double avg_gas_consumption_house_m3_p_yr;
		Double avg_number_of_cars_per_house;
		Integer total_cars_companies;
		Integer total_vans_companies;
		Integer total_trucks_companies;

		//Simulation settings (Time)
		@lombok.Builder.Default
		int start_year = 2025;
		@lombok.Builder.Default
		double run_start_time_h = 0.0;
		@lombok.Builder.Default
		double run_end_time_h = 8760.0;
		@lombok.Builder.Default
		double time_step_h = 0.25; //Length of the simulation timestep in Hr
		@lombok.Builder.Default
		int summer_week_number = 18; //Week number of the year where data will be stored for to display a 'default' summerweek
		@lombok.Builder.Default
		int winter_week_number = 49; //Week number of the year where data will be stored for to display a 'default' winterweek
		@lombok.Builder.Default
		double sim_duration_h = 8760; // (Rapid sim (and Live sim before loop) duration in hours since the start time h.
		// NOT WIRED YET: the loader builds J_TimeParameters from run_start_time_h/run_end_time_h below, which for
		// both demos say the same thing (0 -> 8760). Point the loader at start + sim_duration_h to make this live.

		//Simulation settings (Startup)
		boolean reload_database; // Reloads the excels into the project database
		List<String[]> databaseNames; // Database names that should be reloaded.
		boolean create_current_electricity_ea; // Create current Electric assets if a real electricity profile or total is present.
										//--> Put on 'false' to prevent electric assets from being made on top of real
										//electricity total or profile, to prevent wrong energy totals.
		boolean run_headless_at_startup;// Runs year simulation on starting of the model
		List<String> subscopesToSimulate;	// Selected subscopes to simulate (used for larger models that have memory/speed problems).

		boolean is_public_model; // Boolean used to control if the model should be ran in a public version mode. // Not functional yet!

		//Simulation experiment settings (TO be removed!)
		boolean residential;
}
