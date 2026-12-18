package energy.lux.LUX_Demo_Model;

import energy.lux.LUX_Demo_Model.businesspark.RunDemo_Bedrijventerrein;
import energy.lux.LUX_Demo_Model.region.RunDemo_Regio;
import energy.lux.LUX_Demo_Model.woonwijk.RunDemo_Woonwijk;
import energy.lux.server.ApiServerKt;
import energy.lux.service.SessionRegistry;

import java.util.List;

/**
 * Starts the http4k API with all demo datasets: the business park, the neighbourhood and the region, serving the
 * built frontend as static files from the classpath ({@code public/}). The interface switches between them; the
 * business park loads right away, the others when they are first opened. This is the entry point of the deployed
 * image. To run one dataset on its own, use its Run class (RunDemo_Bedrijventerrein, RunDemo_Woonwijk,
 * RunDemo_Regio).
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
        List<SessionRegistry.DatasetSpec> datasets = List.of(
                RunDemo_Bedrijventerrein.getDatasetSpec(),
                RunDemo_Woonwijk.getDatasetSpec(),
                RunDemo_Regio.getDatasetSpec()
        );

        SessionRegistry sessions = new SessionRegistry(datasets);
        sessions.warm(datasets.get(0).getConfig().project_name());

        return sessions;
    }
}
