package energy.lux.LUX_Demo_Model.woonwijk.scenarios;

import java.util.LinkedHashMap;
import java.util.Map;

import energy.lux.LUX_Demo_Model.woonwijk.ProjectSettingsBuilder;
import energy.lux.engine.EnergyModel;
import energy.lux.uiservices.inputs.InputCatalog;
import energy.lux.uiservices.scenarios.I_Scenario;
import energy.lux.uiservices.scenarios.ScenarioFuturePlansCompanies;
import java.util.UUID;

public class Scenario2030GridCongestion implements I_Scenario {

    private final UUID scenarioUUID = UUID.randomUUID();

    //Get scenario UUID
    public UUID getScenarioUUID(){ return scenarioUUID; }

    //Get scenario name for scenario radio button
    public String getScenarioNameDutch(){ return "2030: Netcongestie"; }
    public String getScenarioNameEnglish(){ return "2030: Grid congestion"; }

    //Get Additional information for scenario radio button
    public String getScenarioInfoDutch(){
        return  "Een beeld van de wijk in 2030 zonder opslag: de helft van de daken " +
                "heeft zonnepanelen, 6 van de 10 woningen verwarmen met een warmtepomp, " +
                "4 van de 10 koken elektrisch, 3 van de 10 rijden elektrisch en alle " +
                "openbare laadpalen staan aan. Thuisbatterijen zijn er niet en de " +
                "buurtbatterijen staan uit.";
    }
    public String getScenarioInfoEnglish(){
        return  "A picture of the neighbourhood in 2030 without storage: half of the " +
                "roofs carry solar panels, 6 in 10 homes heat with a heat pump, 4 in 10 " +
                "cook electrically, 3 in 10 drive electric and every public charging " +
                "point is switched on. There are no home batteries and the " +
                "neighbourhood batteries are off.";
    }

    //Apply scenario
    public EnergyModel applyScenario(EnergyModel energyModel) {
        //First set to future plans (default company scenario)
        ScenarioFuturePlansCompanies.applyFuturePlansCompanies(energyModel);

        //Then the household slider presets
        f_projectSpecificScenarioSettings(energyModel);

        return energyModel;
    }

    //Household slider presets
    private void f_projectSpecificScenarioSettings(EnergyModel energyModel) {
        InputCatalog catalog = InputCatalog.forProject(energyModel, ProjectSettingsBuilder.getProjectSettings(), null);

        Map<String, Double> values = new LinkedHashMap<>();
        values.put("household_rooftop_pv_pct", 50.0);
        values.put("household_batteries_pct", 0.0);
        values.put("household_electric_cooking_pct", 40.0);
        values.put("household_heat_pump_pct", 60.0);
        values.put("household_private_ev_pct", 30.0);
        values.put("household_public_chargers_pct", 100.0);

        catalog.applyValues(energyModel, values);
    }
}
