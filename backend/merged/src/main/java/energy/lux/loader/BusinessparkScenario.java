package energy.lux.Loader;

import energy.lux.Engine.GCUtility;

import energy.lux.Engine.EnergyModel;
import energy.lux.Engine.GridConnection;
import energy.lux.Loader.DataClasses.J_scenario_Current;
import energy.lux.Loader.DataClasses.J_scenario_Future;
import energy.lux.scenario.CompanyScenario;
import energy.lux.scenario.VehicleScenario;

import static com.anylogic.engine.Utilities.roundToInt;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static java.lang.Math.ceil;

/**
 * BusinessparkScenario — PHASE 4 top-level dispatch for the BUSINESSPARK Current&harr;Future scenarios
 * (docs/handoffs/BP_FUTURE_MACHINERY_BLUEPRINT.md). Ported VERBATIM from the AnyLogic orchestration:
 * {@code Zero_Interface/Code/Functions.java} f_setCompaniesScenario (:3084-3107) / f_setScenario_Current
 * (:3215-3232) / f_setScenario_Future (:3203-3213), and the demo overlay
 * {@code LUX_Demo_Bedrijventerrein.alp} f_projectSpecificScenarioSettings_Demo_Bedrijventerrein (:1300-1335) /
 * f_setScenario_GridBattery (:1245-1253) / f_setScenario_Hydrogen (:1418-1438) /
 * f_setSelectedScenario_Demo_Bedrijventerrein (:1360-1390, the name&rarr;scenario map).
 *
 * <p>Call AFTER {@code loadAndBuild}, BEFORE {@code em.f_runRapidSimulation()}, on a FRESH load (chaining
 * scenarios in one loaded model is NOT faithful — vehicle setters are delta-based and {@code f_setActive}
 * tail-appends reactivated GCs; blueprint re-entry caveat).
 *
 * <p><b>SEQUENCE is fixed</b> (blueprint "applyScenario design"): per-company apply FIRST, THEN the named-asset
 * (GB1 / Electrolyser1) toggle. All three non-Huidige scenarios push the SAME Future map; they diverge only in
 * the named-asset matrix (+ the Waterstof truck loop). MILESTONE A: the per-company vehicle layer and the
 * Waterstof truck loop are STUBBED — the live delta is PV additions + GB1 activation (Buurtbatterij).
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class BusinessparkScenario {

    private BusinessparkScenario() {}

    /**
     * Top-level entry. {@code scenario} is one of the exact demo names
     * {"Huidige situatie","Toekomstplannen","Buurtbatterij","Waterstof"}. {@code rng} is threaded for the
     * (Milestone B/C) vehicle-creation draws and is currently UNUSED — no vehicle is created this milestone.
     */
    public static void applyScenario(EnergyModel em, String scenario, LoaderRandom rng) {
        switch (scenario) {
            case "Huidige situatie": // f_setScenario_Current
                f_setCompaniesScenario(em, /*isCurrent=*/true);
                f_projectSpecificScenarioSettings(em, "Current");
                break;

            case "Toekomstplannen": // f_setScenario_Future
                f_setCompaniesScenario(em, /*isCurrent=*/false);
                f_projectSpecificScenarioSettings(em, "Future");
                break;

            case "Buurtbatterij": // f_setScenario_GridBattery
                f_setCompaniesScenario(em, /*isCurrent=*/false);
                f_projectSpecificScenarioSettings(em, "GridBattery");
                break;

            case "Waterstof": // f_setScenario_Hydrogen
                f_setCompaniesScenario(em, /*isCurrent=*/false);
                f_projectSpecificScenarioSettings(em, "Hydrogen");
                f_convertEVTrucksToHydrogen(em); // Milestone C: EV-truck -> H2 conversion loop
                break;

            default:
                throw new RuntimeException("Tried to apply a non-existing BUSINESSPARK scenario: " + scenario);
        }
    }

    /**
     * f_setCompaniesScenario (Zero_Interface Functions.java:3084-3107). Iterate the company GCs
     * ({@code em.UtilityConnections}) in creation order and apply Current or Future per company. The source binds
     * {@code p_scenarioSettings_Current/Future} on the shared UI_company then flips the scenario radio (which
     * fires {@code f_setScenarioCurrent/Future}); headless, {@link CompanyScenario#applyCurrent}/{@code applyFuture}
     * read the per-GC {@code J_scenario_*} straight from {@code em.c_scenarioMap_*} by {@code p_uid}, so no shared
     * UI binding is needed.
     */
    static void f_setCompaniesScenario(EnergyModel em, boolean isCurrent) {
        if (!em.UtilityConnections.isEmpty()) {
            for (GridConnection GC : em.UtilityConnections) {
                if (isCurrent) {
                    CompanyScenario.applyCurrent(em, GC);
                } else {
                    CompanyScenario.applyFuture(em, GC);
                }
            }
        }
    }

    /**
     * f_projectSpecificScenarioSettings_Demo_Bedrijventerrein (LUX_Demo_Bedrijventerrein.alp:1300-1335) — VERBATIM.
     * Finds the two named demo assets by {@code p_gridConnectionID} and toggles them via the already-ported
     * {@code GridConnection.f_setActive} (idempotent — pause-membership guarded). Matrix:
     * Current/Future = (GB1 off, Electrolyser1 off); GridBattery = (GB1 ON, Electrolyser1 off);
     * Hydrogen = (GB1 off, Electrolyser1 ON). Both assets are created paused at init, so for
     * Current/Future/Huidige every call here is an idempotent no-op.
     */
    static void f_projectSpecificScenarioSettings(EnergyModel em, String selectedScenario) {
        // Find specific scenario assets
        GridConnection scenarioBattery = findFirst(em.GridBatteries, GC -> GC.p_gridConnectionID.equals("GB1"));
        GridConnection scenarioElectrolyser = findFirst(em.EnergyConversionSites, GC -> GC.p_gridConnectionID.equals("Electrolyser1"));

        switch (selectedScenario) {
            case "Current":
                // Pause assets
                scenarioBattery.f_setActive(false, em.p_timeParameters, em.p_timeVariables);
                scenarioElectrolyser.f_setActive(false, em.p_timeParameters, em.p_timeVariables);
                break;

            case "Future":
                // Pause assets
                scenarioBattery.f_setActive(false, em.p_timeParameters, em.p_timeVariables);
                scenarioElectrolyser.f_setActive(false, em.p_timeParameters, em.p_timeVariables);
                break;

            case "GridBattery":
                // Pause assets
                scenarioElectrolyser.f_setActive(false, em.p_timeParameters, em.p_timeVariables);

                // Unpause assets
                scenarioBattery.f_setActive(true, em.p_timeParameters, em.p_timeVariables);
                break;

            case "Hydrogen":
                // Pause assets
                scenarioBattery.f_setActive(false, em.p_timeParameters, em.p_timeVariables);

                // Unpause assets
                scenarioElectrolyser.f_setActive(true, em.p_timeParameters, em.p_timeVariables);
                break;
        }
    }

    /**
     * f_setScenario_Hydrogen truck loop (LUX_Demo_Bedrijventerrein.alp:1424-1435) — VERBATIM. Runs AFTER the
     * company Future apply ({@link #f_setCompaniesScenario}) and the Electrolyser1 activation
     * ({@link #f_projectSpecificScenarioSettings}) — both above in the "Waterstof" dispatch. Iterates the company
     * GCs ({@code em.UtilityConnections}) in creation order and, per GC, converts {@code ceil(newEVTrucks/2)} of the
     * planned EV trucks to hydrogen trucks. Source:
     * <pre>
     *   uI_Company.b_runningMainInterfaceScenarioSettings = true;   // UI-repaint suppression, no-op headless
     *   for (GCUtility GC : energyModel.UtilityConnections){
     *       uI_Company.f_setCompanyUI(GC);                          // binds p_scenarioSettings_*; resets counters
     *       int newEVTrucks = p_scenarioSettings_Future.getPlannedEVTrucks() - p_scenarioSettings_Current.getCurrentEVTrucks();
     *       int nrToConvert = roundToInt(ceil(newEVTrucks/2.0));
     *       if (newEVTrucks > 0) sl_hydrogenTrucksCompany.setValue(nrToConvert, true);  // -> f_setHydrogenVehicleSliders(GC,TRUCK,nrToConvert)
     *   }
     *   uI_Company.b_runningMainInterfaceScenarioSettings = false;
     * </pre>
     *
     * <p>The {@code b_runningMainInterfaceScenarioSettings} flag only suppresses UI-results repaints — no physics —
     * so it ports as a comment. {@code f_setCompanyUI}'s only run-affecting effect is the counter reset to the
     * CURRENT baseline (quirk 8 reset-then-convert), which is folded into {@link VehicleScenario#convertTrucksToHydrogen}
     * (a fresh {@code Counters} seeded from the CURRENT DTO). For a GC where {@code newEVTrucks <= 0} the source
     * still resets the shared counters but fires no setter — a pure-UI no-op — so skipping the per-GC call there is
     * behaviour-identical. The {@code setValue} argument (nrToConvert) is the ABSOLUTE H2-truck target (quirk 8:
     * ignores plannedHydrogenTrucks). {@code ceil}/{@code roundToInt}: 2&rarr;1, 10&rarr;5, 30&rarr;15 (odd n:
     * 1&rarr;1, 3&rarr;2). For the BP fixture the guard fires for exactly the 3 truck GCs (planned EV trucks
     * 2/10/30 over their small current baseline) &rarr; 1/5/15 H2 trucks.
     */
    static void f_convertEVTrucksToHydrogen(EnergyModel em) {
        if (em.UtilityConnections.isEmpty()) {
            return;
        }
        for (GridConnection GC : em.UtilityConnections) {
            // f_setCompanyUI(GC): binds p_scenarioSettings_Current/Future from the maps (read directly here).
            J_scenario_Current cur = em.c_scenarioMap_Current.get(GC.p_uid);
            J_scenario_Future fut = em.c_scenarioMap_Future.get(GC.p_uid);
            if (cur == null || fut == null) {
                continue; // not a scenario-tracked company GC (never null for a fixture UtilityConnection)
            }

            // Future scenario new EV trucks total
            int newEVTrucksFutureScenario = fut.getPlannedEVTrucks() - cur.getCurrentEVTrucks();
            int nrOfETrucksThatShouldBeConvertedIntoH2Trucks = roundToInt(ceil(newEVTrucksFutureScenario / 2.0));
            if (newEVTrucksFutureScenario > 0) {
                // f_setCompanyUI counter-reset (quirk 8) + sl_hydrogenTrucksCompany.setValue(nrToConvert, true).
                VehicleScenario.convertTrucksToHydrogen(em, GC, cur, nrOfETrucksThatShouldBeConvertedIntoH2Trucks);
            }
        }
    }
}
