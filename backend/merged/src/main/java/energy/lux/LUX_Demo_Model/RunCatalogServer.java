package energy.lux.LUX_Demo_Model;

import energy.lux.UIServices.server.CatalogServer;

/**
 * Entry point for the interactive slider-catalog JSON API (docs/ui/ARCHITECTURE.md §2b). Loads the headless
 * engine, holds it in memory, and serves {@code /catalog} · {@code /values} · {@code /results} so the generic
 * Svelte frontend can drive the sliders and see the recomputed year without AnyLogic. Arg: [port] (default 8080).
 *
 * <p>Run: {@code powershell spike/tools/run_server.ps1}  (or {@code java ... RunCatalogServer 8080}).
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class RunCatalogServer {
    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        CatalogServer server = new CatalogServer(port);
        server.start();
        // Pre-warm the default dataset so the first /catalog is instant (the other loads lazily on demand).
        server.warm("businesspark");
        System.out.println("[RunCatalogServer] ready. Ctrl+C to stop.");
        Thread.currentThread().join(); // keep the process alive
    }
}
