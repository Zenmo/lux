package energy.lux.LUX_Demo_Model.businesspark;

import energy.lux.dataassembler.businesspark.BusinessparkDataAssembler;
import energy.lux.uiservices.ProjectSettings;

public final class RunDataAssemblerBusinessparkModel {

    private RunDataAssemblerBusinessparkModel() {}

    public static void main(String[] args) {
        ProjectSettings project = ProjectSettingsBuilder.getProjectSettings();
        new BusinessparkDataAssembler().assembleData(project.start_year(), project.dataPath(), project.project_name(), DataAssemblerRegionSelection.getSelectedRegions());
    }
}
