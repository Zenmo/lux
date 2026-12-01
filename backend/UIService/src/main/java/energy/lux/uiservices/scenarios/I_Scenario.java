package energy.lux.uiservices.scenarios;

import energy.lux.dto.ScenarioMetaData;
import energy.lux.engine.EnergyModel;
import energy.lux.uiservices.ProjectSettings;

import java.util.UUID;

public interface I_Scenario {

    //Get scenario UUID
    public UUID getScenarioUUID();

    //Get scenario name for scenario radio button
    public String getScenarioNameDutch();
    public String getScenarioNameEnglish();

    //Get Additional information for scenario radio button
    public String getScenarioInfoDutch();
    public String getScenarioInfoEnglish();

    //Apply scenario
    public EnergyModel applyScenario(EnergyModel energyModel);

    //Project-wide choices a scenario reads before initialize
    default void configure(ProjectSettings project) {
    }

    default void initialize(EnergyModel energyModel) {
    }

    //Get the metadata of this scenario as the shared kotlin dto
    default ScenarioMetaData getScenarioMetaDataKotlin(){
        return new ScenarioMetaData(getScenarioUUID().toString(), getScenarioNameDutch(), getScenarioNameEnglish(), getScenarioInfoDutch(), getScenarioInfoEnglish());
    }
}
