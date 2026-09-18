package energy.lux.uiservices.inputs;

import energy.lux.dto.ScenarioMetaData;
import energy.lux.engine.EnergyModel;
import energy.lux.uiservices.ProjectSettings;
import energy.lux.uiservices.scenarios.ScenarioManager;
import energy.lux.uplux.UserScenarioRepository;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Everything a project's interface can be asked for, in named PARTS — one per screen the source has:
 *
 * <ul>
 *   <li>{@link #scenarios()} — the scenario list ({@code UI_Scenarios}),</li>
 *   <li>{@link #dashboard()} — the ELECTRICITY, HEAT and MOBILITY tabs ({@code UI_Tabs}),</li>
 *   <li>{@link #energyHub()} — the hub a user has configured, if any ({@code UI_EnergyHub}),</li>
 *   <li>the company screen ({@code UI_company}) — still {@code energy.lux.uiservices.catalog.CompanyCatalog},
 *       the fourth slot, which joins this list when its controls become a scope of one.</li>
 * </ul>
 *
 * <p><b>The dashboard's inputs are the ONLY set of sliders there is.</b> The energy hub does not get a second
 * one: it names a narrower set of connections, and the same {@link InputDef}s answer about those instead. That
 * is what the source does too — {@code UI_EnergyHub} embeds its own {@code UI_Tabs} and initialises it with the
 * hub's coop where the main screen hands it the model — and it is why every read and write here takes a
 * {@link SliderScope} alongside the model.
 *
 * <p><b>One catalog serves a dataset, not one {@link EnergyModel} instance.</b> A dataset produces many of
 * those over a session: the one the loader built, then a fresh deserialized one after every scenario press.
 * Every {@link InputDef} resolves the connections it reads and writes from the instance it is HANDED, through
 * {@code GridConnectionGetters}, and the orders the effects walk live on that same instance
 * ({@code EnergyModel.orderedCollections}). So the catalog survives {@code SimulationSession.em} being replaced,
 * and is built once per session. The hub it holds survives for the same reason: a {@link SliderScope} holds
 * connection IDS, so a hub configured before a scenario press still addresses the same connections after it.
 *
 * <p>What it does still decide at construction is which inputs EXIST for this dataset at all — the domain
 * classes gate on which vehicle classes companies own, whether {@code avgPTPower_kWpm2 > 0}, and so on. Those
 * answers are stable across a scenario swap within one dataset, but not by construction: a scenario that adds
 * a vehicle class a project had none of leaves that class without a slider until the catalog is rebuilt. What
 * is NOT decided here is which of them a given request is SERVED — that is {@link InputDef#isPresent}, asked
 * per scope, and it is what lets a hub of companies simply not have the household page.
 *
 * <p>{@link ProjectSettings} stops here: it says which scenario list a project has and feeds the {@code
 * settings} block of the catalog document, neither of which is any of the parts' business.
 */
public final class InputCatalog {
    private final ScenarioManager scenarios;
    private final DashboardInputs dashboard;
    private final ProjectSettings project;
    /**
     * The hub a user has configured on the map, or {@code null}. Session state rather than a constructor
     * argument, since a hub is made and taken down while the session runs — but it belongs here rather than
     * beside the session's model, because it outlives every model instance exactly as the rest of this class
     * does.
     */
    private EnergyHubInputs energyHub;

    private InputCatalog(ScenarioManager scenarios, DashboardInputs dashboard, ProjectSettings project) {
        this.scenarios = scenarios;
        this.dashboard = dashboard;
        this.project = project;
    }

    /**
     * Build the catalog for a loaded model.
     */
    public static InputCatalog forProject(
            EnergyModel em,
            ProjectSettings project,
            UserScenarioRepository userScenarioRepository
    ) {
        return new InputCatalog(
                new ScenarioManager(project, userScenarioRepository, em),
                new DashboardInputs(em),
                project
        );
    }

    // ------------------------------------------------------------------ the parts
    /**
     * The scenario list, and the presses that swap the model for another of the dataset's.
     */
    public ScenarioManager scenarios() {
        return this.scenarios;
    }

    /**
     * The ELECTRICITY, HEAT and MOBILITY tabs — the sliders themselves, whichever screen is showing them.
     */
    public DashboardInputs dashboard() {
        return this.dashboard;
    }

    /**
     * The hub this session holds, or {@code null} when there is none.
     */
    public EnergyHubInputs energyHub() {
        return this.energyHub;
    }

    /**
     * Put a hub together from the connections a user picked. Re-configuring replaces the previous hub; the
     * values already in the model stay where they are, since a hub is a VIEW on the model, not a copy of it.
     *
     * @throws IllegalArgumentException for an unknown connection, or fewer than two of them
     */
    public EnergyHubInputs configureEnergyHub(EnergyModel em, Collection<String> gridConnectionIds) {
        this.energyHub = EnergyHubInputs.configure(em, gridConnectionIds);
        return this.energyHub;
    }

    /**
     * Take the hub down. Only ever because the interface asked — a model swap does not need it.
     */
    public void clearEnergyHub() {
        this.energyHub = null;
    }

    /**
     * WHICH connections a request addresses: the hub's members when it asks for the hub, every connection the
     * model holds otherwise.
     *
     * <p>Asked for explicitly rather than inferred from "a hub exists", so that {@code GET /catalog} keeps
     * meaning one thing, both scopes stay readable at any time, and no unrelated endpoint starts behaving
     * differently because a hub was configured somewhere else in the interface.
     *
     * @throws IllegalStateException when the hub is asked for and none is configured
     */
    public SliderScope scopeFor(boolean energyHub) {
        if (!energyHub) {
            return SliderScope.wholeModel();
        }
        EnergyHubInputs hub = this.energyHub;
        if (hub == null) {
            throw new IllegalStateException("no energy hub is configured in this session");
        }
        return hub.scope();
    }

    /**
     * The project whose UI settings the catalog's {@code settings} block reports, alongside the time
     * values read from the model.
     */
    public ProjectSettings project() {
        return this.project;
    }

    // ------------------------------------------------------------------ the inputs, for one scope
    /**
     * Every input the dashboard defines, in apply order: electricity first, then heat, then mobility.
     *
     * <p>All of them, for any scope — {@link InputDef#isPresent} is what says whether a given one is served,
     * and the callers below each ask it.
     */
    public List<InputDef> getInputObjects() {
        return this.dashboard.getInputObjects();
    }

    ////Scenarios
    public List<ScenarioMetaData> getScenariosMetaDataKotlin() {
        return this.scenarios.getScenariosMetaDataKotlin();
    }

    public EnergyModel applyScenarioByUUID(UUID scenarioUUID, EnergyModel em) {
        return this.scenarios.applyScenarioByUUID(scenarioUUID, em);
    }

    /**
     * Just the VALUES, without the rest of the document: the interface reads them back after every edit, and by
     * then the metadata (labels, ranges, groups) is already known. A reader that cannot produce a finite number
     * falls back to {@link InputDef#defaultValue()} so this and the catalog document name the same number.
     *
     * <p>An input this scope is not served is absent here too, for the same reason it is absent from the
     * document: reading it would answer about connections the screen is not showing.
     */
    public Map<String, Double> currentValues(EnergyModel em, SliderScope scope) {
        LinkedHashMap<String, Double> out = new LinkedHashMap<>();
        for (InputDef d : getInputObjects()) {
            if (!d.isPresent(em, scope)) {
                continue;
            }
            double v = d.reader() != null ? d.reader().read(em, scope) : Double.NaN;
            out.put(d.id(), Double.isFinite(v) ? v : d.defaultValue());
        }
        return out;
    }

    /**
     * Only the inputs whose RANGE comes from model state. That range moves: convert more companies to a heat
     * pump and there is less left to convert, so the ceiling of the other heat rows drops. The interface reads
     * them back after every edit, so a control can never be pushed past where the source can still go.
     */
    public Map<String, double[]> currentRanges(EnergyModel em, SliderScope scope) {
        LinkedHashMap<String, double[]> out = new LinkedHashMap<>();
        for (InputDef d : getInputObjects()) {
            if (d.range() != null && d.isPresent(em, scope)) {
                out.put(d.id(), d.range().read(em, scope));
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ POST /values
    /**
     * Apply a map of {@code inputId -> value} to one scope. Unknown ids are ignored. Does NOT recompute (the
     * server batches).
     *
     * <p><b>An input the scope is not served is skipped</b>, not applied to whatever it would have reached.
     * That is what makes one set of inputs safe to serve to two screens: a value the hub's rail could never
     * have shown cannot move anything from the hub, however it got into the request.
     */
    public void applyValues(EnergyModel em, Map<String, Double> values, SliderScope scope) {
        for (InputDef d : getInputObjects()) {
            Double v = values.get(d.id());
            if (v != null && d.effect() != null && d.isPresent(em, scope)) {
                d.effect().apply(em, v, scope);
                // faithful: f_resetSettings refreshes activeAssetFlows per effect
                em.f_updateActiveAssetsMetaData();
            }
        }
    }
}
