package energy.lux.uiservices.scenarios;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.J_scenario_Current;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.uiservices.scenarios.temporary.CompanyScenario;
import energy.lux.uiservices.serialization.SerializerUtil;

import static com.anylogic.engine.Utilities.roundToInt;
import static com.anylogic.engine.Utilities.traceln;
import static com.anylogic.engine.UtilitiesCollection.findFirst;

public class ScenarioCurrent extends SerializedScenario {

    public ScenarioCurrent(EnergyModel energyModel) {
        String scenarioNameDutch =   "Huidige situatie";
        String scenarioNameEnglish = "Current situation";

        String scenarioInfoDutch =  "Het huidige scenario bevat de energie dynamieken van dit moment. " +
                                    "Dit omvat o.a. de huidige zonnepanelen, het aantal elektrische " +
                                    "voertuigen per buurt, de energie consumptie profielen van bedrijven " +
                                    "en de huidige gasconsumptie voor verwarming.";

        String scenarioInfoEnglish =    "The current scenario reflects the energy dynamics of this moment. " +
                                        "This includes, among other things, the existing solar panels, " +
                                        "the number of electric vehicles per neighbourhood, the energy " +
                                        "consumption profiles of businesses and the current gas consumption for heating.";
        String serializedEngineJSON = SerializerUtil.serialize(energyModel);

        super(scenarioNameDutch, scenarioNameEnglish, scenarioInfoDutch, scenarioInfoEnglish, serializedEngineJSON);
    }




    //Apply scenario
    public EnergyModel applyScenario(EnergyModel energyModel) { ////todo: Will become serialized current scenario!!
        ////Companies
        for(String GCID : energyModel.c_scenarioMap_Current.keySet()){
            GridConnection GC = findFirst(energyModel.f_getAllGridConnections(), gc -> gc.p_uid.equals(GCID));
            J_scenario_Current scenario = energyModel.c_scenarioMap_Current.get(GCID);

            ////FIX THIS OLD CODE OF PORT -> MISSES A LOT
            // rb_scenariosPrivateUI.setValue(2, false) — UI radio, no-op headless.

            // Heating savings — sl_heatDemandCompanyReduction.setValue(0, true) -> no-op.

            // Heating type — folded direct effect; currentHeatingType == GC.f_getCurrentHeatingType() -> early-return.
            CompanyScenario.f_setHeatingType(energyModel, GC, scenario.getCurrentHeatingType());

            // Electricity savings — sl_electricityDemandCompanyReduction.setValue(0, true) -> no-op.

            // Connection capacity (Physical + Delivery + Feedin) — all == current (loaded) values -> idempotent.
            double currentContractDeliveryCapacity_kW = scenario.getCurrentContractDeliveryCapacity_kW();
            double currentContractFeedinCapacity_kW = scenario.getCurrentContractFeedinCapacity_kW();
            double currentPhysicalConnectionCapacity_kW = scenario.getCurrentPhysicalConnectionCapacity_kW();
            GC.v_liveConnectionMetaData.setCapacities_kW(currentContractDeliveryCapacity_kW, currentContractFeedinCapacity_kW, currentPhysicalConnectionCapacity_kW);
            CompanyScenario.f_setGCCapacity(energyModel, GC, currentContractDeliveryCapacity_kW, "DELIVERY");
            CompanyScenario.f_setGCCapacity(energyModel, GC, currentContractFeedinCapacity_kW, "FEEDIN");

            // Solar panel power — sl_rooftopPVCompany.setValue(v_minPVSlider, true); v_minPVSlider = roundToInt(
            // currentPV_kW). currentPV_kW equals the loaded PV asset's capacity -> setCapacityElectric_kW difference 0.
            int v_minPVSlider = roundToInt(scenario.getCurrentPV_kW());
            CompanyScenario.f_setPVSystem(energyModel, GC, v_minPVSlider);

            // Battery capacity — sl_batteryCompany.setValue(v_minBatSlider, true); v_minBatSlider = roundToInt(
            // currentBatteryCapacity_kWh). 0 for BP -> no-op.
            int v_minBatSlider = roundToInt(scenario.getCurrentBatteryCapacity_kWh());
            CompanyScenario.f_setBattery(energyModel, GC, v_minBatSlider);

            // Curtailment — cb_curtailmentCompany.setSelected(false, false): notify=FALSE, does NOT fire removal
            // (quirk 6 asymmetry). No-op here (no curtailment loads).

            // Mobility savings — sl_mobilityDemandCompanyReduction.setValue(0, true) -> no-op.

            // ---- Vehicles (H2 THEN EV per class) ----  target==current for every class -> ZERO delta -> no
            // vehicle creation/removal, no collection mutation, no RNG (the idempotence that keeps BP-Huidige
            // byte-identical). f_setScenarioCurrent order: hydrogen slider then electric slider per class.
            VehicleScenario.applyCurrentVehicles(energyModel, GC, scenario);

            // set active if active in present — LAST.
            GC.f_setActive(scenario.getIsCurrentlyActive(), energyModel.p_timeParameters, energyModel.p_timeVariables);

            // Reset triptrackers — f_resetAllVehiclesToOriginalTripTracker() (no-op headless: no custom trip config).
            VehicleScenario.f_resetAllVehiclesToOriginalTripTracker(energyModel, GC);

            // rb_scenariosPrivateUI.setValue(0, false) — UI radio, no-op headless.
        }
        ////Houses
        traceln("WARNING: HOUSE CURRENT SCENARIO SETTING NOT MADE YET!");
        return energyModel;
    }
}
