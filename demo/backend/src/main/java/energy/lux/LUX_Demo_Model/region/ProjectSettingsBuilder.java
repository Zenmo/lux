package energy.lux.LUX_Demo_Model.region;

import energy.lux.engine.optionlists.OL_GridOperator;
import energy.lux.uiservices.ProjectSettings;
import energy.lux.loader.optionlists.OL_SurveyType;
import energy.lux.uiservices.scenarios.I_Scenario;

import java.nio.file.Path;
import java.util.List;

public final class ProjectSettingsBuilder {

    private ProjectSettingsBuilder() {}

    public static ProjectSettings getProjectSettings() {
        return ProjectSettings.builder()
            .dataPath(Path.of("demo/backend/data/data_Demo_Regio/"))
            .project_name("Demo_Regio")
            .survey_type(OL_SurveyType.NONE)
            .grid_operator(OL_GridOperator.STEDIN)
            .has_congestion_pricing(false)
            .create_current_electricity_ea(false)
            .total_electricity_consumption_companies_kWh_p_yr(0.0)
            .total_gas_consumption_companies_m3_p_yr(0.0)
            .start_year(2023)
            .time_step_h(0.25)
            .run_start_time_h(0.0)
            .run_end_time_h(8760.0)
            .summer_week_number(18)
            .winter_week_number(49)
            .residential(false)
            .active_map_overlay_types(List.of("DEFAULT", "ELECTRICITY_CONSUMPTION", "PV_PRODUCTION", "GRID_NEIGHBOURS", "CONGESTION"))
            .projectScenarios(getProjectScenarios())
            .build();
    }

    private static List<I_Scenario> getProjectScenarios(){
        return List.of(

        );
    }
}
