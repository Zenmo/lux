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

    public ScenarioManager(ProjectSettings projectSettings, UserScenarioRepository userScenarioRepository, EnergyModel energyModel){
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

    public void applyScenarioByUUID(UUID scenarioUUID, EnergyModel energyModel){
        applyScenario(getScenarioByUUID(scenarioUUID), energyModel);
    }
        protected void applyScenario(I_Scenario scenario, EnergyModel energyModel){
            //First always set to current scenario if selected scenario doesn't use a serialized scenario, to function as a hard model reset.
            if(!(scenario instanceof SerializedScenario)){
                scenarioCurrent.applyScenario(energyModel);
            }

            //Then apply scenario
            scenario.applyScenario(energyModel);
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

    public void replaceScenarioCurrent(ScenarioCurrent newScenarioCurrent){
        ScenarioCurrent currentScenarioCurrent = (ScenarioCurrent) findFirst(scenarios, scenario -> scenario instanceof ScenarioCurrent);
        int currentScenarioCurrentIndex = scenarios.indexOf(currentScenarioCurrent);
        scenarios.remove(currentScenarioCurrent);
        scenarios.add(currentScenarioCurrentIndex, newScenarioCurrent);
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
