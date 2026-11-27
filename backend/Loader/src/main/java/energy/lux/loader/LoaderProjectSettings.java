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

		//Base path of the dataset this project loads, read by DataReader.readDatabase.
		Path dataPath;

		//Project specific actors
		OL_GridOperator grid_operator;
		Boolean has_congestion_pricing;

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
		double sim_duration_h = 8760; // (Rapid sim (and Live sim before loop) duration in hours since the start time h.
		@lombok.Builder.Default
		double time_step_h = 0.25; //Length of the simulation timestep in Hr
		@lombok.Builder.Default
		int summer_week_number = 18; //Week number of the year where data will be stored for to display a 'default' summerweek
		@lombok.Builder.Default
		int winter_week_number = 49; //Week number of the year where data will be stored for to display a 'default' winterweek

		//Profiles (db_profiles.xlsx)
		String profiles_sheet; // Sheet with the time-series profiles. Empty: profiles_<start_year>.
		@lombok.Builder.Default
		String electricity_price_profile = "day_ahead_price_eur_p_mwh"; // Price column the model starts with; a scenario can switch to another price column of the same sheet.
		@lombok.Builder.Default
		double cooling_share_households_fr = 0.0; // Share of cooling in the households' base electricity demand; 0: no cooling asset.
		@lombok.Builder.Default
		double cooling_share_services_fr = 0.0; // Share of cooling in the services' base electricity demand; 0: no cooling asset.

		//Simulation settings (Startup)
		boolean reload_database; // Reloads the excels into the project database
		List<String[]> databaseNames; // Database names that should be reloaded.
		boolean create_current_electricity_ea; // Create current Electric assets if a real electricity profile or total is present.
										//--> Put on 'false' to prevent electric assets from being made on top of real
										//electricity total or profile, to prevent wrong energy totals.
		boolean run_headless_at_startup;// Runs year simulation on starting of the model
		List<String> subscopesToSimulate;	// Selected subscopes to simulate (used for larger models that have memory/speed problems).

		boolean is_public_model; // Boolean used to control if the model should be ran in a public version mode. // Not functional yet!

		/** The db_profiles sheet this project reads: {@link #profiles_sheet}, or profiles_&lt;start_year&gt; when not set. */
		public String profilesSheetName() {
			return profiles_sheet != null && !profiles_sheet.isBlank() ? profiles_sheet : "profiles_" + start_year;
		}
}
