package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCGridBattery;
import energy.lux.uiservices.ProjectSettings;
import energy.lux.uiservices.catalog.InfoTexts;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Every {@link InputDef} a project serves, in one place: the three domain classes each build their own half of
 * the interface, this puts them end to end and is what the server talks to.
 *
 * <p><b>One catalog belongs to one model.</b> The domain classes capture per-session state at construction —
 * the ordered collections the effects walk, the seeded RNGs, the grid-connection lists the readers count over —
 * so a catalog is only valid for the {@link EnergyModel} it was built from. Swap the model (a fresh load for a
 * businesspark scenario, say) and build a new catalog against it; do not carry the old one over.
 *
 * <p>The three domain instances are held rather than discarded. The effect lambdas capture them anyway, so this
 * does not change what stays alive — it makes the ownership of those ordered collections explicit instead of
 * implicit in a closure, keeps them reachable for tests, and gives the pending vehicles-per-charger handover
 * somewhere to be passed in ({@code new MobilityInputs(em, vehiclesPerCharger)}).
 *
 * <p>{@link ProjectSettings} stops here: it says which scenario list a project has and feeds the {@code settings}
 * block of the catalog document, neither of which is any of the domain classes' business.
 */
public final class InputCatalog {
    /**
     * The real tab &rarr; group layout, recovered from the tab-agents' presentation XML (Level.level.xml). Each
     * input carries its source group id; this list gives the display order + labels and which tab each group
     * belongs to, so the frontend renders the SAME logical grouping as AnyLogic instead of an ad-hoc flat list.
     * Groups that end up with no input are skipped, which is what makes the presence-gating visible: a project
     * without houses simply has no "Woningen" page.
     *
     * <p>Read ONLY by {@link #toMap} — it is display order. {@link #applyValues} walks the inputs in their own
     * insertion order and never touches this list, so nothing here can move a calculation.
     */
    private record GroupDef(String id, String tab, String tabLabel, String groupLabel) {}

    private static final List<GroupDef> GROUP_ORDER = List
        .of(
                // Electricity — order = the ADD-ORDER of f_initializeElectricityPages: households -> companies ->
                // collective, with collective ALWAYS last.
                new GroupDef("el_households", "electricity", "Elektriciteit", "Huizen"),
                new GroupDef("el_companies", "electricity", "Elektriciteit", "Bedrijven"),
                new GroupDef("el_collective", "electricity", "Elektriciteit", "Collectief"),
                // Heat tab (appears as soon as one of its groups is filled).
                new GroupDef("wm_households", "warmte", "Warmte", "Woningen"),
                new GroupDef("wm_companies", "warmte", "Warmte", "Bedrijven"),
                // Mobility — ADD-ORDER of f_initializeMobilityPages. The two company vehicle-mix pages carry the
                // SAME name on purpose: toMap counts how many groups on a tab share a name and appends "(i/n)" as
                // soon as there is more than one, so a project that fills only one of them keeps the name bare.
                new GroupDef("mob_households1", "mobility", "Mobiliteit", "Privé geparkeerde autos"),
                new GroupDef("mob_households2", "mobility", "Mobiliteit", "Publieke laadpalen"),
                new GroupDef("mob_companies1", "mobility", "Mobiliteit", "Bedrijven - algemeen"),
                new GroupDef("mob_companies2", "mobility", "Mobiliteit", "Bedrijven - voertuigmix"),
                new GroupDef("mob_companies3", "mobility", "Mobiliteit", "Bedrijven - voertuigmix")
        );
    private static final String DEFAULT_SCENARIO = "Huidige situatie";
    private final ElectricityInputs electricity;
    private final HeatInputs heat;
    private final MobilityInputs mobility;
    private final ProjectSettings project;
    private final boolean residential;
    private final List<InputDef> inputObjects;
    private final List<String> scenarios;

