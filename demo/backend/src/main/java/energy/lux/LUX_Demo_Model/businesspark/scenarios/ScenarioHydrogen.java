package energy.lux.LUX_Demo_Model.businesspark.scenarios;

import static com.anylogic.engine.Utilities.roundToInt;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import static java.lang.Math.ceil;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.CompanyScenarioCurrent;
import energy.lux.engine.dataclasses.CompanyScenarioFuture;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.uiservices.scenarios.I_Scenario;
import energy.lux.uiservices.scenarios.ScenarioFuturePlansCompanies;
import energy.lux.uiservices.scenarios.VehicleScenario;
import java.util.UUID;

public class ScenarioHydrogen implements I_Scenario {

    private final UUID scenarioUUID = UUID.randomUUID();

    //Get scenario UUID
    public UUID getScenarioUUID(){ return scenarioUUID; }

    //Get scenario name for scenario radio button
    public String getScenarioNameDutch(){ return "Waterstof"; }
    public String getScenarioNameEnglish(){ return "Hydrogen"; }

    //Get Additional information for scenario radio button
    public String getScenarioInfoDutch(){
        return  "Hetzelfde als Toekomstplannen, en daar bovenop gaat de " +
                "waterstofinstallatie aan, die van stroom waterstof maakt. Bij " +
                "bedrijven die nieuwe elektrische vrachtwagens in hun plannen hebben " +
                "staan, gaat ongeveer de helft daarvan op waterstof rijden in plaats " +
                "van op stroom.";
    }
    public String getScenarioInfoEnglish(){
        return  "The same as Future plans, and on top of that the hydrogen " +
                "installation is switched on, which turns electricity into hydrogen. " +
                "At companies whose plans contain new electric trucks, about half of " +
                "those run on hydrogen instead of on electricity.";
    }

    //Apply scenario
    public EnergyModel applyScenario(EnergyModel energyModel) {
        //First set to future plans (default future scenario)
        ScenarioFuturePlansCompanies.applyFuturePlansCompanies(energyModel);

        //Then the named-asset toggle: Electrolyser1 ON, GB1 off
        f_projectSpecificScenarioSettings(energyModel);

        //Convert half of the newly planned EV trucks to hydrogen trucks
        f_convertEVTrucksToHydrogen(energyModel);

        return energyModel;
    }

    //Named-asset toggle
    private void f_projectSpecificScenarioSettings(EnergyModel energyModel) {
        GridConnection scenarioElectrolyser = findFirst(energyModel.energyConversionSites, GC -> GC.gridConnectionID.equals("Electrolyser1"));

        //Unpause assets
        scenarioElectrolyser.setActive(true, energyModel.timeParameters, energyModel.timeVariables);
    }

    //EV-truck -> H2 conversion loop
    private void f_convertEVTrucksToHydrogen(EnergyModel energyModel) {
        if (energyModel.utilityConnections.isEmpty()) { return; }
        for (GridConnection GC : energyModel.utilityConnections) {
            CompanyScenarioCurrent cur = energyModel.scenarioMapCurrent.get(GC.uid);
            CompanyScenarioFuture fut = energyModel.scenarioMapFuture.get(GC.uid);
            if (cur == null || fut == null) { continue; }

            int newEVTrucksFutureScenario = fut.getPlannedElectricTrucks() - cur.getCurrentElectricTrucks();
            int nrOfETrucksThatShouldBeConvertedIntoH2Trucks = roundToInt(ceil(newEVTrucksFutureScenario / 2.0));
            if (newEVTrucksFutureScenario > 0) {
                VehicleScenario.convertTrucksToHydrogen(energyModel, GC, cur, nrOfETrucksThatShouldBeConvertedIntoH2Trucks);
            }
        }
    }
}
