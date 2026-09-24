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
 * Everything a project's interface can be asked for, in three categories — one per screen:
 *
 * <ul>
 *   <li>{@link #scenarios()} — the scenario list ({@code UI_Scenarios})</li>
 *   <li>{@link #mainInterface()} — the ELECTRICITY, HEAT and MOBILITY tabs ({@code UI_Tabs})</li>
 *   <li>{@link #company()} — one connection's own controls ({@code UI_company})</li>
 * </ul>
 *
 * <p>An energy hub is NOT a category: it serves no sliders of its own, only a narrower set of CONNECTIONS
 * for the ones {@link #mainInterface()} already has. It lives on the session — see {@link EnergyHubInputs}.
 *
 * <p><b>Which inputs exist is settled at construction</b>, from the project: has it houses, companies,
 * trucks? Narrowing the connections does not change that set. A hub sees the same rail as the whole area,
 * same rows in the same order; only the values and ranges narrow.
 *
 * <p><b>One catalog per dataset, not per model.</b> A scenario press deserializes a new {@link EnergyModel},
 * but every {@link InputDef} resolves its connections from what it is HANDED, so the catalog survives it.
 *
 * <p>Reading and writing go through this class — {@link #currentValues}, {@link #currentRanges},
 * {@link #applyValue} — rather than through a category, so the company screen's controls can join later
 * instead of growing a second write path.
 */
public final class InputCatalog {
    private final ScenarioManager scenarios;
    private final MainInterfaceInputs mainInterface;
    private final CompanyInputs company;
    private final ProjectSettings project;

    private InputCatalog(
            ScenarioManager scenarios,
            MainInterfaceInputs mainInterface,
            CompanyInputs company,
            ProjectSettings project
    ) {
        this.scenarios = scenarios;
        this.mainInterface = mainInterface;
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
                new MainInterfaceInputs(em),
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
    public MainInterfaceInputs mainInterface() {
        return this.mainInterface;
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
     * Every input the mainInterface defines, in apply order — {@link MainInterfaceInputs#getInputObjects()}.
     */
    public List<InputDef> getInputObjects() {
        return this.mainInterface.getInputObjects();
    }

    // ------------------------------------------------------------------ which connections to ask about
    /**
     * The connections a coop id names: every connection the model holds when it is null, that coop's
     * members otherwise.
     *
     * @throws IllegalArgumentException when this model holds no coop by that id — a selection the caller
     *     still believes in but a clear has since taken down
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
     * Just the VALUES: the interface reads them back after every edit, by which point the labels, ranges
     * and groups are already known. A reader that cannot produce a finite number falls back to
     * {@link InputDef#defaultValue()}, so this and the catalog document always agree.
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
     * Only the inputs whose RANGE comes from model state, which moves: convert more companies to a heat
     * pump and there is less left to convert, so the other heat rows' ceiling drops. Read back after every
     * edit, so a control can never be pushed past where the model can still go.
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
     * Move ONE input, over one set of connections. Nothing happens for an id this catalog does not serve,
     * or for a read-only row.
     *
     * <p>What an input may reach is bounded by the connections it is handed, so a write made from a hub
     * moves that hub's members and nobody else — even though the slider id is the one the whole area uses.
     *
     * <p>Does NOT recompute the year. Batching is the caller's job, and so is keeping a batch in
     * {@link #getInputObjects()} order: rooftop PV must land before the home batteries whose denominator is
     * houses-with-PV.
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
