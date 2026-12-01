package energy.lux.uiservices.scenarios;

import energy.lux.engine.EnergyModel;
import energy.lux.uiservices.ProjectSettings;
import energy.lux.uplux.UserScenarioRepository;
import java.util.ArrayList;
import java.util.List;
import static com.anylogic.engine.UtilitiesCollection.findFirst;

public class ScenarioManagerFactory {

    public ScenarioManager create(EnergyModel em, ProjectSettings project, UserScenarioRepository userScenarioRepository) {
        List<I_Scenario> scenarios = new ArrayList<>(project.projectScenarios());
        // A scenario current is mandatory, so a project that doesn't supply one gets a default.
        ScenarioCurrent scenarioCurrent = (ScenarioCurrent) findFirst(scenarios, scenario -> scenario instanceof ScenarioCurrent);
        if (scenarioCurrent == null) {
            scenarioCurrent = new ScenarioCurrent(em);
            scenarios.addFirst(scenarioCurrent);
        }
        scenarios.addAll(UserSavedScenarioUtil.getStoredUserSavedScenarios(userScenarioRepository));
        scenarios.forEach(scenario -> scenario.configure(project));
        scenarios.parallelStream().forEach(scenario -> scenario.initialize(em));
        return new ScenarioManager(scenarioCurrent, scenarios, userScenarioRepository);
    }
}
