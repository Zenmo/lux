package energy.lux.LUX_Demo_Model.woonwijk;

import energy.lux.engine.optionlists.OL_GridOperator;
import energy.lux.loader.ProjectSettings;
import energy.lux.loader.optionlists.OL_SurveyType;
import energy.lux.loader.temporary.RepoRoot;

import java.nio.file.Path;
import java.util.List;

public final class ProjectSettingsBuilder {

    private ProjectSettingsBuilder() {}

    public static ProjectSettings getProjectSettings() {
        return ProjectSettings.builder()
            .dbBasePath(System.getProperty("lux.demo.woonwijk.db", RepoRoot.get() + "/demo/backend/data/Demo_Woonwijk-main/Demo_Woonwijk-main/database/db"))
            .dataPath(Path.of(RepoRoot.get() + "/demo/backend/data/data_Demo_Woonwijk/"))
            .project_name("Demo_Woonwijk")
            .survey_type(OL_SurveyType.NONE)
            .grid_operator(OL_GridOperator.LIANDER)
            .has_congestion_pricing(false)
            .create_current_electricity_ea(false)
            .total_electricity_consumption_companies_kWh_p_yr(280_000.0)
            .total_gas_consumption_companies_m3_p_yr(40_000.0)
            .start_year(2025)
            .time_step_h(0.25)
            .run_start_time_h(0.0)
            .run_end_time_h(8760.0)
            .summer_week_number(18)
            .winter_week_number(49)
            .residential(true)
            // residential adds PARKING_TYPE (f_initializeMapOverlayButtons' project_type == RESIDENTIAL rule)
            .active_map_overlay_types(List.of("DEFAULT", "ELECTRICITY_CONSUMPTION", "PV_PRODUCTION", "GRID_NEIGHBOURS", "CONGESTION", "PARKING_TYPE"))
            .build();
    }
}
