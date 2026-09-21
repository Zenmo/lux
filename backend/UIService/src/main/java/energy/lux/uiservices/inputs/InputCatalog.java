package energy.lux.uiservices.inputs;

import energy.lux.dto.ScenarioMetaData;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.uiservices.ProjectSettings;
import energy.lux.uiservices.scenarios.ScenarioManager;
import energy.lux.uplux.UserScenarioRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Everything a project's interface can be asked for, in three CATEGORIES — one per screen the source has:
 *
 * <ul>
 *   <li>{@link #scenarios()} — the scenario list ({@code UI_Scenarios}),</li>
 *   <li>{@link #dashboard()} — the ELECTRICITY, HEAT and MOBILITY tabs ({@code UI_Tabs}),</li>
 *   <li>{@link #company()} — one connection's own controls ({@code UI_company}).</li>
 * </ul>
 *
 * <p><b>The energy hub is not among them, because it is not a set of inputs.</b> It serves no sliders of
 * its own: it is a narrower set of CONNECTIONS for the sliders {@link #dashboard()} already has, which is
 * exactly what the source does — {@code UI_EnergyHub} embeds its own {@code UI_Tabs} and initialises it
 * with the hub's coop where the main screen hands it the model. So a hub is a scope
 * ({@link EnergyHubInputs}, held by the session), never a category.
 *
 * <p><b>One catalog serves a dataset, not one {@link EnergyModel} instance.</b> A dataset produces many of
 * those over a session: the one the loader built, then a fresh deserialized one after every scenario press.
 * Every {@link InputDef} resolves the connections it reads and writes from what it is HANDED, and the
 * orders the effects walk live on the model instance itself ({@code EnergyModel.orderedCollections}). So
 * the catalog survives {@code SimulationSession.em} being replaced, and is built once per session.
 *
 * <p>What it does still decide at construction is which inputs EXIST for this dataset at all — the domain
 * classes gate on which vehicle classes companies own, whether {@code avgPTPower_kWpm2 > 0}, and so on.
 * Those answers are stable across a scenario swap within one dataset, but not by construction: a scenario
 * that adds a vehicle class a project had none of leaves that class without a slider until the catalog is
 * rebuilt. What is NOT decided here is which of them a given request is SERVED — that is
 * {@link InputDef#isPresent}, asked per set of connections, and it is what lets a hub of companies simply
 * not have the household page.
 *
 * <p><b>Reading and writing the inputs is this class's, not a category's.</b> The server knocks on one
 * door — {@link #currentValues}, {@link #currentRanges}, {@link #applyValue} — and the catalog decides
 * which category answers. Today only {@link #dashboard()} has {@link InputDef}s; when the company screen's
 * controls become {@link InputDef}s too, they join here rather than growing a second write path.
 *
 * <p><b>Ids in, connections inside.</b> A scope arrives as connection IDS — that is what survives
 * {@code SimulationSession.em} being replaced by a scenario press, and what the wire already speaks — and
 * {@link GridConnectionScopes#resolve} turns them into connections once per call, in the order given.
 *
 * <p>{@link ProjectSettings} stops here: it says which scenario list a project has and feeds the {@code
 * settings} block of the catalog document, neither of which is any of the categories' business.
 */
public final class InputCatalog {
    private final ScenarioManager scenarios;
    private final DashboardInputs dashboard;
    private final CompanyInputs company;
    private final ProjectSettings project;

    private InputCatalog(
            ScenarioManager scenarios,
            DashboardInputs dashboard,
            CompanyInputs company,
            ProjectSettings project
    ) {
        this.scenarios = scenarios;
        this.dashboard = dashboard;
        this.company = company;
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
                new CompanyInputs(),
                project
        );
    }

    // ------------------------------------------------------------------ the categories
    /**
     * The scenario list, and the presses that swap the model for another of the dataset's.
     */
    public ScenarioManager scenarios() {
        return this.scenarios;
    }

    /**
     * The ELECTRICITY, HEAT and MOBILITY tabs — the sliders themselves, whichever screen is showing them
     * and whichever connections it is showing them over.
     */
    public DashboardInputs dashboard() {
        return this.dashboard;
    }

    /**
     * One connection's own controls, the per-company screen.
     */
    public CompanyInputs company() {
        return this.company;
    }

    /**
     * The project whose UI settings the catalog's {@code settings} block reports, alongside the time
     * values read from the model.
     */
    public ProjectSettings project() {
        return this.project;
    }

    // ------------------------------------------------------------------ convenience
    /**
     * Every input the dashboard defines, in apply order — {@link DashboardInputs#getInputObjects()}.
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

    // ------------------------------------------------------------------ reading the inputs
    /**
     * Just the VALUES, without the rest of the document: the interface reads them back after every edit,
     * and by then the metadata (labels, ranges, groups) is already known. A reader that cannot produce a
     * finite number falls back to {@link InputDef#defaultValue()} so this and the catalog document name
     * the same number.
     *
     * <p>An input these connections are not served is absent here too, for the same reason it is absent
     * from the document: reading it would answer about connections the screen is not showing.
     */
    public Map<String, Double> currentValues(EnergyModel em, List<String> gridConnectionIds) {
        List<GridConnection> gcs = GridConnectionScopes.resolve(em, gridConnectionIds);
        LinkedHashMap<String, Double> out = new LinkedHashMap<>();
        for (InputDef d : getInputObjects()) {
            if (!d.isPresent(em, gcs)) {
                continue;
            }
            double v = d.reader() != null ? d.reader().read(em, gcs) : Double.NaN;
            out.put(d.id(), Double.isFinite(v) ? v : d.defaultValue());
        }
        return out;
    }

    /**
     * Only the inputs whose RANGE comes from model state. That range moves: convert more companies to a
     * heat pump and there is less left to convert, so the ceiling of the other heat rows drops. The
     * interface reads them back after every edit, so a control can never be pushed past where the source
     * can still go.
     */
    public Map<String, double[]> currentRanges(EnergyModel em, List<String> gridConnectionIds) {
        List<GridConnection> gcs = GridConnectionScopes.resolve(em, gridConnectionIds);
        LinkedHashMap<String, double[]> out = new LinkedHashMap<>();
        for (InputDef d : getInputObjects()) {
            if (d.range() != null && d.isPresent(em, gcs)) {
                out.put(d.id(), d.range().read(em, gcs));
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ writing one of them
    /**
     * Move ONE input, over one set of connections.
     *
     * <p>Nothing happens for an id this catalog does not serve, for an input with no effect (a read-only
     * row like "Bedrijven met overige warmte"), or for one these connections are not served — that last
     * check is what makes a single set of inputs safe to show on two screens: a value the hub's rail could
     * never have displayed cannot move anything from the hub, however it got into the request.
     *
     * <p>Does NOT recompute the year. One input is one edit; whether a batch of them is worth a run is the
     * caller's decision, and the caller is also what keeps a batch in {@link #getInputObjects()} order —
     * rooftop PV has to land before the home batteries whose denominator is houses-with-PV.
     */
    public void applyValue(EnergyModel em, String inputId, double value, List<String> gridConnectionIds) {
        InputDef def = byId(inputId);
        if (def == null || def.effect() == null) {
            return;
        }
        List<GridConnection> gcs = GridConnectionScopes.resolve(em, gridConnectionIds);
        if (!def.isPresent(em, gcs)) {
            return;
        }
        def.effect().apply(em, value, gcs);
        // faithful: f_resetSettings refreshes activeAssetFlows per effect
        em.f_updateActiveAssetsMetaData();
    }

    /** The definition this id names, or {@code null}. */
    private InputDef byId(String inputId) {
        for (InputDef d : getInputObjects()) {
            if (d.id().equals(inputId)) {
                return d;
            }
        }
        return null;
    }
}
