package energy.lux.LUX_Demo_Model.businesspark.scenarios;

import energy.lux.engine.EnergyModel;
import energy.lux.uiservices.scenarios.I_Scenario;
import java.util.UUID;

public class ScenarioDummyB implements I_Scenario {

    private final UUID scenarioUUID = UUID.randomUUID();

    //Get scenario UUID
    public UUID getScenarioUUID(){ return scenarioUUID; }

    //Get scenario name for scenario radio button
    public String getScenarioNameDutch(){ return "Dummy B"; }
    public String getScenarioNameEnglish(){ return "Dummy B"; }

    //Get Additional information for scenario radio button
    public String getScenarioInfoDutch(){
        return  "Vulscenario B. Net als A verandert dit niets, maar de tekst is met opzet " +
                "anders, zodat te zien is dat elk scenario zijn eigen ⓘ-tekst uit de catalogus " +
                "krijgt en niet die van zijn buurman.";
    }
    public String getScenarioInfoEnglish(){
        return  "Filler scenario B. Like A it changes nothing, but the text is deliberately " +
                "different, so it is visible that every scenario gets its own ⓘ text from the " +
                "catalogue rather than its neighbour's.";
    }

    //Apply scenario
    public EnergyModel applyScenario(EnergyModel energyModel) {
        return energyModel;
    }
}
