package energy.lux.LUX_Demo_Model.woonwijk;

import java.util.List;
import java.util.Locale;

import energy.lux.engine.EnergyModel;
import energy.lux.loader.InterfaceStartup;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.loader.ProjectSettings;
import energy.lux.uiservices.catalog.SliderCatalog;
import energy.lux.uiservices.catalog.SliderEffects;

/**
 * PHASE 2 (Demo_Woonwijk): run the THREE 2030-Woonwijk household scenarios headless and print a KPI line per
 * scenario — AnyLogic-free. Each scenario is a FRESH load + build (never chained in one em), then the scenario's
 * preset percentages are applied through {@link SliderCatalog#applyScenario} (the single source of truth for the
 * faithful slider effects + the buurtbatterij B1/B2/B3 activation hook), then {@code f_runRapidSimulation} runs a
 * full year. Args: [dbBasePath].
 *
 * <p><b>Scenarios</b> (LUX_Demo_Woonwijk.alp:1521-1535 init + :1677-1723 per-scenario):
 * <pre>
 *   Scenario           dakzon PV  thuisbatt  e-koken  warmtepomp  prive-EV  openb.laders  B1/B2/B3
 *   Huidige situatie      20%        0%*       30%       20%       baseline   baseline*    PAUZE
 *   2030: Netcongestie    50%        0%        40%       60%       30%        100%         PAUZE
 *   2030: Oplossing       50%       100%       40%       60%       30%        100%         ACTIEF
 *   (* Huidige leaves thuisbatterij/prive-EV/laders at loader baseline — the .alp Current case does not touch them.)
 * </pre>
 *
 * <p><b>Faithfulness caveats.</b> (1) The public-charger effect is FAITHFUL since 2026-07-14:
 * {@link InterfaceStartup} builds the ordered-charger list + charger&rarr;vehicle mapping at
 * load, and the slider toggle (incl. mapped-petrol-car remove/re-register) is verbatim. (2) Electric cooking and
 * private-EV conversion draw from a seeded {@link LoaderRandom}, and trip-tracker/shuffle
 * draws use the seeded compat-Agent stream: COUNTS are aggregate-faithful but WHICH houses/cars is not
 * AnyLogic-bit-identical. (3) 2030-goldens exist since 07-14 — real parity runs via run_parity.ps1 -Golden.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class RunWoonwijkScenarios {

    private static final List<String> SCENARIOS = List.of("Huidige situatie", "2030: Netcongestie", "2030: Oplossing");

    public static void main(String[] args) throws Exception {
        ProjectSettings projectData = ProjectSettingsBuilder.getProjectSettings();
        if (args.length > 0 && !args[0].isBlank()) {
            projectData = projectData.toBuilder().dbBasePath(args[0]).build(); // optional [dbBasePath] arg overrides the project's own
        }

        System.out.println("=== Demo_Woonwijk: 3 household scenarios (electricity+heat), FRESH load per scenario ===");
        System.out.println("db: " + projectData.dbBasePath());
        System.out.println();
        System.out.printf(Locale.ROOT, "%-20s | %12s | %12s | %12s | %12s | %14s | %s%n",
                "scenario", "prod MWh", "consum MWh", "import MWh", "export MWh", "balance MWh", "chargers");
        System.out.println("-".repeat(115));

        boolean anyChargerDivergence = false;
        for (String scenario : SCENARIOS) {
            SliderEffects.resetPublicChargersStubFlag(); // per-scenario (fresh load): report charger status honestly

            long t0 = System.currentTimeMillis();
            Loader loader = Loader.builder().project(projectData).user(UserBuilder.getUser()).db(new DataReaderWoonwijk()).build();
            EnergyModel em = loader.loadAndBuild();

            SliderCatalog catalog = SliderCatalog.forProject(em, projectData);
            catalog.applyScenario(em, scenario);
            em.f_updateActiveAssetsMetaData();
            em.f_runRapidSimulation();
            long tRun = System.currentTimeMillis();

            double produced = em.v_totalEnergyProduced_MWh;
            double consumed = em.v_totalEnergyConsumed_MWh;
            double imported = em.v_totalEnergyImport_MWh;
            double exported = em.v_totalEnergyExport_MWh;
            // Total delta stored = battery delta + thermal-storage delta (non-zero here: heat pumps run). The
            // authoritative closure the engine asserts (EnergyModel:1217): import + produced -
            // (export + consumed + totalDeltaStored) ~ 0 when the balance closes.
            double totalDeltaStored = em.v_totalDeltaStoredEnergy_MWh;
            double balanceClosure = imported + produced - (exported + consumed + totalDeltaStored);

            boolean chargerDiverged = SliderEffects.publicChargersStubDiverged();
            anyChargerDivergence |= chargerDiverged;
            String chargerNote = chargerDiverged ? "STUB: 100% not applied (diverges)" : "baseline (no change asked)";

            System.out.printf(Locale.ROOT, "%-20s | %12.3f | %12.3f | %12.3f | %12.3f | %14.2e | %s%n",
                    scenario, produced, consumed, imported, exported, balanceClosure, chargerNote);

            boolean balanceCloses = Math.abs(balanceClosure) < 1e-6;
            System.err.printf(Locale.ROOT,
                    "[%s] houses=%d gridConnections=%d build+run=%dms balanceClosure=%.3e MWh -> %s%n",
                    scenario, em.Houses.size(), em.c_gridConnections.size(), (tRun - t0), balanceClosure,
                    balanceCloses ? "CLOSES (<1e-6)" : "DOES NOT CLOSE");
        }

        System.out.println();
        System.out.println("KPI columns: prod/consum = total energy produced/consumed (all carriers, MWh);");
        System.out.println("  import/export = net grid electricity balance integral (MWh); balance = closure residual (~0).");
        System.out.println();
        System.out.println("PUBLIC-CHARGERS STATUS: FAITHFUL (ported 2026-07-14).");
        System.out.println("  loader.InterfaceStartup builds the ordered-charger list + charger->vehicle mapping at load");
        System.out.println("  (Zero_Interface UI-startup equivalent); SliderEffects.setPublicChargers is the verbatim MRU");
        System.out.println("  toggle incl. mapped-petrol-car remove/re-register. Charger load = 4 default EVs per charger");
        System.out.println("  (USES_CHARGING_SESSIONS bug-compat FALSE for WW; CHARGERPROFILES stays unfaithful-to-load).");
        if (anyChargerDivergence) {
            System.out.println("  => WARNING: the (removed) stub flag fired — this should be impossible now; investigate.");
        }
        System.out.println();
        System.out.println("NOTE: 2030-parity runs against the 07-14 goldens via run_parity.ps1; cooking/EV/trip");
        System.out.println("      house-selection is aggregate-faithful, not AnyLogic-bit-identical (LoaderRandom line).");
    }
}
