package energy.lux.LUX_Demo_Model.region;

import energy.lux.engine.optionlists.OL_GridOperator;
import energy.lux.dataassembler.SelectedRegions;
import energy.lux.uiservices.ProjectSettings;
import energy.lux.loader.optionlists.OL_SurveyType;
import energy.lux.uiservices.scenarios.I_Scenario;

import java.nio.file.Path;
import java.util.List;

public final class ProjectSettingsBuilder {

    //Elke buurt hieronder ligt in deze gemeente. De buurtenlijst blijft nog even staan naast de gemeente,
    //tot selecteren op gemeente werkt.
    private static final String DORDRECHT = "GM0505";
    private static final List<String> DORDRECHT_NBH_CODES = List.of("BU05050100", "BU05050101", "BU05050102", "BU05050103", "BU05050104", "BU05050105", "BU05050106", "BU05050107", "BU05050108", "BU05050109", "BU05050110", "BU05050111", "BU05050112", "BU05050113", "BU05050114", "BU05050200", "BU05050201", "BU05050202", "BU05050203", "BU05050204", "BU05050205", "BU05050206", "BU05050300", "BU05050301", "BU05050302", "BU05050303", "BU05050304", "BU05050305", "BU05050306", "BU05050307", "BU05050400", "BU05050401", "BU05050402", "BU05050403", "BU05050404", "BU05050405", "BU05050406", "BU05050500", "BU05050501", "BU05050502", "BU05050503", "BU05050504", "BU05050505", "BU05050506", "BU05050507", "BU05050508", "BU05050509", "BU05050510", "BU05050600", "BU05050601", "BU05050602", "BU05050603", "BU05050604", "BU05050605", "BU05050606", "BU05050607", "BU05050608", "BU05050700", "BU05050701", "BU05050702", "BU05050703", "BU05050704", "BU05050705", "BU05050706", "BU05050707", "BU05050708", "BU05050709", "BU05050710", "BU05050711", "BU05050800", "BU05050801", "BU05050802", "BU05050900", "BU05050901", "BU05050902", "BU05050903", "BU05050904", "BU05050905", "BU05050906", "BU05050907", "BU05050908", "BU05050909", "BU05050910", "BU05051000", "BU05051001", "BU05051002", "BU05051003", "BU05051004", "BU05051005", "BU05051006", "BU05051007", "BU05051008", "BU05051009", "BU05051010", "BU05051011", "BU05051012", "BU05051013", "BU05051100", "BU05051101", "BU05051102", "BU05051103", "BU05051104", "BU05051105", "BU05051106", "BU05051107", "BU05051108", "BU05051109", "BU05051110", "BU05051111", "BU05051112", "BU05051900", "BU05051901", "BU05051902", "BU05051903", "BU05051904", "BU05051905", "BU05051906", "BU05051907", "BU05051909", "BU05051910", "BU05051911", "BU05051912", "BU05051914", "BU05051915", "BU05051916", "BU05051917", "BU05051918", "BU05051919", "BU05059800", "BU05059801", "BU05059804", "BU05059805");

    private ProjectSettingsBuilder() {}

    public static SelectedRegions getSelectedRegions() {
        return SelectedRegions.builder()
                .selectedMunicipalityCodes(List.of(DORDRECHT))
                .selectedNeighbourhoodCodes(DORDRECHT_NBH_CODES)
                .build();
    }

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