    private InputCatalog(
            ElectricityInputs electricity,
            HeatInputs heat,
            MobilityInputs mobility,
            ProjectSettings project
    ) {
        this.electricity = electricity;
        this.heat = heat;
        this.mobility = mobility;
        this.project = project;
        this.residential = project.residential();
        // Insertion order is load-bearing wherever one input's reader counts over what another one just changed:
        // rooftop PV must land before the home batteries whose denominator is houses-with-PV. Both sit inside
        // ElectricityInputs in that order, and the domains do not interleave, so appending them is enough.
        // This is NOT display order — that comes from GROUP_ORDER when the document is serialized.
        List<InputDef> all = new ArrayList<>();
        all.addAll(electricity.getInputObjects());
        all.addAll(heat.getInputObjects());
        all.addAll(mobility.getInputObjects());
        this.inputObjects = List.copyOf(all);

        this.scenarios = residential
                ? List.of("Huidige situatie", "2030: Netcongestie", "2030: Oplossing", "Custom")
                : List.of("Huidige situatie", "Toekomstplannen", "Buurtbatterij", "Waterstof", "Custom");
    }

    /**
     * Build the catalog for a loaded model.
     */
    public static InputCatalog forProject(EnergyModel em, ProjectSettings project) {
        return new InputCatalog(new ElectricityInputs(em), new HeatInputs(em), new MobilityInputs(em), project);
    }

    /**
     * Every input this project serves, electricity first, then heat, then mobility.
     */
    public List<InputDef> getInputObjects() {
        return this.inputObjects;
    }

    public List<String> scenarios() {
        return this.scenarios;
    }

    // ------------------------------------------------------------------ GET /catalog
    /**
     * The {@code GET /catalog} document: scenario list, project settings, help texts, and the real
     * tab&rarr;group&rarr;input layout. Emits {@code tabs: [{id,label, groups:[{id,label, sliders:[...]}]}]}.
     */
    public Map<String, Object> toMap(EnergyModel em, String currentScenario) {
        LinkedHashMap<String, Object> root = new LinkedHashMap<>();
        root.put("scenario", currentScenario != null ? currentScenario : DEFAULT_SCENARIO);
        root.put("scenarios", scenarios);
        root.put("settings", settingsMap(em));
        root.put("infoTexts", InfoTexts.all());
        // Bucket the inputs by their group id, preserving first-seen order within a group.
        LinkedHashMap<String, List<Object>> byGroup = new LinkedHashMap<>();
        for (InputDef d : inputObjects) {
            Map<String, Object> inputMap = d.toMap(em);
            // The info-icon wiring of the remake tab XMLs — the KEY only, so the text is not duplicated per
            // input (the frontend looks it up in root.infoTexts).
            String infoKey = InfoTexts.infoKey(d.id(), residential);
            if (infoKey != null) {
                inputMap.put("infoKey", infoKey);
            }
            byGroup
                .computeIfAbsent(d.group(), k -> new ArrayList<>())
                .add(inputMap);
        }
        // Two groups on the SAME tab with the SAME name are two pages of one thing and get "(i/n)" appended;
        // if only one of them is filled the name stays bare. Only groups that actually received inputs count,
        // so the numbering follows the presence-gating on its own. No id is hardcoded here.
        Map<String, Map<String, Integer>> sameNameTotal = new LinkedHashMap<>();
        for (GroupDef g : GROUP_ORDER) {
            List<Object> gs = byGroup.get(g.id());
            if (gs != null && !gs.isEmpty()) {
                sameNameTotal
                    .computeIfAbsent(g.tab(), k -> new LinkedHashMap<>())
                    .merge(g.groupLabel(), 1, Integer::sum);
            }
        }
        Map<String, Map<String, Integer>> sameNameSeen = new LinkedHashMap<>();
        // Walk GROUP_ORDER, nesting each non-empty group under its tab (tabs appear in first-seen order).
        LinkedHashMap<String, LinkedHashMap<String, Object>> tabsById = new LinkedHashMap<>();
        for (GroupDef g : GROUP_ORDER) {
            List<Object> groupInputs = byGroup.get(g.id());
            if (groupInputs == null || groupInputs.isEmpty()) {
                continue;
            }
            LinkedHashMap<String, Object> tab = tabsById.computeIfAbsent(g.tab(), k -> {
                LinkedHashMap<String, Object> t = new LinkedHashMap<>();
                t.put("id", g.tab());
                t.put("label", g.tabLabel());
                t.put("groups", new ArrayList<Object>());
                return t;
            });
            int sameName = sameNameTotal.get(g.tab()).get(g.groupLabel());
            String groupLabel = g.groupLabel();
            if (sameName > 1) {
                int i =
                        sameNameSeen
                    .computeIfAbsent(g.tab(), k -> new LinkedHashMap<>())
                    .merge(g.groupLabel(), 1, Integer::sum);
                groupLabel = groupLabel + " (" + i + "/" + sameName + ")";
            }
            LinkedHashMap<String, Object> group = new LinkedHashMap<>();
            group.put("id", g.id());
            group.put("label", groupLabel);
            group.put("sliders", groupInputs);
            @SuppressWarnings("unchecked")
            List<Object> groups = (List<Object>) tab.get("groups");
            groups.add(group);
        }
        root.put("tabs", new ArrayList<>(tabsById.values()));
        return root;
    }

