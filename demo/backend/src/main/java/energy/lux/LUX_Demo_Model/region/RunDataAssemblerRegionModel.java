package energy.lux.LUX_Demo_Model.region;

import energy.lux.dataassembler.region.RegionDataAssembler;
import energy.lux.uiservices.ProjectSettings;

public final class RunDataAssemblerRegionModel {

    private RunDataAssemblerRegionModel() {}

    public static void main(String[] args) {
        ProjectSettings project = ProjectSettingsBuilder.getProjectSettings();
        RegionDataAssembler.builder().build().assembleData(project.start_year(), project.dataPath(), project.project_name(), DataAssemblerRegionSelection.getSelectedRegions());
    }
}
