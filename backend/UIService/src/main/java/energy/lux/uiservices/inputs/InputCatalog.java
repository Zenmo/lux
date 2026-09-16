package energy.lux.uiservices.inputs;

import energy.lux.dto.ScenarioMetaData;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GCGridBattery;
import energy.lux.loader.User;
import energy.lux.uiservices.ProjectSettings;
import energy.lux.uiservices.scenarios.ScenarioManager;
import energy.lux.uplux.UserScenarioRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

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
    private final ScenarioManager scenarioManager;
    private final ProjectSettings project;
    private final List<InputDef> inputObjects;

    private InputCatalog(
            ElectricityInputs electricity,
            HeatInputs heat,
            MobilityInputs mobility,
            ScenarioManager scenarioManager,
            ProjectSettings project
    ) {
        this.electricity = electricity;
        this.heat = heat;
        this.mobility = mobility;
        this.scenarioManager = scenarioManager;
        this.project = project;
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
    }

    /**
     * Build the catalog for a loaded model.
     */
    public static InputCatalog forProject(EnergyModel em, ProjectSettings project, UserScenarioRepository userScenarioRepository) {
        return new InputCatalog(new ElectricityInputs(em), new HeatInputs(em), new MobilityInputs(em), new ScenarioManager(project, userScenarioRepository, em), project);
    }

    /**
     * Every input this project serves, electricity first, then heat, then mobility.
     */
    public List<InputDef> getInputObjects() {
        return this.inputObjects;
    }


    ////Scenarios
    public List<ScenarioMetaData> getScenariosMetaDataKotlin() {
        return this.scenarioManager.getScenariosMetaDataKotlin();
    }
    public void applyScenarioByUUID(UUID scenarioUUID, EnergyModel em) {
        this.scenarioManager.applyScenarioByUUID(scenarioUUID, em);
    }
    public ScenarioManager setScenarioManager(){
        return scenarioManager;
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



}
