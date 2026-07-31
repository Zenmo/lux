package energy.lux.catalog;

import energy.lux.Engine.EnergyModel;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * G3-U4 — the project {@code Settings} the AnyLogic Simulation experiment hands the interface, served as DATA
 * through {@code GET /catalog}. Faithful to the UI-remake's {@code Classes/Class.Settings.java} (branch
 * {@code main_UI-remake}), field for field:
 *
 * <ul>
 *   <li><b>Simulation (Time)</b> — {@code timeStep_h} 0.25, {@code summerWeekNumber} 18,
 *       {@code winterWeekNumber} 49, {@code simDuration_h} 8760. lux2 already carries these per project
 *       ({@code loader.ProjectConfig}), so they are READ FROM THE LIVE MODEL rather than re-declared: a value
 *       served here is a value the engine actually ran with, not a default someone hopes matches.</li>
 *   <li><b>Simulation (Startup)</b> — {@code reloadDatabase}, {@code createCurrentElectricityEA},
 *       {@code runHeadlessAtStartup}, {@code gridNodeProfileLoaderType}. Loader concerns; NOT served (the
 *       frontend cannot act on them and the headless server has already made those choices).</li>
 *   <li><b>Simulation (UI)</b> — the part the frontend actually needs, and the part the remake changed.</li>
 * </ul>
 *
 * <p><b>The remake's Settings delta, both halves:</b>
 * <ul>
 *   <li>REMOVED {@code Boolean showKPISummary} — the KPI-summary feature is gone end-to-end
 *       ({@code REMAKE_DELTA - interface} §8/§11.6). It is deliberately ABSENT here; do not reintroduce it.</li>
 *   <li>ADDED {@code List<OL_ChartTypes> resultsUISelectedChartTypes_Sustainability}, alongside the
 *       pre-existing {@code _Energy} and {@code _Economic}.</li>
 * </ul>
 *
 * <p><b>Values, and how honest each one is.</b> Neither demo project supplies a {@code Settings} object to the
 * headless loader — lux2 has no {@code Settings} class at all — so there is nothing to read. The three chart
 * lists below are therefore the remake's own defaults, taken VERBATIM from {@code UI_company/Code/Functions.java}
 * {@code f_setResultsUIPresets}, which the remake itself labels <i>"TEMPORARY FUNCTION TO LET ALL CURRENT
 * PROJECTS FUNCTION STILL"</i>. {@code activeMapOverlayTypes} is the fallback list built by
 * {@code Zero_Interface.f_initializeMapOverlayButtons} when settings supply none, including its
 * {@code PARKING_TYPE}-for-residential rule and its forced {@code DEFAULT} at index 0. Both are marked in the
 * emitted payload by {@code source}, so no consumer mistakes a default for a project decision.
 *
 * <p>Names are the remake's {@code OL_ChartTypes} / {@code OL_MapOverlayTypes} literals. Those enums live in the
 * {@code digital_twin_results} library, which is not ported; emitting the literal names keeps the contract
 * diffable against the source without inventing an enum lux2 would then have to keep in sync.
 *
 * <p>Moves to the middle layer when Erik's design lands (Track K, standing G3 constraint).
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class ProjectSettings {

    private ProjectSettings() {}

    /** f_setResultsUIPresets, Energy list (UI_company/Code/Functions.java) — remake default, marked TEMPORARY there. */
    public static final List<String> CHART_TYPES_ENERGY =
            List.of("PROFILES", "BAR_TOTALS", "LOAD_DURATION_CURVES", "SANKEY");

    /** f_setResultsUIPresets, Economic list. */
    public static final List<String> CHART_TYPES_ECONOMIC =
            List.of("ENERGY_COSTS", "CONNECTION_COSTS", "CAPEX_AND_OPEX", "TOTAL_COSTS");

    /** f_setResultsUIPresets, Sustainability list — the field the remake ADDED to Settings. */
    public static final List<String> CHART_TYPES_SUSTAINABILITY = List.of("CO2");

    /**
     * f_initializeMapOverlayButtons fallback when {@code settings.activeMapOverlayTypes()} is empty:
     * DEFAULT + ELECTRICITY_CONSUMPTION + PV_PRODUCTION + GRID_NEIGHBOURS + CONGESTION, plus PARKING_TYPE when
     * {@code project_data.project_type() == RESIDENTIAL}; DEFAULT is force-inserted at index 0.
     */
    public static List<String> activeMapOverlayTypes(boolean residential) {
        return residential
                ? List.of("DEFAULT", "ELECTRICITY_CONSUMPTION", "PV_PRODUCTION", "GRID_NEIGHBOURS", "CONGESTION", "PARKING_TYPE")
                : List.of("DEFAULT", "ELECTRICITY_CONSUMPTION", "PV_PRODUCTION", "GRID_NEIGHBOURS", "CONGESTION");
    }

    /**
     * The {@code settings} block of {@code GET /catalog}. Time values come from the live model; the UI values
     * are the remake defaults, each tagged in {@code source} as {@code "model"} or {@code "remake-default"}.
     */
    public static Map<String, Object> toMap(EnergyModel em, boolean residential) {
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("timeStep_h", em.p_timeParameters.getTimeStep_h());
        m.put("summerWeekNumber", em.p_timeParameters.getSummerWeekNumber());
        m.put("winterWeekNumber", em.p_timeParameters.getWinterWeekNumber());
        m.put("simDuration_h", em.p_timeParameters.getRunEndTime_h() - em.p_timeParameters.getRunStartTime_h());
        m.put("isPublicModel", false); // no Settings object exists headless; the remake's own default is false
        m.put("resultsUISelectedChartTypes_Energy", CHART_TYPES_ENERGY);
        m.put("resultsUISelectedChartTypes_Economic", CHART_TYPES_ECONOMIC);
        m.put("resultsUISelectedChartTypes_Sustainability", CHART_TYPES_SUSTAINABILITY);
        m.put("activeMapOverlayTypes", activeMapOverlayTypes(residential));
        // Provenance per field, so a default is never mistaken for a project decision.
        LinkedHashMap<String, Object> source = new LinkedHashMap<>();
        source.put("timeStep_h", "model");
        source.put("summerWeekNumber", "model");
        source.put("winterWeekNumber", "model");
        source.put("simDuration_h", "model");
        source.put("isPublicModel", "remake-default");
        source.put("resultsUISelectedChartTypes_Energy", "remake-default (f_setResultsUIPresets, marked TEMPORARY upstream)");
        source.put("resultsUISelectedChartTypes_Economic", "remake-default (f_setResultsUIPresets, marked TEMPORARY upstream)");
        source.put("resultsUISelectedChartTypes_Sustainability", "remake-default (f_setResultsUIPresets, marked TEMPORARY upstream)");
        source.put("activeMapOverlayTypes", "remake-default (f_initializeMapOverlayButtons fallback)");
        m.put("source", source);
        return m;
    }
}
