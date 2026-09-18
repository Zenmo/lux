package energy.lux.uiservices.scenarios;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.J_scenario_Future;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.uiservices.catalog.CompanyScenarioEffects;

import static com.anylogic.engine.Utilities.traceln;
import static com.anylogic.engine.UtilitiesCollection.findFirst;
import java.util.UUID;

public class ScenarioFuturePlansCompanies implements I_Scenario {

    private final UUID scenarioUUID = UUID.randomUUID();

    //Get scenario UUID
    public UUID getScenarioUUID(){ return scenarioUUID; }

    public String getScenarioNameDutch(){
        return "Toekomstplannen";
    }
    public String getScenarioNameEnglish(){
        return "Future plans";
    }
    //Get Additional information for scenario radio button
    public String getScenarioInfoDutch(){
        return "Het toekomstige scenario bevat de energie dynamieken van dit moment, " +
                "plus de toekomst plannen van alle bedrijven die de enquete hebben " +
                "ingevuld. Deze plannen kunnen bevatten: het installeren van extra " +
                "zonnepanelen, aangevraagde net uitbereiding, maar ook plannen voor " +
                "het elektrificeren van het transport.";
    }
    public String getScenarioInfoEnglish(){
        return "The future scenario reflects the energy dynamics of this moment, " +
                "plus the future plans of all businesses that completed the " +
                "survey. These plans may include: installing additional solar " +
                "panels, requested grid expansion, and plans for electrifying " +
                "their transport.";
    }


    //Apply scenario
    public EnergyModel applyScenario(EnergyModel energyModel) {
        //Apply the default scenario future plans of companies
        return applyFuturePlansCompanies(energyModel);
    }
    public static EnergyModel applyFuturePlansCompanies(EnergyModel energyModel) { // Static method, so can be used in other scenario classes.
        ////Companies
        for(String GCID : energyModel.c_scenarioMap_Future.keySet()){
            GridConnection GC = findFirst(energyModel.f_getAllGridConnections(), gc -> gc.p_uid.equals(GCID));
            CompanyScenarioEffects.applyFutureToCompany(energyModel, GC);
        }

        return energyModel;
    }
}
