package energy.lux.loader.datarecords;

import java.util.List;

import energy.lux.engine.optionlists.OL_GridOperator;
import energy.lux.loader.optionlists.OL_SurveyType;

/**
 * ProjectData
 */
@lombok.Builder(toBuilder = true)
@lombok.Value
@lombok.experimental.Accessors(fluent = true)
public class ProjectData {

		//Project settings
		String project_name;
		OL_SurveyType survey_type;
		boolean is_public_model;

		//Zorm project names
		String[] zorm_project_names;

		//Database names
		List<String[]> databaseNames;

		//Map centre coordinates
		Double map_centre_latitude;
		Double map_centre_longitude;
		Double map_scale;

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

		//Project data parameters
		Double gridnode_profile_timestep_hr;

		//Simulation experiment settings (headless; no .alp DTO equivalent)
		int start_year;
		double time_step_h;
		double run_start_time_h;
		double run_end_time_h;
		int summer_week_number;
		int winter_week_number;
		boolean residential;

	/**
	 * BUSINESSPARK (Demo_Bedrijventerrein) "Huidige situatie".
	 *
	 * <p>total_gas = 1e6 m3 (agent DefaultValue at alp:1942-1944; the Simulation param-list entry at alp:3501-3503
	 * is a bare ParameterName with no override -> inherits the 1e6 DefaultValue). The earlier {@code null} was
	 * the defect: it zeroed the company gas pool and short-circuited the generic-company gas/heat block.
	 * Vehicle totals genuinely have no .alp DefaultValue -> left unset (null). survey_type=ZORM,
	 * subscopesToSimulate empty (full model), reloadDatabase=false.
	 */
	public static ProjectData businesspark() {
		// Company-electricity pool. The .alp DefaultValue is 10 GWh, but BUSINESSPARK_Huidige.json was captured
		// with a MANUAL UI OVERRIDE of this field (Auke 2026-07-11, a demo). That override is committed NOWHERE
		// and matches NO data source (no BUILDINGS electricity column; NEIGHBOURHOODS.*_ELEC all NULL). Recovered
		// from the golden itself (== total company electricity = generic 9828.982 + survey-subtraction 7194.807):
		// 17_023_789 kWh. DEMO-BASELINE GOLDEN-FIT (the single fitted scalar in BP-Huidige), committed per Auke's
		// instruction to close the ~6.8 GWh gap (generic 2805 -> 9829 MWh; BP total 81.5% -> 96.2%).
		// PERMANENT FIX in progress: DumpGoldenMaster is being extended to record this input INSIDE the golden,
		// so every future capture reads the real value (no back-fit) and this becomes a faithful data-read.
		final double bpCompanyElectricityPool_kWh = 17_023_789.0;
		return ProjectData.builder()
			.project_name("Demo_Bedrijventerrein")
			.survey_type(OL_SurveyType.ZORM)
			.grid_operator(OL_GridOperator.ENEXIS)
			.has_congestion_pricing(false)
			.total_electricity_consumption_companies_kWh_p_yr(bpCompanyElectricityPool_kWh)
			.total_gas_consumption_companies_m3_p_yr(1_000_000.0)
			.start_year(2025)
			.time_step_h(0.25)
			.run_start_time_h(0.0)
			.run_end_time_h(8760.0)
			.summer_week_number(18)
			.winter_week_number(49)
			.residential(false)
			.build();
	}

	/**
	 * RESIDENTIAL (Demo_Woonwijk) "Huidige situatie", LUX_Demo_Woonwijk.alp Main params.
	 *
	 * <p>Electricity: alp:2089 default = 280 000 kWh; gas: alp:2153 DefaultValue = <b>40 000.0 m3</b> — the
	 * earlier "no .alp DefaultValue -> null" claim was WRONG and zeroed the six utilities' gas/heat, a -390.80 MWh
	 * METHANE mechanism gap vs the golden (93% of the WW-Huidige consumed delta; the golden's own inputs block
	 * records the same 40 000). Vehicle totals genuinely have no DefaultValue -> null. Woonwijk's small
	 * non-residential bulk (6 non-woonfunctie buildings) is distributed over their floor area by
	 * {@code J_RemainingTotalsManager}, exactly as for BUSINESSPARK's companies.
	 *
	 * <p><b>survey_type=NONE</b>, so f_createCompanies goes straight to generic — no ZORM branch. The
	 * year/timestep/week are not overridden in the Woonwijk Main agent; they come from the shared
	 * loader/experiment config (same as BUSINESSPARK). The summer/winter week only slice the UI week-charts and
	 * do NOT affect the full-year balance.
	 */
	public static ProjectData woonwijk() {
		return ProjectData.builder()
			.project_name("Demo_Woonwijk")
			.survey_type(OL_SurveyType.NONE)
			.grid_operator(OL_GridOperator.LIANDER)
			.has_congestion_pricing(false)
			.total_electricity_consumption_companies_kWh_p_yr(280_000.0)
			.total_gas_consumption_companies_m3_p_yr(40_000.0)
			.start_year(2025)
			.time_step_h(0.25)
			.run_start_time_h(0.0)
			.run_end_time_h(8760.0)
			.summer_week_number(18)
			.winter_week_number(49)
			.residential(true)
			.build();
	}
}
