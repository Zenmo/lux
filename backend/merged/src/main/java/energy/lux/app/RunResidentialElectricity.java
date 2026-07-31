package energy.lux.app;

import energy.lux.Engine.DataClasses.J_RapidRunData;

import energy.lux.Loader.HeadlessLoader;
import energy.lux.Loader.ProjectConfig;
import energy.lux.Engine.EnergyModel;
import energy.lux.results.RapidRunSerializer;
import energy.lux.util.RepoRoot;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * PHASE 2 (Demo_Woonwijk) entry point: load the RESIDENTIAL "Huidige situatie" (electricity) headless, run
 * {@code f_runRapidSimulation} for a full year, and emit KPIs + the J_RapidRunData results as JSON —
 * AnyLogic-free. Mirrors {@link RunBusinessparkElectricity}. Args: [dbBasePath] [outputJsonPath].
 *
 * <p><b>Scope of this cut.</b> The dominant residential demand — 705 houses' base electricity (deterministic
 * from the DB) + the small non-residential company bulk (280 000 kWh over 6 buildings) — is faithful and the
 * balance closes on it. Two demand branches are <b>ported but gated on input data absent from the extracted
 * repo</b> (reported below): the house car chain (needs {@code AlbatrossProcessedVehicleTrips.csv}) and the
 * charging-station sessions (need the CHARGERPROFILES table). Woonwijk's windfarm + batteries are
 * {@code initially_active=false} in "Huidige situatie" (paused at init), so production is ~0 and the run is a
 * pure-import residential baseline.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class RunResidentialElectricity {
    public static void main(String[] args) throws Exception {
        String repoRoot = RepoRoot.get();
        String db = args.length > 0 ? args[0]
                : repoRoot + "/backend/merged/data/Demo_Woonwijk-main/Demo_Woonwijk-main/database/db";
        String out = args.length > 1 ? args[1]
                : repoRoot + "/spike/out/woonwijk_huidige_electricity.json";

        long t0 = System.currentTimeMillis();
        HeadlessLoader loader = new HeadlessLoader(db, ProjectConfig.woonwijk());
        EnergyModel em = loader.loadAndBuild();
        long tBuilt = System.currentTimeMillis();
        em.f_runRapidSimulation();
        long tRun = System.currentTimeMillis();

        RapidRunSerializer serializer = new RapidRunSerializer();
        String full = serializer.toJson(em, true);   // with per-scope 35040-sample balance series
        Path outPath = Path.of(out);
        Files.createDirectories(outPath.getParent());
        Files.writeString(outPath, full);

        // Compact UI payload for the web dashboard (see RunBusinessparkElectricity).
        Path uiOut = Path.of(repoRoot + "/spike/ui/data/woonwijk.json");
        Files.createDirectories(uiOut.getParent());
        Files.writeString(uiOut, serializer.toUiJson(em, "Woonwijk - Huidige situatie (elektriciteit)"));

        System.out.println("=== RESIDENTIAL 'Huidige situatie' (Demo_Woonwijk, electricity) ===");
        System.out.printf("build: %d ms   run: %d ms   gridConnections: %d   gridNodes: %d   houses: %d%n",
                (tBuilt - t0), (tRun - tBuilt), em.c_gridConnections.size(), em.pop_gridNodes.size(), em.Houses.size());
        int carSkips = loader.houseCarSkips();
        int sessionSkips = loader.chargingSessionSkips();
        if (carSkips > 0 || sessionSkips > 0) {
            System.out.printf("INPUT-DATA GAPS (documented): house-car chains skipped=%d (household-trips CSV absent); "
                    + "charging-session builds skipped=%d (CHARGERPROFILES absent)%n", carSkips, sessionSkips);
        }
        System.out.println("results JSON: " + out + " (" + full.length() + " chars, includes per-scope balance series)");
        System.out.println();
        System.out.println(serializer.toJson(em, false)); // compact KPI-only view to stdout
    }
}
