package energy.lux.LUX_Demo_Model.businesspark.scenarios;

import energy.lux.engine.EnergyModel;
import energy.lux.uiservices.scenarios.I_Scenario;
import java.util.UUID;

public class ScenarioDummyC implements I_Scenario {

    private final UUID scenarioUUID = UUID.randomUUID();

    //Get scenario UUID
    public UUID getScenarioUUID(){ return scenarioUUID; }

    //Get scenario name for scenario radio button
    public String getScenarioNameDutch(){ return "Dummy C"; }
    public String getScenarioNameEnglish(){ return "Dummy C"; }

    //Get Additional information for scenario radio button
    public String getScenarioInfoDutch(){
        return  "Vulscenario C, met een bewust langere toelichting dan A en B. Een naam of " +
                "tekst die over twee regels loopt maakt de rijen in de lijst ongelijk hoog, " +
                "en dat is precies het geval waarvoor de hoogte van de lijst gemeten wordt in " +
                "plaats van geteld.";
    }
    public String getScenarioInfoEnglish(){
        return  "Filler scenario C, with a deliberately longer explanation than A and B. A name " +
                "or text that runs onto a second line makes the rows in the list unequal in " +
                "height, which is exactly the case the list height is measured for rather than " +
                "counted.";
    }

    //Apply scenario
    public EnergyModel applyScenario(EnergyModel energyModel) {
        return energyModel;
    }
}
