package energy.lux.uiservices.scenarios;

import energy.lux.dto.ScenarioMetaData;
import energy.lux.engine.EnergyModel;
import energy.lux.loader.User;
import energy.lux.uplux.UserScenarioRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import static com.anylogic.engine.UtilitiesCollection.findFirst;

public class ScenarioManager {

    protected final ScenarioCurrent scenarioCurrent;
    protected final List<I_Scenario> scenarios;
    // Volatile: sessions check it without their lock, on every request.
    protected volatile UserScenarioRepository userScenarioRepository;

    public ScenarioManager(ScenarioCurrent scenarioCurrent, List<I_Scenario> scenarios, UserScenarioRepository userScenarioRepository){
        this.scenarioCurrent = scenarioCurrent;
        this.scenarios = new ArrayList<>(scenarios);
        this.userScenarioRepository = userScenarioRepository;
    }

    public EnergyModel applyScenarioByUUID(UUID scenarioUUID, EnergyModel energyModel){
        return applyScenario(getScenarioByUUID(scenarioUUID), energyModel);
    }
        protected EnergyModel applyScenario(I_Scenario scenario, EnergyModel energyModel){
            //First always set to current scenario if selected scenario doesn't use a serialized scenario, to function as a hard model reset.
            EnergyModel baseModel = scenario instanceof SerializedScenario ? energyModel : scenarioCurrent.applyScenario(energyModel);

            //Then apply scenario, onto the model the reset produced
            return scenario.applyScenario(baseModel);
        }

    //Setters
    public void addScenario(I_Scenario scenario){
        scenarios.add(scenario);
    }
    public void addScenarios(List<I_Scenario> scenarios){
        this.scenarios.addAll(scenarios);
    }
    public void removeScenario(I_Scenario scenario){
        scenarios.remove(scenario);
    }

    public void replaceScenario(I_Scenario oldScenario, I_Scenario newScenario){
        int index = scenarios.indexOf(oldScenario);
        if (index < 0) {
            scenarios.add(newScenario);
        } else {
            scenarios.set(index, newScenario);
        }
    }

    /**
     * Save the scenarios of the user of {@code userScenarioRepository} from now on, and add the ones they saved before.
     * The LUX Orchestrator logs the user in after the model has loaded.
     */
    public void logIn(UserScenarioRepository userScenarioRepository, EnergyModel energyModel){
        List<I_Scenario> savedScenarios = UserSavedScenarioUtil.getStoredUserSavedScenarios(userScenarioRepository);
        savedScenarios.parallelStream().forEach(scenario -> scenario.initialize(energyModel));
        this.userScenarioRepository = userScenarioRepository;
        addScenarios(savedScenarios);
    }

    public boolean hasUserScenarioRepository(){
        return userScenarioRepository != null;
    }

    public SerializedScenario saveUserScenario(String scenarioName, EnergyModel energyModel){
        return UserSavedScenarioUtil.storeUserSavedScenario(scenarioName, energyModel, this, userScenarioRepository);
    }

    public I_Scenario getUserSavedScenarioByName(String scenarioName){
        String scenarioNameDutch = UserSavedScenarioUtil.userScenarioNameDutch(scenarioName);
        return findFirst(scenarios, scenario -> scenario instanceof SerializedScenario && !(scenario instanceof ScenarioCurrent) && scenarioNameDutch.equals(scenario.getScenarioNameDutch()));
    }

    //Getters
    public List<I_Scenario> getScenarios(){
        return new ArrayList<>(scenarios);
    }

    public List<ScenarioMetaData> getScenariosMetaDataKotlin(){
        List<ScenarioMetaData> scenariosMetaData = new ArrayList<>();
        for(I_Scenario scenario : scenarios){
            scenariosMetaData.add(scenario.getScenarioMetaDataKotlin());
        }
        return scenariosMetaData;
    }

    public I_Scenario getScenarioByUUID(UUID scenarioUUID){
        return findFirst(scenarios, scenario -> scenario.getScenarioUUID().equals(scenarioUUID));
    }
}
