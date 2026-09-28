package energy.lux.LUX_Demo_Model.businesspark;

import energy.lux.LUX_Demo_Model.businesspark.scenarios.*;
import energy.lux.engine.optionlists.OL_GridOperator;
import energy.lux.dataassembler.SelectedRegions;
import energy.lux.uiservices.ProjectSettings;
import energy.lux.loader.optionlists.OL_SurveyType;
import energy.lux.uiservices.scenarios.*;

import java.nio.file.Path;
import java.util.List;

public final class ProjectSettingsBuilder {

    private ProjectSettingsBuilder() {}

    public static SelectedRegions getSelectedRegions() {
        return SelectedRegions.none();
    }

    public static ProjectSettings getProjectSettings() {
        // Company-electricity pool. The .alp DefaultValue is 10 GWh, but BUSINESSPARK_Huidige.json was captured
        // with a MANUAL UI OVERRIDE of this field (Auke 2026-07-11, a demo). That override is committed NOWHERE
        // and matches NO data source (no BUILDINGS electricity column; NEIGHBOURHOODS.*_ELEC all NULL). Recovered
        // from the golden itself (== total company electricity = generic 9828.982 + survey-subtraction 7194.807):
        // 17_023_789 kWh. DEMO-BASELINE GOLDEN-FIT (the single fitted scalar in BP-Huidige), committed per Auke's
        // instruction to close the ~6.8 GWh gap (generic 2805 -> 9829 MWh; BP total 81.5% -> 96.2%).
        // PERMANENT FIX in progress: DumpGoldenMaster is being extended to record this input INSIDE the golden,
        // so every future capture reads the real value (no back-fit) and this becomes a faithful data-read.
        final double bpCompanyElectricityPool_kWh = 17_023_789.0;
        return ProjectSettings.builder()
            .dataPath(Path.of("demo/backend/data/data_Demo_Bedrijventerrein/"))
            .project_name("Demo_Bedrijventerrein")
            .survey_type(OL_SurveyType.ZORM)
            .grid_operator(OL_GridOperator.ENEXIS)
            .has_congestion_pricing(false)
            .create_current_electricity_ea(false)
            .total_electricity_consumption_companies_kWh_p_yr(bpCompanyElectricityPool_kWh)
            .total_gas_consumption_companies_m3_p_yr(1_000_000.0)
            .start_year(2025)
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
                new ScenarioFuturePlansCompanies(),
                new ScenarioGridBattery(),
                new ScenarioHydrogen(),
                new ScenarioDummyA(),
                new ScenarioDummyB(),
                new ScenarioDummyC()
        );
    }
}
