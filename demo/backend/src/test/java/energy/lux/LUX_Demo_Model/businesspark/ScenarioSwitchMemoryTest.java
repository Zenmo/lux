package energy.lux.LUX_Demo_Model.businesspark;

import static org.junit.jupiter.api.Assertions.assertNull;

import energy.lux.dto.ValuesRequest;
import energy.lux.engine.EnergyModel;
import energy.lux.loader.Loader;
import energy.lux.loader.User;
import energy.lux.service.SimulationSession;
import energy.lux.uiservices.inputs.InputCatalog;
import energy.lux.uiservices.inputs.InputCatalogFactory;
import energy.lux.uiservices.scenarios.I_Scenario;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Picking one scenario after another keeps only the newest model in memory.
 *
 * <p>Every pick builds a new model and hands it the results of the model it replaces, so the screen can keep
 * showing those until the year is run again. The handed-over results must not keep the replaced model alive:
 * if they do, every pick adds a whole model to the memory in use, and a long session runs out of it.
 */
public class ScenarioSwitchMemoryTest {

    @Test
    void aModelThatAScenarioReplacedCanBeFreed() throws InterruptedException {
        SimulationSession session = loadedSession();
        System.out.printf("heap in use after loading: %d MB%n", heapInUseAfterCollection_MB());

        List<WeakReference<EnergyModel>> replaced = new ArrayList<>();
        for (String scenario : List.of("Neighbourhood battery", "Hydrogen", "Current situation")) {
            replaced.add(new WeakReference<>(session.em));
            // The way the interface picks a scenario: first the pick itself, then the year run.
            session.updateValues(new ValuesRequest(scenarioUUID(session, scenario), Map.of(), null), false);
            session.updateValues(new ValuesRequest(null, Map.of(), null), true);
            System.out.printf("heap in use after picking %s: %d MB%n", scenario, heapInUseAfterCollection_MB());
        }

        for (int i = 0; i < replaced.size(); i++) {
            assertNull(replaced.get(i).get(), "model " + i + " is still in memory after a scenario replaced it");
        }
    }

    private static long heapInUseAfterCollection_MB() throws InterruptedException {
        for (int i = 0; i < 3; i++) {
            System.gc();
            Thread.sleep(100);
        }
        Runtime runtime = Runtime.getRuntime();
        return (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);
    }

    /** Built the way {@code SessionRegistry} builds one: the catalog before the first run. */
    private static SimulationSession loadedSession() {
        SurveyProvider.assertFixture();
        EnergyModel energyModel = Loader.builder()
                .project(ProjectSettingsBuilder.getProjectSettings())
                .user(User.builder().build())
                .db(new DataReaderBusinesspark())
                .zormCompanyBuilder(new ZormCompanyBuilderBusinesspark())
                .build()
                .loadAndBuild();
        InputCatalog catalog = InputCatalogFactory.builder().project(ProjectSettingsBuilder.getProjectSettings()).build().createInputCatalog(energyModel);
        energyModel.f_runRapidSimulation();
        return new SimulationSession(energyModel, catalog, "businesspark", "Bedrijventerrein");
    }

    private static String scenarioUUID(SimulationSession session, String englishName) {
        for (I_Scenario scenario : session.catalog.scenarios().getScenarios()) {
            if (englishName.equals(scenario.getScenarioNameEnglish())) {
                return scenario.getScenarioUUID().toString();
            }
        }
        throw new AssertionError("the businesspark demo serves no scenario named " + englishName);
    }
}
