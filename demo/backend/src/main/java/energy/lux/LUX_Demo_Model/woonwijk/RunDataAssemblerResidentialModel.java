package energy.lux.LUX_Demo_Model.woonwijk;

import energy.lux.dataassembler.residential.ResidentialDataAssembler;
import energy.lux.uiservices.ProjectSettings;

public final class RunDataAssemblerResidentialModel {

    private RunDataAssemblerResidentialModel() {}

    public static void main(String[] args) {
        ProjectSettings project = ProjectSettingsBuilder.getProjectSettings();
        new ResidentialDataAssembler().assembleData(project.start_year(), project.dataPath(), project.project_name(), DataAssemblerRegionSelection.getSelectedRegions());
    }
}
