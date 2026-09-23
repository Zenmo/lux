package energy.lux.uiservices.inputs;

import energy.lux.dto.ScenarioMetaData;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.actors.EnergyCoop;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.uiservices.ProjectSettings;
import energy.lux.uiservices.scenarios.ScenarioManager;
import energy.lux.uplux.UserScenarioRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import static com.anylogic.engine.UtilitiesCollection.findFirst;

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
 * <p>What it decides at construction is which inputs EXIST for this dataset at all — the domain classes
 * gate on whether the model has houses or companies, which vehicle classes those companies own, whether
 * {@code avgPTPower_kWpm2 > 0}, and so on. Those answers are stable across a scenario swap within one
 * dataset, but not by construction: a scenario that adds a vehicle class a project had none of leaves that
 * class without a slider until the catalog is rebuilt.
 *
 * <p><b>Narrowing the connections does NOT change that set.</b> An energy hub is shown the same rail as
 * the whole area — same tabs, same rows, same order — and only the values and ranges those rows report
 * narrow to its members. Which sliders a screen has is a property of the project; which connections they
 * are about is a property of the request.
 *
 * <p><b>Reading and writing the inputs is this class's, not a category's.</b> The server knocks on one
 * door — {@link #currentValues}, {@link #currentRanges}, {@link #applyValue} — and the catalog decides
 * which category answers. Today only {@link #dashboard()} has {@link InputDef}s; when the company screen's
 * controls become {@link InputDef}s too, they join here rather than growing a second write path.
 *
 * <p><b>WHICH connections a call is about is one coop id.</b> Null means the whole model; anything else
 * names an {@link EnergyCoop} the engine holds — the coop behind an energy hub, say. A coop rather than
 * a list of connections because it is one short string on the wire, because the engine already has the
 * concept, and because a hub IS a coop in the source. Resolving it is {@link #connectionsOf}, once per
 * call.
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

    // ------------------------------------------------------------------ which connections to ask about
    /**
     * The connections one coop id names: every connection the model holds when it is null, that coop's
     * members otherwise.
     *
     * <p>Null is the main dashboard — the whole area — exactly as an absent scope has always meant. A coop
     * id is what an energy hub's screen sends, and the coop carries the hub's own collective solar, wind
     * and battery connections as well as the ones the user picked, so the collective sliders have something
     * of their own to drive ({@code f_addSliderEAGridConnections} ends with {@code f_addMemberGCs}).
     *
     * @throws IllegalArgumentException when this model holds no coop by that id — a hub the caller still
     *     believes in but a scenario press or a clear has since taken down
     */
    public List<GridConnection> connectionsOf(EnergyModel em, String coopId) {
        if (coopId == null) {
            return em.f_getAllGridConnections();
        }
        EnergyCoop coop = findFirst(em.pop_energyCoops, c -> c.p_uid.equals(coopId));
        if (coop == null) {
            throw new IllegalArgumentException("unknown coop: " + coopId);
        }
        return coop.f_getMemberGridConnectionsCollectionPointer();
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
     */
    public Map<String, Double> currentValues(EnergyModel em, String coopId) {
        List<GridConnection> gcs = connectionsOf(em, coopId);
        LinkedHashMap<String, Double> out = new LinkedHashMap<>();
        for (InputDef d : getInputObjects()) {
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
    public Map<String, double[]> currentRanges(EnergyModel em, String coopId) {
        List<GridConnection> gcs = connectionsOf(em, coopId);
        LinkedHashMap<String, double[]> out = new LinkedHashMap<>();
        for (InputDef d : getInputObjects()) {
            if (d.range() != null) {
                out.put(d.id(), d.range().read(em, gcs));
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ writing one of them
    /**
     * Move ONE input, over one set of connections.
     *
     * <p>Nothing happens for an id this catalog does not serve, or for an input with no effect (a
     * read-only row like "Bedrijven met overige warmte"). What an input may reach is bounded by the
     * connections it is handed, so a write made from an energy hub moves that hub's members and no one
     * else — the id is the same one the whole area uses.
     *
     * <p>Does NOT recompute the year. One input is one edit; whether a batch of them is worth a run is the
     * caller's decision, and the caller is also what keeps a batch in {@link #getInputObjects()} order —
     * rooftop PV has to land before the home batteries whose denominator is houses-with-PV.
     */
    public void applyValue(EnergyModel em, String inputId, double value, String coopId) {
        InputDef def = byId(inputId);
        if (def == null || def.effect() == null) {
            return;
        }
        List<GridConnection> gcs = connectionsOf(em, coopId);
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
