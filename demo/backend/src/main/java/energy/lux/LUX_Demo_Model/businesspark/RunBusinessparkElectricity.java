package energy.lux.LUX_Demo_Model.businesspark;

import java.nio.file.Files;
import java.nio.file.Path;

import energy.lux.engine.EnergyModel;
import energy.lux.loader.Loader;
import energy.lux.loader.ProjectSettings;
import energy.lux.loader.User;
import energy.lux.loader.temporary.RepoRoot;
import energy.lux.uiservices.results.RapidRunSerializer;

/**
 * PHASE 2 milestone entry point: load BUSINESSPARK "Huidige situatie" (electricity, Stage-A production
 * topology) headless, run {@code f_runRapidSimulation} for a full year, and emit KPIs + the J_RapidRunData
 * results as JSON — AnyLogic-free. Args: [dbBasePath] [outputJsonPath].
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class RunBusinessparkElectricity {
    public static void main(String[] args) throws Exception {
        String repoRoot = RepoRoot.get();
        ProjectSettings project = ProjectSettingsBuilder.getProjectSettings();
        if (args.length > 0 && !args[0].isBlank()) {
            project = project.toBuilder().dbBasePath(args[0]).build(); // optional [dbBasePath] arg overrides the project's own
        }
        String out = args.length > 1 ? args[1]
                : repoRoot + "/demo/backend/out/businesspark_huidige_electricity.json";

        long t0 = System.currentTimeMillis();
        //Loader loader = Loader.builder().project(project).user(UserBuilder.getUser()).db(new DataReaderBusinesspark()).zormCompanyBuilder(new ZormCompanyBuilderBusinesspark()).build();
        Loader loader = Loader.builder().project(project).user(UserBuilder.getUser()).zormCompanyBuilder(new ZormCompanyBuilderBusinesspark()).build();
        EnergyModel em = loader.loadAndBuild();
        long tBuilt = System.currentTimeMillis();
        em.f_runRapidSimulation();
        long tRun = System.currentTimeMillis();

        RapidRunSerializer serializer = new RapidRunSerializer();
        String full = serializer.toJson(em, true);   // with per-scope 35040-sample balance series
        Path outPath = Path.of(out);
        Files.createDirectories(outPath.getParent());
        Files.writeString(outPath, full);

        // Compact UI payload for the web dashboard (KPIs + year/week series + per-GC summary) — the JSON-API
        // boundary the frontend consumes, proving the headless engine -> JSON -> web-UI pipeline works AnyLogic-free.
        Path uiOut = Path.of(repoRoot + "/demo/backend/out/ui/businesspark.json");
        Files.createDirectories(uiOut.getParent());
        Files.writeString(uiOut, serializer.toUiJson(em, "Bedrijventerrein - Huidige situatie (elektriciteit)"));

        System.out.println("=== BUSINESSPARK 'Huidige situatie' (electricity, Stage-A production topology) ===");
        System.out.println("Working directory: " + System.getProperty("user.dir"));
        System.out.printf("build: %d ms   run: %d ms   gridConnections: %d   gridNodes: %d%n",
                (tBuilt - t0), (tRun - tBuilt), em.c_gridConnections.size(), em.pop_gridNodes.size());
        System.out.println("results JSON: " + out + " (" + full.length() + " chars, includes per-scope balance series)");
        System.out.println();
        System.out.println(serializer.toJson(em, false)); // compact KPI-only view to stdout
    }
}
