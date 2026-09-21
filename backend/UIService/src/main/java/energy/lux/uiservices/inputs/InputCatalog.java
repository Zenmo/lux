package energy.lux.uiservices.inputs;

import energy.lux.dto.ScenarioMetaData;
import energy.lux.engine.EnergyModel;
import energy.lux.uiservices.ProjectSettings;
import energy.lux.uiservices.scenarios.ScenarioManager;
import energy.lux.uplux.UserScenarioRepository;
import java.util.List;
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
}
