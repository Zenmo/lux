package energy.lux.LUX_Demo_Model;

import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.server.ApiServerKt;
import energy.lux.service.SessionRegistry;
import energy.lux.uiservices.ProjectSettings;
import energy.lux.uiservices.inputs.InputCatalogFactory;
import energy.lux.uiservices.scenarios.UserSavedScenarioUtil;
import energy.lux.uplux.UserScenarioRepository;

import java.util.ArrayList;
import java.util.List;

/**
 * Starts the http4k API, serving the built frontend as static files from the classpath
 * ({@code public/}).
 *
 * <p>Args: [http4kPort] (default 8080).
 */
public final class RunCatalogServer {

    // Writes the region model's own CSVs from the NL-wide sources before the server starts. Off by default:
    // it overwrites the generated files in the region project's data folder and nothing reads them yet.
    private static final boolean CREATE_REGION_MODEL_DATA = false;

    public static void main(String[] args) {
        int publicPort = args.length > 0 ? Integer.parseInt(args[0]) : 8080;

        if (CREATE_REGION_MODEL_DATA) {
            ProjectSettings region = energy.lux.LUX_Demo_Model.region.ProjectSettingsBuilder.getProjectSettings();
            energy.lux.dataassembler.region.RegionDataAssembler.builder().build()
                    .assembleData(region.start_year(), region.dataPath(), region.project_name(), energy.lux.LUX_Demo_Model.region.ProjectSettingsBuilder.getSelectedRegions());
        }

        SessionRegistry sessions = createSessionService();

        System.out.println("[RunCatalogServer] http4k on http://localhost:" + publicPort);

        ApiServerKt.startApiServer(sessions, publicPort, "public");
    }

    private static SessionRegistry createSessionService() {
        ProjectSettings businesspark = energy.lux.LUX_Demo_Model.businesspark.ProjectSettingsBuilder.getProjectSettings();
        ProjectSettings woonwijk = energy.lux.LUX_Demo_Model.woonwijk.ProjectSettingsBuilder.getProjectSettings();
        ProjectSettings region = energy.lux.LUX_Demo_Model.region.ProjectSettingsBuilder.getProjectSettings();

        User businessparkUser = energy.lux.LUX_Demo_Model.businesspark.UserBuilder.getUser();
        User woonwijkUser = energy.lux.LUX_Demo_Model.woonwijk.UserBuilder.getUser();
        User regionUser = energy.lux.LUX_Demo_Model.region.UserBuilder.getUser();

        // Null when UPLUX cannot hand one out (no user id, unreachable); that is a normal state and the
        // scenario list simply carries no user-saved scenarios.
        UserScenarioRepository businessparkScenarios = UserSavedScenarioUtil.f_getUserScenarioRepository(businessparkUser, businesspark);
        UserScenarioRepository woonwijkScenarios = UserSavedScenarioUtil.f_getUserScenarioRepository(woonwijkUser, woonwijk);
        UserScenarioRepository regionScenarios = UserSavedScenarioUtil.f_getUserScenarioRepository(regionUser, region);

        List<SessionRegistry.DatasetSpec> datasets = new ArrayList<>();
        datasets.add(new SessionRegistry.DatasetSpec(
                businesspark,
                () -> Loader.builder()
                        .project(businesspark)
                        .user(businessparkUser)
                        .db(new energy.lux.LUX_Demo_Model.businesspark.DataReaderBusinesspark())
                        .zormCompanyBuilder(new energy.lux.LUX_Demo_Model.businesspark.ZormCompanyBuilderBusinesspark())
                        .build(),
                InputCatalogFactory.builder()
                        .project(businesspark)
                        .userScenarioRepository(businessparkScenarios)
                        .build()
        ));
        datasets.add(new SessionRegistry.DatasetSpec(
                woonwijk,
                () -> Loader.builder()
                        .project(woonwijk)
                        .user(woonwijkUser)
                        .db(new energy.lux.LUX_Demo_Model.woonwijk.DataReaderWoonwijk())
                        .build(),
                InputCatalogFactory.builder()
                        .project(woonwijk)
                        .userScenarioRepository(woonwijkScenarios)
                        .build()
        ));
        datasets.add(new SessionRegistry.DatasetSpec(
                region,
                () -> Loader.builder()
                        .project(region)
                        .user(regionUser)
                        .db(new energy.lux.LUX_Demo_Model.region.DataReaderRegion())
                        .build(),
                InputCatalogFactory.builder()
                        .project(region)
                        .userScenarioRepository(regionScenarios)
                        .build()
        ));

        SessionRegistry sessions = new SessionRegistry(datasets);
        sessions.warm(businesspark.project_name());

        return sessions;
    }
}
