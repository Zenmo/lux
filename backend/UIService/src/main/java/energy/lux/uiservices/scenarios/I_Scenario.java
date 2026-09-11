package energy.lux.uiservices.scenarios;

import energy.lux.engine.EnergyModel;
public interface I_Scenario {

    //Get scenario name for scenario radio button
    public String getScenarioNameDutch();
    public String getScenarioNameEnglish();

    //Get Additional information for scenario radio button
    public String getScenarioInfoDutch();
    public String getScenarioInfoEnglish();

    //Apply scenario
    public EnergyModel applyScenario(EnergyModel energyModel);
}
