package energy.lux.uiservices.scenarios;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.J_scenario_Future;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.uiservices.scenarios.temporary.CompanyScenario;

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
            J_scenario_Future scenario = energyModel.c_scenarioMap_Future.get(GCID);

            ////FIX THIS OLD CODE OF PORT -> MISSES A LOT
            // rb_scenariosPrivateUI.setValue(2, false) — UI radio, no-op headless.

            // Heating savings — sl_heatDemandCompanyReduction.setValue(plannedHeatSavings_pct, true).
            // plannedHeatSavings_pct is always 0 (quirk 3) and no reduction is applied at load -> guaranteed no-op.

            // Heating type — source maps plannedHeatingType->radio index->(disabled radio action). Folded to the
            // direct effect call; plannedHeatingType == currentHeatingType (loader) so f_setHeatingType early-returns.
            CompanyScenario.f_setHeatingType(energyModel, GC, scenario.getPlannedHeatingType());

            // Electricity savings — sl_electricityDemandCompanyReduction.setValue(0, true) -> no-op (quirk 3).

            // Connection capacity (Physical + Delivery + Feedin)
            double requestedContractDeliveryCapacity_kW = scenario.getRequestedContractDeliveryCapacity_kW();
            double requestedContractFeedinCapacity_kW = scenario.getRequestedContractFeedinCapacity_kW();
            double requestedPhysicalConnectionCapacity_kW = scenario.getRequestedPhysicalConnectionCapacity_kW();
            GC.v_liveConnectionMetaData.setCapacities_kW(requestedContractDeliveryCapacity_kW, requestedContractFeedinCapacity_kW, requestedPhysicalConnectionCapacity_kW);
            CompanyScenario.f_setGCCapacity(energyModel, GC, requestedContractDeliveryCapacity_kW, "DELIVERY");
            CompanyScenario.f_setGCCapacity(energyModel, GC, requestedContractFeedinCapacity_kW, "FEEDIN");

            // Solar panel power — sl_rooftopPVCompany.setValue(plannedPV_kW, true). The REAL delta (7 survey GCs).
            CompanyScenario.f_setPVSystem(energyModel, GC, scenario.getPlannedPV_kW());

            // Battery capacity — sl_batteryCompany.setValue(plannedBatteryCapacity_kWh, true). ==current for BP.
            CompanyScenario.f_setBattery(energyModel, GC, scenario.getPlannedBatteryCapacity_kWh());

            // Curtailment — cb_curtailmentCompany.setSelected(plannedCurtailment, true). plannedCurtailment always
            // false (quirk 3); notify=TRUE here vs FALSE in applyCurrent (quirk 6 asymmetry). No curtailment loads on
            // BP companies -> nil effect; no headless curtailment subsystem to fire. Reproduced as a no-op.

            // Mobility savings — sl_mobilityDemandCompanyReduction.setValue(0, true) -> no-op (quirk 3).

            // ---- Vehicles (H2 THEN EV per class — "VOLGORDE BELANGRIJK", quirk 7) ----
            // MILESTONE B (live): f_setHydrogen/Electric/PetroleumFuelVehicleSliders + f_createVehicle over
            // c_orderedVehicles/c_additionalVehicles. Absolute planned targets; conversions reuse trip trackers,
            // brand-new additional vehicles get default trackers (f_connectTripTracker). REAL EV delta for the fixture.
            VehicleScenario.applyFutureVehicles(energyModel, GC, scenario);

            // set active if active in future — LAST (rebuilds v_liveAssetsMetaData for a flipped GC).
            GC.f_setActive(scenario.getIsActiveInFuture(), energyModel.p_timeParameters, energyModel.p_timeVariables);

            // Reset triptrackers — f_resetAllVehiclesToOriginalTripTracker() (no-op headless: no custom trip config).
            VehicleScenario.f_resetAllVehiclesToOriginalTripTracker(energyModel, GC);

        }

        return energyModel;
    }
}
