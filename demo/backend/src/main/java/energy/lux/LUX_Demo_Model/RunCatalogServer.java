package energy.lux.LUX_Demo_Model;

import energy.lux.loader.Loader;
import energy.lux.server.ApiServerKt;
import energy.lux.service.SessionRegistry;
import energy.lux.uiservices.ProjectSettings;

import java.util.Map;

/**
 * Starts the http4k API, serving the built frontend as static files from the classpath
 * ({@code public/}).
 *
 * <p>Args: [http4kPort] (default 8080).
 */
public final class RunCatalogServer {
    public static void main(String[] args) {
        int publicPort = args.length > 0 ? Integer.parseInt(args[0]) : 8080;

        SessionRegistry sessions = createSessionService();

        System.out.println("[RunCatalogServer] http4k on http://localhost:" + publicPort);

        ApiServerKt.startApiServer(sessions, publicPort, "public");
    }

    private static SessionRegistry createSessionService() {
        ProjectSettings businesspark = energy.lux.LUX_Demo_Model.businesspark.ProjectSettingsBuilder.getProjectSettings();
        ProjectSettings woonwijk = energy.lux.LUX_Demo_Model.woonwijk.ProjectSettingsBuilder.getProjectSettings();

        var datasets = Map.of(
                "businesspark", new SessionRegistry.DatasetSpec(businesspark, "Bedrijventerrein", () -> Loader.builder()
                        .project(businesspark)
                        .user(energy.lux.LUX_Demo_Model.businesspark.UserBuilder.getUser())
                        .db(new energy.lux.LUX_Demo_Model.businesspark.DataReaderBusinesspark())
                        .zormCompanyBuilder(new energy.lux.LUX_Demo_Model.businesspark.ZormCompanyBuilderBusinesspark())
                        .build()),
                "woonwijk", new SessionRegistry.DatasetSpec(woonwijk, "Woonwijk", () -> Loader.builder()
                        .project(woonwijk)
                        .user(energy.lux.LUX_Demo_Model.woonwijk.UserBuilder.getUser())
                        .db(new energy.lux.LUX_Demo_Model.woonwijk.DataReaderWoonwijk())
                        .build()));

        SessionRegistry sessions = new SessionRegistry(datasets);
        sessions.warm("businesspark");

        return sessions;
    }
}