    /**
     * Just the VALUES, without the rest of the document: the interface reads them back after every edit, and by
     * then the metadata (labels, ranges, groups) is already known. Same defaultValue fall-back as
     * {@link InputDef#toMap} for a reader that cannot produce a finite number, so both paths name the same number.
     */
    public Map<String, Double> currentValues(EnergyModel em) {
        LinkedHashMap<String, Double> out = new LinkedHashMap<>();
        for (InputDef d : inputObjects) {
            double v = d.reader() != null ? d.reader().read(em) : Double.NaN;
            out.put(d.id(), Double.isFinite(v) ? v : d.defaultValue());
        }
        return out;
    }

    /**
     * Only the inputs whose RANGE comes from model state. That range moves: convert more companies to a heat
     * pump and there is less left to convert, so the ceiling of the other heat rows drops. The interface reads
     * them back after every edit, so a control can never be pushed past where the source can still go.
     */
    public Map<String, double[]> currentRanges(EnergyModel em) {
        LinkedHashMap<String, double[]> out = new LinkedHashMap<>();
        for (InputDef d : inputObjects) {
            if (d.range() != null) {
                out.put(d.id(), d.range().read(em));
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ POST /values
    /**
     * Apply a map of {@code inputId -> value}. Unknown ids are ignored. Does NOT recompute (the server batches).
     */
    public void applyValues(EnergyModel em, Map<String, Double> values) {
        for (InputDef d : inputObjects) {
            Double v = values.get(d.id());
            if (v != null && d.effect() != null) {
                d.effect().apply(em, v);
                // faithful: f_resetSettings refreshes activeAssetFlows per effect
                em.f_updateActiveAssetsMetaData();
            }
        }
    }

    /**
     * Apply a named scenario.
     *
     * <p><b>INCOMPLETE, deliberately.</b> A scenario is two things in the source: a set of preset percentages
     * pushed into the sliders, and per-project asset activation. Only the second is here. The preset half lived
     * on the old catalog as a {@code presets} map hanging off every slider definition, which is not how the
     * scenarios are being modelled going forward — until that lands, switching scenario moves the named
     * batteries but leaves every input where the user left it.
     */
    public void applyScenario(EnergyModel em, String scenario) {
        applyScenarioAssetActivation(em, scenario);
    }

    /**
     * f_setScenario_*_Demo_Woonwijk named-asset activation (LUX_Demo_Woonwijk.alp:1680-1719): the buurtbatterijen
     * B1/B2/B3 are PAUSED for "Huidige situatie" and "2030: Netcongestie" and ACTIVE for "2030: Oplossing" — the
     * only physics difference between Netcongestie and Oplossing besides the home-battery slider. Residential
     * only; "Custom" (and any non-residential project) leaves asset activation untouched.
     */
    private void applyScenarioAssetActivation(EnergyModel em, String scenario) {
        if (!residential) {
            return;
        }
        boolean active;
        switch (scenario) {
            case "Huidige situatie":
            case "2030: Netcongestie":
                active = false;
                break;
            case "2030: Oplossing":
                active = true;
                break;
            default:
                // Custom / unknown: no change
                return;
        }
        setNamedBatteryActive(em, "B1", active);
        setNamedBatteryActive(em, "B2", active);
        setNamedBatteryActive(em, "B3", active);
    }

    /**
     * Toggle a named grid battery (by p_gridConnectionID) active/paused via the ported f_setActive.
     */
    private static void setNamedBatteryActive(EnergyModel em, String id, boolean active) {
        for (GCGridBattery bat : em.GridBatteries) {
            if (id.equals(bat.p_gridConnectionID)) {
                bat.f_setActive(active, em.p_timeParameters, em.p_timeVariables);
                return;
            }
        }
        // (Not found: Woonwijk always has B1/B2/B3, so this guard is a headless-safety no-op.)
    }

    // ------------------------------------------------------------------ settings block
    /**
     * The {@code settings} block of {@code GET /catalog}. Time values are read from the LIVE MODEL — a value
     * served here is one the engine actually ran with, not a default someone hopes matches. The rest comes from
     * the project's own settings.
     *
     * <p><b>Provenance.</b> Each field is tagged in {@code source}. {@code "model"} means read off the running
     * engine. {@code "project"} means read off {@link ProjectSettings} — but note its UI fields carry
     * {@code @Builder.Default} values, and a lombok default is INDISTINGUISHABLE at runtime from a project that
     * set the same value deliberately. So {@code "project"} means "this is what the project object says", not
     * "someone chose this".
     *
     * <p>The AnyLogic Settings fields NOT served stay unserved: reloadDatabase, createCurrentElectricityEA,
     * runHeadlessAtStartup and gridNodeProfileLoaderType are loader concerns the frontend cannot act on.
     * {@code showKPISummary} is deliberately ABSENT — that feature is gone end to end; do not reintroduce it.
     */
    private Map<String, Object> settingsMap(EnergyModel em) {
        LinkedHashMap<String, Object> m = new LinkedHashMap<>();
        m.put("timeStep_h", em.p_timeParameters.getTimeStep_h());
        m.put("summerWeekNumber", em.p_timeParameters.getSummerWeekNumber());
        m.put("winterWeekNumber", em.p_timeParameters.getWinterWeekNumber());
        m.put("simDuration_h", em.p_timeParameters.getRunEndTime_h() - em.p_timeParameters.getRunStartTime_h());
        m.put("isPublicModel", project.is_public_model());
        m.put("resultsUISelectedChartTypes_Energy", project.results_ui_selected_chart_types_energy());
        m.put("resultsUISelectedChartTypes_Economic", project.results_ui_selected_chart_types_economic());
        m.put("resultsUISelectedChartTypes_Sustainability", project.results_ui_selected_chart_types_sustainability());
        m.put("activeMapOverlayTypes", project.active_map_overlay_types());
        LinkedHashMap<String, Object> source = new LinkedHashMap<>();
        source.put("timeStep_h", "model");
        source.put("summerWeekNumber", "model");
        source.put("winterWeekNumber", "model");
        source.put("simDuration_h", "model");
        source.put("isPublicModel", "project");
        source.put("resultsUISelectedChartTypes_Energy", "project");
        source.put("resultsUISelectedChartTypes_Economic", "project");
        source.put("resultsUISelectedChartTypes_Sustainability", "project");
        source.put("activeMapOverlayTypes", "project");
        m.put("source", source);
        return m;
    }
}
