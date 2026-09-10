package energy.lux.uiservices.scenarios;

import energy.lux.engine.EnergyModel;
import energy.lux.loader.User;
import energy.lux.uiservices.ProjectSettings;
import java.util.ArrayList;
import java.util.List;
import static com.anylogic.engine.UtilitiesCollection.findFirst;

public class ScenarioManager {

    private ScenarioCurrent scenarioCurrent;
    private List<I_Scenario> scenarios = new ArrayList<>();

    public ScenarioManager(ProjectSettings projectSettings, User user, EnergyModel energyModel){
        List<I_Scenario> projectScenarios = new ArrayList<>(projectSettings.projectScenarios());
        // Get the scenario current, and if not provided, insert a default one as it is Mandatory to have a scenario current.
        this.scenarioCurrent = (ScenarioCurrent) findFirst(projectScenarios, scenario -> scenario instanceof ScenarioCurrent);
        if(this.scenarioCurrent == null){
            this.scenarioCurrent = new ScenarioCurrent(energyModel);
            projectScenarios.addFirst(this.scenarioCurrent);
        }

        //Add user created scenarios as well
        projectScenarios.addAll(UserSavedScenarioUtil.getStoredUserSavedScenarios(user, projectSettings));

        //Store the scenarios in the scenario manager
        scenarios.addAll(projectScenarios);
    }

    public void applyScenarioByIndex(int index, EnergyModel energyModel){
        applyScenario(getScenarioByIndex(index), energyModel);
    }
    public void applyScenarioByDutchName(String dutchScenarioName, EnergyModel energyModel){
        applyScenario(getScenarioByDutchName(dutchScenarioName), energyModel);
    }
    public void applyScenarioByEnglishName(String englishScenarioName, EnergyModel energyModel){
        applyScenario(getScenarioByEnglishName(englishScenarioName), energyModel);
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
    public void replaceScenarioFuture(ScenarioFuture newScenarioFuture){
        ScenarioFuture currentScenarioFuture = (ScenarioFuture) findFirst(scenarios, scenario -> scenario instanceof ScenarioFuture);
        int currentScenarioFutureIndex = scenarios.indexOf(currentScenarioFuture);
        scenarios.remove(currentScenarioFuture);
        scenarios.add(currentScenarioFutureIndex, newScenarioFuture);
    }


    //Getters
    public List<I_Scenario> getScenarios(){
        return new ArrayList<>(scenarios);
    }

    public List<String> getScenarioNamesDutch(){
        List<String> scenarioNamesDutch = new ArrayList<>();
        for(I_Scenario scenario : scenarios){
            scenarioNamesDutch.add(scenario.getScenarioNameDutch());
        }
        return scenarioNamesDutch;
    }
    public List<String> getScenarioNamesEnglish(){
        List<String> scenarioNamesEnglish = new ArrayList<>();
        for(I_Scenario scenario : scenarios){
            scenarioNamesEnglish.add(scenario.getScenarioNameEnglish());
        }
        return scenarioNamesEnglish;
    }
    public List<String> getScenariosInfoDutch(){
        List<String> scenarioNamesDutch = new ArrayList<>();
        for(I_Scenario scenario : scenarios){
            scenarioNamesDutch.add(scenario.getScenarioInfoDutch());
        }
        return scenarioNamesDutch;
    }
    public List<String> getScenariosInfoEnglish(){
        List<String> scenarioNamesEnglish = new ArrayList<>();
        for(I_Scenario scenario : scenarios){
            scenarioNamesEnglish.add(scenario.getScenarioInfoEnglish());
        }
        return scenarioNamesEnglish;
    }

    public I_Scenario getScenarioByIndex(int index){
        return scenarios.get(index);
    }
    public I_Scenario getScenarioByDutchName(String dutchScenarioName){
        return findFirst(scenarios, scenario -> scenario.getScenarioNameDutch().equals(dutchScenarioName));
    }
    public I_Scenario getScenarioByEnglishName(String englishScenarioName){
        return findFirst(scenarios, scenario -> scenario.getScenarioNameEnglish().equals(englishScenarioName));
    }

    public String getScenarioInfoByIndex(int index){
        return getScenarioByIndex(index).getScenarioInfoDutch();
    }
    public String getScenarioInfoByDutchName(String dutchScenarioName){
        return getScenarioByDutchName(dutchScenarioName).getScenarioInfoDutch();
    }
    public String getScenarioInfoByEnglishName(String englishScenarioName){
        return getScenarioByEnglishName(englishScenarioName).getScenarioInfoDutch();
    }
}
