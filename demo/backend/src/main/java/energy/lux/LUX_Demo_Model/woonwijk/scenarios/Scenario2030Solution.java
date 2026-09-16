package energy.lux.LUX_Demo_Model.woonwijk.scenarios;

import static com.anylogic.engine.UtilitiesCollection.findFirst;

import java.util.LinkedHashMap;
import java.util.Map;

import energy.lux.LUX_Demo_Model.woonwijk.ProjectSettingsBuilder;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.uiservices.inputs.InputCatalog;
import energy.lux.uiservices.scenarios.I_Scenario;
import energy.lux.uiservices.scenarios.ScenarioFuturePlansCompanies;
import java.util.UUID;

public class Scenario2030Solution implements I_Scenario {

    private final UUID scenarioUUID = UUID.randomUUID();

    //Get scenario UUID
    public UUID getScenarioUUID(){ return scenarioUUID; }

    //Get scenario name for scenario radio button
    public String getScenarioNameDutch(){ return "2030: Oplossing"; }
    public String getScenarioNameEnglish(){ return "2030: Solution"; }

    //Get Additional information for scenario radio button
    public String getScenarioInfoDutch(){
        return  "Dezelfde wijk in 2030 als het scenario erboven, maar nu mét opslag: " +
                "elk huis met zonnepanelen krijgt er een thuisbatterij bij en de drie " +
                "buurtbatterijen staan aan. Zonnepanelen, warmtepompen, elektrisch " +
                "koken en elektrisch rijden staan precies gelijk, zodat het verschil " +
                "alleen de opslag is.";
    }
    public String getScenarioInfoEnglish(){
        return  "The same neighbourhood in 2030 as the scenario above, but now with " +
                "storage: every house with solar panels also gets a home battery, and " +
                "the three neighbourhood batteries are switched on. Solar panels, heat " +
                "pumps, electric cooking and electric driving are set exactly the same, " +
                "so the only difference is the storage.";
    }

    //Apply scenario
    public EnergyModel applyScenario(EnergyModel energyModel) {
        //First set to future plans (default company scenario)
        ScenarioFuturePlansCompanies.applyFuturePlansCompanies(energyModel);

        //Then the household slider presets and the named-asset toggle
        f_projectSpecificScenarioSettings(energyModel);

        return energyModel;
    }

    //Household slider presets + named-asset toggle
    private void f_projectSpecificScenarioSettings(EnergyModel energyModel) {
        InputCatalog catalog = InputCatalog.forProject(energyModel, ProjectSettingsBuilder.getProjectSettings(), null);

        Map<String, Double> values = new LinkedHashMap<>();
        values.put("household_rooftop_pv_pct", 50.0);
        values.put("household_batteries_pct", 100.0);
        values.put("household_electric_cooking_pct", 40.0);
        values.put("household_heat_pump_pct", 60.0);
        values.put("household_private_ev_pct", 30.0);
        values.put("household_public_chargers_pct", 100.0);

        catalog.applyValues(energyModel, values);

        //Unpause assets
        GridConnection BatteryB1 = findFirst(energyModel.GridBatteries, bat -> bat.p_gridConnectionID.equals("B1"));
        GridConnection BatteryB2 = findFirst(energyModel.GridBatteries, bat -> bat.p_gridConnectionID.equals("B2"));
        GridConnection BatteryB3 = findFirst(energyModel.GridBatteries, bat -> bat.p_gridConnectionID.equals("B3"));
        BatteryB1.f_setActive(true, energyModel.p_timeParameters, energyModel.p_timeVariables);
        BatteryB2.f_setActive(true, energyModel.p_timeParameters, energyModel.p_timeVariables);
        BatteryB3.f_setActive(true, energyModel.p_timeParameters, energyModel.p_timeVariables);
    }
}
