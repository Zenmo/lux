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
 * <p><b>One catalog serves a dataset, not one {@link EnergyModel} instance.</b> A dataset produces many of
 * those over a session: the one the loader built, then a fresh deserialized one after every scenario press.
 * Every {@link InputDef} resolves the connections it reads and writes from the instance it is HANDED, through
 * {@code GridConnectionGetters}, and the orders the effects walk live on that same instance
 * ({@code EnergyModel.orderedCollections}). So the catalog survives {@code SimulationSession.em} being replaced,
 * and is built once per session.
 *
 * <p>What it does still decide at construction is COMPOSITION: which inputs exist at all. The domain classes
 * gate on the instance they are built from — houses, companies or public chargers present, {@code avgPTPower_kWpm2
 * > 0}, which vehicle classes companies own. Those answers are stable across a scenario swap within one dataset,
 * but not by construction: a scenario that adds a vehicle class a project had none of leaves that class without
 * a slider until the catalog is rebuilt.
 *
 * <p>The three domain instances are held rather than discarded. They own the seeded RNGs the cooking, airco and
 * private-EV effects draw from — session streams, not model state — and it keeps them reachable for tests and
 * gives the pending vehicles-per-charger handover somewhere to be passed in ({@code new MobilityInputs(em,
 * vehiclesPerCharger)}).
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
    public static InputCatalog forProject(
            EnergyModel em,
            ProjectSettings project,
            UserScenarioRepository userScenarioRepository
    ) {
        SliderScope scope = SliderScope.wholeModel();
        return new InputCatalog(
                new ElectricityInputs(em, scope),
                new HeatInputs(em, scope),
                new MobilityInputs(em, scope),
                new ScenarioManager(project, userScenarioRepository, em),
                project
        );
    }

    /**
     * A SECOND catalog over one energy hub's members — the same three domain classes and the same slider ids,
     * over a narrower {@link SliderScope}. This is {@code UI_EnergyHub.f_initializeEnergyHubTabs}, which hands
     * its own {@code UI_Tabs} the hub's coop where the main screen hands it the model.
     *
     * <p>It inherits everything this class says about itself: the inputs resolve their connections from the
     * model they are handed, the orders they walk live on that model, and the scope holds member IDS. So a hub
     * catalog survives a scenario press exactly as the project's own does, and neither has to be rebuilt.
     *
     * <p>Groups with no connection in scope simply do not appear, which is what makes the hub's rail show the
     * house sliders only when a house joined the hub ({@code f_initializeElectricityPages}' {@code hasHouses}).
     *
     * <p>The scenario manager is SHARED with the project's catalog: a hub is a view on one model, and which
     * scenario that model is in is not the hub's to decide.
     */
    public static InputCatalog forEnergyHub(EnergyModel em, InputCatalog projectCatalog, SliderScope scope) {
        return new InputCatalog(
                new ElectricityInputs(em, scope),
                new HeatInputs(em, scope),
                new MobilityInputs(em, scope),
                projectCatalog.scenarioManager,
                projectCatalog.project
        );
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

    public EnergyModel applyScenarioByUUID(UUID scenarioUUID, EnergyModel em) {
        return this.scenarioManager.applyScenarioByUUID(scenarioUUID, em);
    }

    public ScenarioManager getScenarioManager() {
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
