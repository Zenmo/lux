package energy.lux.LUX_Demo_Model.region;

import energy.lux.dataassembler.region.RegionDataAssembler;
import energy.lux.uiservices.ProjectSettings;

import java.nio.file.Path;

public final class RunDataAssemblerRegionModel {

    private static final Path FRONTEND_TARGET_DIR = Path.of("demo/frontend/public/data/");

    private RunDataAssemblerRegionModel() {}

    public static void main(String[] args) {
        ProjectSettings project = ProjectSettingsBuilder.getProjectSettings();
        RegionDataAssembler.builder().build().assembleData(project.start_year(), project.dataPath(), FRONTEND_TARGET_DIR, project.project_name(), DataAssemblerRegionSelection.getSelectedRegions());
    }
}
