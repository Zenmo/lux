package energy.lux.LUX_Demo_Model.businesspark.scenarios;

import energy.lux.engine.EnergyModel;
import energy.lux.uiservices.scenarios.I_Scenario;
import java.util.UUID;

public class ScenarioDummyA implements I_Scenario {

    private final UUID scenarioUUID = UUID.randomUUID();

    //Get scenario UUID
    public UUID getScenarioUUID(){ return scenarioUUID; }

    //Get scenario name for scenario radio button
    public String getScenarioNameDutch(){ return "Dummy A"; }
    public String getScenarioNameEnglish(){ return "Dummy A"; }

    //Get Additional information for scenario radio button
    public String getScenarioInfoDutch(){
        return  "Vulscenario A. Dit scenario verandert niets aan het model en staat er " +
                "alleen om de scenariolijst lang genoeg te maken om te zien wat er gebeurt " +
                "zodra er meer scenario's zijn dan er in het kaartje passen.";
    }
    public String getScenarioInfoEnglish(){
        return  "Filler scenario A. It changes nothing in the model and is here only to make " +
                "the scenario list long enough to show what happens once there are more " +
                "scenarios than fit in the card.";
    }

    //Apply scenario
    public EnergyModel applyScenario(EnergyModel energyModel) {
        return energyModel;
    }
}
