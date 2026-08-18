package energy.lux.LUX_Demo_Model.woonwijk;

import java.nio.file.Files;
import java.nio.file.Path;

import energy.lux.engine.EnergyModel;
import energy.lux.loader.Loader;
import energy.lux.loader.ProjectSettings;
import energy.lux.loader.User;
import energy.lux.loader.temporary.RepoRoot;
import energy.lux.uiservices.results.RapidRunSerializer;

/**
 * PHASE 2 (Demo_Woonwijk) entry point: load the RESIDENTIAL "Huidige situatie" (electricity) headless, run
 * {@code f_runRapidSimulation} for a full year, and emit KPIs + the J_RapidRunData results as JSON —
 * AnyLogic-free. Mirrors {@link energy.lux.LUX_Demo_Model.businesspark.RunBusinessparkElectricity}. Args: [dbBasePath] [outputJsonPath].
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
        ProjectSettings project = ProjectSettingsBuilder.getProjectSettings();
        if (args.length > 0 && !args[0].isBlank()) {
            project = project.toBuilder().dbBasePath(args[0]).build(); // optional [dbBasePath] arg overrides the project's own
        }
        String out = args.length > 1 ? args[1]
                : repoRoot + "/demo/backend/out/woonwijk_huidige_electricity.json";

        long t0 = System.currentTimeMillis();
        Loader loader = Loader.builder().project(project).user(UserBuilder.getUser()).db(new DataReaderWoonwijk()).build();
        EnergyModel em = loader.loadAndBuild();
        long tBuilt = System.currentTimeMillis();
        em.f_runRapidSimulation();
        long tRun = System.currentTimeMillis();

        RapidRunSerializer serializer = new RapidRunSerializer();
        String full = serializer.toJson(em, true);   // with per-scope 35040-sample balance series
        Path outPath = Path.of(out);
        Files.createDirectories(outPath.getParent());
        Files.writeString(outPath, full);

        // Compact UI payload for the web dashboard (see businesspark.RunBusinessparkElectricity).
        Path uiOut = Path.of(repoRoot + "/demo/backend/out/ui/woonwijk.json");
        Files.createDirectories(uiOut.getParent());
        Files.writeString(uiOut, serializer.toUiJson(em, "Woonwijk - Huidige situatie (elektriciteit)"));

        System.out.println("=== RESIDENTIAL 'Huidige situatie' (Demo_Woonwijk, electricity) ===");
        System.out.printf("build: %d ms   run: %d ms   gridConnections: %d   gridNodes: %d   houses: %d%n",
                (tBuilt - t0), (tRun - tBuilt), em.c_gridConnections.size(), em.pop_gridNodes.size(), em.Houses.size());
        System.out.println("results JSON: " + out + " (" + full.length() + " chars, includes per-scope balance series)");
        System.out.println();
        System.out.println(serializer.toJson(em, false)); // compact KPI-only view to stdout
    }
}
