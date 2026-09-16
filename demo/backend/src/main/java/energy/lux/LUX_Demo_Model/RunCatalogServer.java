package energy.lux.LUX_Demo_Model;

import energy.lux.server.ApiServerKt;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.uiservices.scenarios.UserSavedScenarioUtil;
import energy.lux.uplux.UserScenarioRepository;
import energy.lux.uiservices.ProjectSettings;
import energy.lux.service.SessionRegistry;
import energy.lux.uiservices.server.CatalogServer;

import java.util.Map;

/**
 * Starts the public http4k API on port 8080 and the existing CatalogServer on 8081.
 * Unmatched http4k routes are forwarded over the network to CatalogServer, and the built frontend
 * is served as static files from the classpath ({@code public/}).
 *
 * <p>Args: [http4kPort] [catalogPort] (defaults 8080 8081).
 */
public final class RunCatalogServer {
    public static void main(String[] args) throws Exception {
        int publicPort = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        int catalogPort = args.length > 1 ? Integer.parseInt(args[1]) : 8081;

        SessionRegistry sessions = createSessionService();

        CatalogServer catalog = new CatalogServer(catalogPort, sessions);
        catalog.start();

        System.out.println("[RunCatalogServer] http4k on http://localhost:" + publicPort
                + "  (unmatched routes -> CatalogServer :" + catalogPort + ")");

        ApiServerKt.startInFrontOfCatalog(
                sessions,
                publicPort,
                "http://127.0.0.1:" + catalogPort,
                "public");
    }

    private static SessionRegistry createSessionService() {
        ProjectSettings businesspark = energy.lux.LUX_Demo_Model.businesspark.ProjectSettingsBuilder.getProjectSettings();
        ProjectSettings woonwijk = energy.lux.LUX_Demo_Model.woonwijk.ProjectSettingsBuilder.getProjectSettings();

        User businessparkUser = energy.lux.LUX_Demo_Model.businesspark.UserBuilder.getUser();
        User woonwijkUser = energy.lux.LUX_Demo_Model.woonwijk.UserBuilder.getUser();

        // Null when UPLUX cannot hand one out (no user id, unreachable); that is a normal state and the
        // scenario list simply carries no user-saved scenarios.
        UserScenarioRepository businessparkScenarios = UserSavedScenarioUtil.f_getUserScenarioRepository(businessparkUser, businesspark);
        UserScenarioRepository woonwijkScenarios = UserSavedScenarioUtil.f_getUserScenarioRepository(woonwijkUser, woonwijk);

        var datasets = Map.of(
                "businesspark", new SessionRegistry.DatasetSpec(businesspark, "Bedrijventerrein", businessparkScenarios, () -> Loader.builder()
                        .project(businesspark)
                        .user(businessparkUser)
                        .db(new energy.lux.LUX_Demo_Model.businesspark.DataReaderBusinesspark())
                        .zormCompanyBuilder(new energy.lux.LUX_Demo_Model.businesspark.ZormCompanyBuilderBusinesspark())
                        .build()),
                "woonwijk", new SessionRegistry.DatasetSpec(woonwijk, "Woonwijk", woonwijkScenarios, () -> Loader.builder()
                        .project(woonwijk)
                        .user(woonwijkUser)
                        .db(new energy.lux.LUX_Demo_Model.woonwijk.DataReaderWoonwijk())
                        .build()));

        SessionRegistry sessions = new SessionRegistry(datasets);
        sessions.warm("businesspark");

        return sessions;
    }
}
