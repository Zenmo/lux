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

@lombok.Builder
public class InputCatalog {
    @lombok.NonNull
    private final ProjectSettings project;
    @lombok.Builder.Default
    private final ScenarioManager scenarios = new ScenarioManager();
    @lombok.Builder.Default
    private final MainInterfaceInputs mainInterface = new MainInterfaceInputs();
    @lombok.Builder.Default
    private final CompanyInputs company = new CompanyInputs();

    public InputCatalog initialize(EnergyModel em, UserScenarioRepository userScenarioRepository) {
        this.scenarios.initialize(em, this.project, userScenarioRepository);
        this.mainInterface.initialize(em);
        return this;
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
