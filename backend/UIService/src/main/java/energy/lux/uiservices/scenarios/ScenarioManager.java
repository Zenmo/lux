package energy.lux.uiservices.scenarios;

import energy.lux.dto.ScenarioMetaData;
import energy.lux.engine.EnergyModel;
import energy.lux.loader.User;
import energy.lux.uiservices.ProjectSettings;
import energy.lux.uplux.UserScenarioRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import static com.anylogic.engine.UtilitiesCollection.findFirst;

public class ScenarioManager {

    private ScenarioCurrent scenarioCurrent;
    private List<I_Scenario> scenarios = new ArrayList<>();
    private UserScenarioRepository userScenarioRepository;

    public ScenarioManager(){
    }

    public void initialize(EnergyModel energyModel, ProjectSettings projectSettings, UserScenarioRepository userScenarioRepository){
        this.userScenarioRepository = userScenarioRepository;
        List<I_Scenario> projectScenarios = new ArrayList<>(projectSettings.projectScenarios());
        // Get the scenario current, and if not provided, insert a default one as it is Mandatory to have a scenario current.
        this.scenarioCurrent = (ScenarioCurrent) findFirst(projectScenarios, scenario -> scenario instanceof ScenarioCurrent);
        if(this.scenarioCurrent == null){
            this.scenarioCurrent = new ScenarioCurrent(energyModel);
            projectScenarios.addFirst(this.scenarioCurrent);
        }

        //Add user created scenarios as well
        projectScenarios.addAll(UserSavedScenarioUtil.getStoredUserSavedScenarios(userScenarioRepository));

        //Store the scenarios in the scenario manager
        scenarios.addAll(projectScenarios);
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
