package energy.lux.LUX_Demo_Model.businesspark.scenarios;

import static com.anylogic.engine.UtilitiesCollection.findFirst;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.uiservices.scenarios.I_Scenario;
import energy.lux.uiservices.scenarios.ScenarioFuturePlansCompanies;
import java.util.UUID;

public class ScenarioGridBattery implements I_Scenario {

    private final UUID scenarioUUID = UUID.randomUUID();

    //Get scenario UUID
    public UUID getScenarioUUID(){ return scenarioUUID; }

    //Get scenario name for scenario radio button
    public String getScenarioNameDutch(){ return "Buurtbatterij"; }
    public String getScenarioNameEnglish(){ return "Neighbourhood battery"; }

    //Get Additional information for scenario radio button
    public String getScenarioInfoDutch(){
        return  "Hetzelfde als Toekomstplannen, en daar bovenop gaat de gezamenlijke " +
                "buurtbatterij van het gebied aan. Die batterij laadt op als er stroom " +
                "over is en levert weer terug als er tekort is, en vlakt zo het profiel " +
                "van het hele gebied af.";
    }
    public String getScenarioInfoEnglish(){
        return  "The same as Future plans, and on top of that the area's shared " +
                "neighbourhood battery is switched on. That battery charges when there " +
                "is power to spare and gives it back when there is a shortfall, " +
                "flattening the profile of the whole area.";
    }

    //Apply scenario
    public EnergyModel applyScenario(EnergyModel energyModel) {
        //First set to future plans (default future scenario)
        ScenarioFuturePlansCompanies.applyFuturePlansCompanies(energyModel);

        //Then the named-asset toggle: GB1 ON, Electrolyser1 off
        f_projectSpecificScenarioSettings(energyModel);

        return energyModel;
    }

    //Named-asset toggle
    private void f_projectSpecificScenarioSettings(EnergyModel energyModel) {
        GridConnection scenarioBattery = findFirst(energyModel.GridBatteries, GC -> GC.p_gridConnectionID.equals("GB1"));

        //Unpause assets
        scenarioBattery.f_setActive(true, energyModel.p_timeParameters, energyModel.p_timeVariables);
    }
}
