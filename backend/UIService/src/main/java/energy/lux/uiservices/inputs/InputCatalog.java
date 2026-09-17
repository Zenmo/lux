package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCGridBattery;
import energy.lux.uiservices.ProjectSettings;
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
        // This is NOT display order — the tabs and groups of the GET /catalog document are laid out
        // by energy.lux.mapper.CatalogMapper.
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
     * Build the catalog for a loaded model — the main screen's, addressing every connection in it.
     */
    public static InputCatalog forProject(EnergyModel em, ProjectSettings project) {
        SliderScope scope = SliderScope.wholeModel(em);
        return new InputCatalog(
                new ElectricityInputs(em, scope),
                new HeatInputs(em, scope),
                new MobilityInputs(em, scope),
                project
        );
    }

    /**
     * Build a SECOND catalog over one energy hub's members — the same three domain classes, the same slider
     * ids, a narrower {@link SliderScope}. This is `UI_EnergyHub.f_initializeEnergyHubTabs`, which hands its
     * own `UI_Tabs` the hub's coop where the main screen hands it the model.
     *
     * <p>{@code modelCatalog} is the catalog of the SAME model, and only its ordered collections and seeded
     * streams are taken from it: the two catalogs have to agree on which house gets the next PV system, and
     * disagree only about which houses they may touch. See {@link ElectricityInputs}' sharing constructor.
     *
     * <p>Groups with no connection in scope simply do not appear, which is what makes the hub's rail show the
     * house sliders only when a house joined the hub ({@code f_initializeElectricityPages}' {@code hasHouses}).
     */
    public static InputCatalog forEnergyHub(EnergyModel em, InputCatalog modelCatalog, EnergyHubInputs hub) {
        SliderScope scope = hub.scope();
        return new InputCatalog(
                new ElectricityInputs(em, scope, modelCatalog.electricity),
                new HeatInputs(em, scope, modelCatalog.heat),
                new MobilityInputs(em, scope, modelCatalog.mobility),
                modelCatalog.project
        );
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

    /**
     * The project whose UI settings the catalog's {@code settings} block reports, alongside the time
     * values read from the model.
     */
    public ProjectSettings project() {
        return this.project;
    }

    /**
     * Just the VALUES, without the rest of the document: the interface reads them back after every edit, and by
     * then the metadata (labels, ranges, groups) is already known. A reader that cannot produce a finite number
     * falls back to {@link InputDef#defaultValue()} so this and the catalog document name the same number.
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
     * <p><b>INCOMPLETE, deliberately.</b> A scenario is two things: a set of preset percentages pushed into the
     * sliders, and per-project asset activation. Only the second is applied here — until presets land, switching
     * scenario moves the named batteries but leaves every input where the user left it.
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
}
