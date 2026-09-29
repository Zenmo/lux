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

public final class InputCatalog {
    private final ScenarioManager scenarios;
    private final MainInterfaceInputs mainInterface;
    private final CompanyInputs company;
    private final CustomGcInputs customGc;
    private final ProjectSettings project;

    private InputCatalog(
            ScenarioManager scenarios,
            MainInterfaceInputs mainInterface,
            CompanyInputs company,
            CustomGcInputs customGc,
            ProjectSettings project
    ) {
        this.scenarios = scenarios;
        this.mainInterface = mainInterface;
        this.company = company;
        this.customGc = customGc;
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
                new CustomGcInputs(),
                project
        );
    }

    public ScenarioManager scenarios() {
        return this.scenarios;
    }

    public MainInterfaceInputs mainInterface() {
        return this.mainInterface;
    }

    public CompanyInputs company() {
        return this.company;
    }

    /** The settings of the solar parks, wind parks and batteries a user draws on the map. */
    public CustomGcInputs customGc() {
        return this.customGc;
    }

    /**
     * The project whose UI settings the catalog's {@code settings} block reports, alongside the time
     * values read from the model.
     */
    public ProjectSettings project() {
        return this.project;
    }

    public List<InputDef> getInputObjects() {
        return this.mainInterface.getInputObjects();
    }

    public List<GridConnection> connectionsOf(EnergyModel em, String coopId) {
        if (coopId == null) {
            return em.f_getAllGridConnections();
        }
        EnergyCoop coop = EnergyHubInputs.getCoopByUid(em, coopId);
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

    public Map<String, Double> currentValues(EnergyModel em, String coopId) {
        List<GridConnection> gcs = connectionsOf(em, coopId);
        LinkedHashMap<String, Double> out = new LinkedHashMap<>();
        for (InputDef d : getInputObjects()) {
            double v = d.reader() != null ? d.reader().read(em, gcs) : Double.NaN;
            out.put(d.id(), Double.isFinite(v) ? v : d.defaultValue());
        }
        return out;
    }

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

    private InputDef byId(String inputId) {
        for (InputDef d : getInputObjects()) {
            if (d.id().equals(inputId)) {
                return d;
            }
        }
        return null;
    }
}
