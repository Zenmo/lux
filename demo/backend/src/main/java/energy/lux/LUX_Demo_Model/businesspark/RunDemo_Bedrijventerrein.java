package energy.lux.LUX_Demo_Model.businesspark;

import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.server.ApiServerKt;
import energy.lux.service.SessionRegistry;
import energy.lux.uiservices.ProjectSettings;
import energy.lux.uiservices.inputs.InputCatalogFactory;
import energy.lux.uiservices.scenarios.UserSavedScenarioUtil;
import energy.lux.uplux.UserScenarioRepository;

import java.util.List;

/**
 * Starts the http4k API with only the business park (Demo_Bedrijventerrein), serving the built frontend as static
 * files from the classpath ({@code public/}).
 *
 * <p>Args: [http4kPort] (default 8080).
 */
public final class RunDemo_Bedrijventerrein {

    private RunDemo_Bedrijventerrein() {}

    public static void main(String[] args) {
        int publicPort = args.length > 0 ? Integer.parseInt(args[0]) : 8080;

        SessionRegistry.DatasetSpec dataset = getDatasetSpec();
        SessionRegistry sessions = new SessionRegistry(List.of(dataset));
        sessions.warm(dataset.getConfig().project_name());

        System.out.println("[RunDemo_Bedrijventerrein] http4k on http://localhost:" + publicPort);

        ApiServerKt.startApiServer(sessions, publicPort, "public");
    }

    /** The business park: its settings, its loader and its input catalog. RunCatalogServer serves it next to the other demo datasets. */
    public static SessionRegistry.DatasetSpec getDatasetSpec() {
        ProjectSettings businesspark = ProjectSettingsBuilder.getProjectSettings();
        User user = UserBuilder.getUser();

        // Null when UPLUX cannot hand one out (no user id, unreachable); that is a normal state and the
        // scenario list simply carries no user-saved scenarios.
        UserScenarioRepository scenarios = UserSavedScenarioUtil.f_getUserScenarioRepository(user, businesspark);

        return new SessionRegistry.DatasetSpec(
                businesspark,
                () -> Loader.builder()
                        .project(businesspark)
                        .user(user)
                        .db(new DataReaderBusinesspark())
                        .zormCompanyBuilder(new ZormCompanyBuilderBusinesspark())
                        .build(),
                InputCatalogFactory.builder()
                        .project(businesspark)
                        .userScenarioRepository(scenarios)
                        .build()
        );
    }
}
