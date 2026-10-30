package energy.lux.LUX_Demo_Model.woonwijk;

import energy.lux.dataassembler.residential.ResidentialDataAssembler;
import energy.lux.uiservices.ProjectSettings;

import java.nio.file.Path;

public final class RunDataAssemblerResidentialModel {

    private static final Path FRONTEND_TARGET_DIR = Path.of("demo/frontend/public/data/");

    private RunDataAssemblerResidentialModel() {}

    public static void main(String[] args) {
        ProjectSettings project = ProjectSettingsBuilder.getProjectSettings();
        new ResidentialDataAssembler().assembleData(project.start_year(), project.dataPath(), FRONTEND_TARGET_DIR, project.project_name(), DataAssemblerRegionSelection.getSelectedRegions());
    }
}
