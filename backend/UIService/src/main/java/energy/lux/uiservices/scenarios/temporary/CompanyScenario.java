package energy.lux.uiservices.scenarios.temporary;
import static com.anylogic.engine.Utilities.roundToInt;
import static com.anylogic.engine.UtilitiesCollection.findFirst;

import com.anylogic.engine.Utilities;
import energy.lux.engine.*;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementSelfConsumption;
import energy.lux.engine.optionlists.*;
import energy.lux.uiservices.scenarios.VehicleScenario;

import java.util.*;

/**
 * CompanyScenario — PHASE 3a/3c of the BUSINESSPARK Current&harr;Future scenario port
 * (docs/handoffs/BP_FUTURE_MACHINERY_BLUEPRINT.md). Static, per-company effect functions + the two
 * assemble-and-apply entry points, ported VERBATIM from AnyLogic {@code UI_company/Code/Functions.java}
 * ({@code zero_Interface}-references rewritten to the passed {@link EnergyModel em}; UI slider/radio/checkbox
 * {@code setValue}/{@code setSelected} calls folded into the effect functions their action bodies invoke —
 * confirmed against {@code UI_company/Levels/Level.level.xml}).
 *
 * <p><b>MILESTONE A scope.</b> Only the NON-vehicle effects are live: {@link #f_setGCCapacity},
 * {@link #f_setBattery}, {@link #f_setPVSystem}, {@link #f_setHeatingType}. The vehicle-conversion layer
 * (H2/EV/petroleum sliders + {@code f_createVehicle} + trip-tracker reset) is STUBBED as a clearly-marked
 * {@code TODO(Milestone B)} no-op — the parity target for this milestone is Buurtbatterij, whose only
 * load-bearing per-company delta is PV additions (7 survey GCs).
 *
 * <p><b>Bug-compat quirks preserved</b> (blueprint "RNG hazards + bug-compat quirks"):
 * <ul>
 *   <li>#4 {@code f_setHeatingType} keeps the :237 idempotent early-return; {@code plannedHeatingType ==
 *       currentHeatingType} always (loader), so the heating apply is a guaranteed no-op for BP.</li>
 *   <li>#5 {@code f_setBattery} derives power from {@code c_rate=1/p_avgRatioBatteryCapacity_v_Power} and
 *       IGNORES any planned battery power; {@code f_setPVSystem} on the ADD path keeps the default 35&deg;-South
 *       profile and IGNORES the planned PV orientation (verbatim {@code f_addPVAsset}).</li>
 *   <li>#6 asymmetry: {@code applyFuture} fires the curtailment checkbox with {@code notify=true};
 *       {@code applyCurrent} with {@code notify=false} (does NOT fire removal). Nil effect here (no curtailment
 *       loads) but the flag is reproduced.</li>
 *   <li>#3 {@code plannedHeatSavings/ElectricitySavings/TransportSavings/Curtailment} are DEFINED but NEVER set
 *       (always 0/false) &rarr; savings/curtailment steps are no-ops; not wired.</li>
 * </ul>
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class CompanyScenario {

    private CompanyScenario() {}

    // ================================================================ PHASE 3a — per-company NON-vehicle effects

    /**
     * f_setGCCapacity (UI_company Functions.java:402-421) — VERBATIM. Sets one of the three connection capacities
     * (DELIVERY / FEEDIN / PHYSICAL) via {@code v_liveConnectionMetaData.setCapacities_kW}. Idempotent when the
     * value equals the current one.
     */
    public static void f_setGCCapacity(EnergyModel em, GridConnection GC, double setGridConnectionCapacity_kW, String type) {
        double contractedDeliveryCapacity_kW = GC.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW();
        double contractedFeedinCapacity_kW = GC.v_liveConnectionMetaData.getContractedFeedinCapacity_kW();
        double physicalCapacity_kW = GC.v_liveConnectionMetaData.getPhysicalCapacity_kW();

        switch (type) {
            case "DELIVERY":
                contractedDeliveryCapacity_kW = setGridConnectionCapacity_kW;
                break;
            case "FEEDIN":
                contractedFeedinCapacity_kW = setGridConnectionCapacity_kW;
                break;
            case "PHYSICAL":
                physicalCapacity_kW = setGridConnectionCapacity_kW;
                break;
        }

        GC.v_liveConnectionMetaData.setCapacities_kW(contractedDeliveryCapacity_kW, contractedFeedinCapacity_kW, physicalCapacity_kW);
    }

    /**
     * f_setBattery (UI_company Functions.java:423-451) — VERBATIM. Absolute setter: {@code kWh==0} removes the
     * electric battery; otherwise adds/resizes a {@link J_EAStorageElectric}. Battery POWER is derived from
     * {@code c_rate=1/p_avgRatioBatteryCapacity_v_Power} on add, or the existing power/storage ratio on resize —
     * planned power is IGNORED (quirk 5). Adds a {@link J_BatteryManagementSelfConsumption} if none present.
     * FIXTURE: all BP GCs have battery 0 &rarr; every call here is a no-op (null asset, kWh 0).
     */
    public static void f_setBattery(EnergyModel em, GridConnection GC, double setBatteryCapacity_kWh) {
        J_EAStorage batteryAsset = findFirst(GC.c_storageAssets, p -> p.getEAType() == OL_EnergyAssetType.STORAGE_ELECTRIC);

        if (setBatteryCapacity_kWh == 0) {
            if (batteryAsset != null) {
                batteryAsset.removeEnergyAsset();
            }
        } else {
            double c_rate = 1.0 / em.avgc_data.avgRatioBatteryCapacity_v_Power();
            if (batteryAsset == null) {
                batteryAsset = new J_EAStorageElectric(GC, setBatteryCapacity_kWh * c_rate, setBatteryCapacity_kWh, 0.5, em.p_timeParameters);
            } else {
                if (batteryAsset.getStorageCapacity_kWh() != 0) {
                    c_rate = ((J_EAStorageElectric) batteryAsset).getCapacityElectric_kW() / ((J_EAStorageElectric) batteryAsset).getStorageCapacity_kWh();
                }
                ((J_EAStorageElectric) batteryAsset).setStorageCapacity_kWh(setBatteryCapacity_kWh, GC);
                ((J_EAStorageElectric) batteryAsset).setCapacityElectric_kW(c_rate * setBatteryCapacity_kWh);
            }

            // Add battery algorithm if it is not present
            if (GC.f_getBatteryManagement() == null) {
                GC.f_setBatteryManagement(new J_BatteryManagementSelfConsumption(GC, em.p_timeParameters));
            }
        }
    }

    /**
     * f_setPVSystem (UI_company Functions.java:453-469) — VERBATIM. Absolute setter: resizes an existing PV asset
     * (via {@code setCapacityElectric_kW}, difference-based &rarr; idempotent when unchanged), removes it when
     * {@code kWp==0}, or adds a new one via {@link #f_addPVAsset}. The REAL Current&rarr;Future delta for BP
     * (7 survey GCs raise PV to {@code currentPV + pvPlannedKwp}).
     */
    public static void f_setPVSystem(EnergyModel em, GridConnection GC, double v_rooftopPV_kWp) {
        J_EAProduction pvAsset = findFirst(GC.c_productionAssets, p -> p.getEAType() == OL_EnergyAssetType.PHOTOVOLTAIC);
        if (pvAsset != null) {
            if (v_rooftopPV_kWp == 0) {
                pvAsset.removeEnergyAsset();
            } else {
                pvAsset.setCapacityElectric_kW(v_rooftopPV_kWp, GC);
            }
        } else {
            if (v_rooftopPV_kWp != 0) {
                f_addPVAsset(em, GC, OL_EnergyAssetType.PHOTOVOLTAIC, v_rooftopPV_kWp);
            }
        }
    }

    /**
     * f_addPVAsset (UI_company Functions.java:1420-1433) — VERBATIM. Creates the PV {@link J_EAProduction} with the
     * fixed name "Solar Panels" and ALWAYS the 35&deg;-South profile ({@code pp_PVProduction35DegSouth_fr}) — the
     * planned orientation is ignored (quirk 5). Then rebuilds THIS GC's active-asset metadata so the newly-added
     * PV flow ({@code pvProductionElectric_kW}) is registered; {@code f_runRapidSimulation} reads
     * {@code GC.v_liveAssetsMetaData.activeAssetFlows} at run start (EnergyModel.java:551), so this per-GC update
     * is what makes the added PV appear in the results (the terminal {@code f_setActive} is a no-op for an
     * already-active GC and does NOT rebuild).
     */
    private static void f_addPVAsset(EnergyModel em, GridConnection parentGC, OL_EnergyAssetType asset_type, double installedPower_kW) {
        String asset_name = "Solar Panels";
        double capacityElectric_kW = installedPower_kW;
        J_TimeParameters timeParameters = em.p_timeParameters;

        new J_EAProduction(parentGC, asset_type, asset_name, OL_EnergyCarriers.ELECTRICITY, capacityElectric_kW, timeParameters, em.pp_PVProduction35DegSouth_fr);
        parentGC.v_liveAssetsMetaData.updateActiveAssetData(new ArrayList<GridConnection>(List.of(parentGC)));
    }

    /**
     * f_setHeatingType (UI_company Functions.java:234-400) — VERBATIM, with two headless adaptations in the
     * UNREACHABLE-for-BP {@code DISTRICTHEAT} branch: the UI-only {@code f_setErrorScreen(...)} banner is rendered
     * as {@link Utilities#traceln} (no physics), and {@code setLatLon} is the Agent-shim method (GridNode extends
     * Agent) so it ports as-is. The :237 early-return (quirk 4) ALWAYS fires for BP because the loader sets
     * {@code plannedHeatingType == currentHeatingType} and {@code GC.f_getCurrentHeatingType()} returns exactly
     * that stored type &rarr; heating apply is a guaranteed no-op. Body ported for faithfulness / later milestones.
     */
    public static void f_setHeatingType(EnergyModel em, GridConnection GC, OL_GridConnectionHeatingType selectedHeatingType) {
        // Check if selected is not the same as previous, if not: continue with the setting of new heating type
        if (GC.f_getCurrentHeatingType() == selectedHeatingType) {
            //traceln("Selected heating type is the same as previous heating type");
            return;
        }

        // Remove from heat grid if it was connected to one.
        GC.p_parentNodeHeat = null;
        GC.p_parentNodeHeatID = null;

        // Remove primary heating asset
        GC.f_removeAllHeatingAssets();

        // Get needed cacacity
        double capacityThermal_kW;

        // Select heat demand consumption asset
        J_EAConsumption heatDemandAsset = findFirst(GC.c_consumptionAssets, j_ea -> j_ea.getEAType() == OL_EnergyAssetType.HEAT_DEMAND);

        // Check heating demand asset is null (shouldnt be possible)
        if (heatDemandAsset != null) {
            capacityThermal_kW = heatDemandAsset.getBaseConsumption_kWh() / 8760 * 10; // --> average hourly consumption * 10 --> to always have enough capacity
        } else {
            // Select profile heat demand asset
            J_EAProfile heatDemandAsset_Profile = findFirst(GC.c_profileAssets, j_ea -> j_ea.getEnergyCarrier() == OL_EnergyCarriers.HEAT);

            if (heatDemandAsset_Profile != null) {
                capacityThermal_kW = heatDemandAsset_Profile.getPeakConsumptionPower_kW();//heatDemandAsset_Profile.getProfileScaling_fr() * max(heatDemandAsset_Profile.a_energyProfile_kWh)*4;
            } else {
                Utilities.traceln("No heating demand asset found for GC:" + GC.p_gridConnectionID);
                Utilities.traceln("--> No heating asset created");
                return;
            }
        }

        capacityThermal_kW = capacityThermal_kW * 2;//For now just make it always twice as high, to be able to support savings/additional consumption slider settings.

        // Algemeen
        J_TimeParameters timeParameters = em.p_timeParameters;
        double efficiency;
        double outputTemperature_degC;

        // Heatpump specifieke parameters
        double baseTemperature_degC = em.pp_ambientTemperature_degC.getCurrentValue();
        double capacityElectric_kW;
        OL_AmbientTempType ambientTempType;
        double sourceAssetHeatPower_kW;
        double belowZeroHeatpumpEtaReductionFactor;

        // Create selected heating type
        switch (selectedHeatingType) {
            case GAS_BURNER:

                // Add primary heating asset (gasburner)
                efficiency = em.avgc_data.avgEfficiencyGasBurner_fr();
                outputTemperature_degC = em.avgc_data.avgOutputTemperatureGasBurner_degC();

                new J_EAConversionGasBurner(GC, capacityThermal_kW, efficiency, timeParameters, outputTemperature_degC);

                break;

            case HYBRID_HEATPUMP:

                // Add primary heating asset (heatpump)
                capacityElectric_kW = capacityThermal_kW / 3; //-- /3, want is hybride, dus kleiner
                efficiency = em.avgc_data.avgEfficiencyHeatpump_fr();
                outputTemperature_degC = em.avgc_data.avgOutputTemperatureHybridHeatpump_degC();
                ambientTempType = OL_AmbientTempType.AMBIENT_AIR;
                sourceAssetHeatPower_kW = 0;
                belowZeroHeatpumpEtaReductionFactor = 1;

                // c_ambientDependentAssets registration happens in the engine (GridConnection
                // .f_connectToJ_EAFlex, :1027) when the J_EA ctor self-attaches — not here.
                new J_EAConversionHeatPump(GC, capacityElectric_kW, efficiency, timeParameters, outputTemperature_degC, baseTemperature_degC, sourceAssetHeatPower_kW, belowZeroHeatpumpEtaReductionFactor, ambientTempType);

                // Add secondary heating asset (gasburner)
                efficiency = em.avgc_data.avgEfficiencyGasBurner_fr();
                outputTemperature_degC = em.avgc_data.avgOutputTemperatureGasBurner_degC();

                J_EAConversionGasBurner gasBurnerHybrid = new J_EAConversionGasBurner(GC, capacityThermal_kW, efficiency, timeParameters, outputTemperature_degC);
                //GC.p_secondaryHeatingAsset = gasBurnerHybrid;

                break;

            case ELECTRIC_HEATPUMP:

                // Add primary heating asset (heatpump)
                capacityElectric_kW = capacityThermal_kW;
                efficiency = em.avgc_data.avgEfficiencyHeatpump_fr();
                outputTemperature_degC = em.avgc_data.avgOutputTemperatureElectricHeatpump_degC();
                ambientTempType = OL_AmbientTempType.AMBIENT_AIR;
                sourceAssetHeatPower_kW = 0;
                belowZeroHeatpumpEtaReductionFactor = 1;

                new J_EAConversionHeatPump(GC, capacityElectric_kW, efficiency, timeParameters, outputTemperature_degC, baseTemperature_degC, sourceAssetHeatPower_kW, belowZeroHeatpumpEtaReductionFactor, ambientTempType);

                // Add secondary heating asset (if needed??)		//E-boiler!!??
                break;

            case HYDROGENBURNER:

                efficiency = em.avgc_data.avgEfficiencyHydrogenBurner_fr();
                outputTemperature_degC = em.avgc_data.avgOutputTemperatureHydrogenBurner_degC();

                // Add primary heating asset (hydrogenburner)
                new J_EAConversionHydrogenBurner(GC, capacityThermal_kW, efficiency, timeParameters, outputTemperature_degC);

                break;

            case DISTRICTHEAT:

                efficiency = em.avgc_data.avgEfficiencyDistrictHeatingDeliverySet_fr();
                outputTemperature_degC = em.avgc_data.avgOutputTemperatureDistrictHeatingDeliverySet_degC();

                new J_EAConversionHeatDeliverySet(GC, capacityThermal_kW, efficiency, timeParameters, outputTemperature_degC);

                // Add GC to heat grid if it exists, else create new one
                GC.p_parentNodeHeat = findFirst(em.f_getRootGridNodes(), node -> node.p_energyCarrier == OL_EnergyCarriers.HEAT);
                if (GC.p_parentNodeHeat == null) {
                    GridNode GN_heat = em.add_pop_gridNodes();
                    GN_heat.p_gridNodeID = "Heatgrid";

                    // Check wether transformer capacity is known or estimated
                    GN_heat.p_capacity_kW = 1000000;
                    GN_heat.p_realCapacityAvailable = false;

                    // Basic GN information
                    GN_heat.p_description = "Warmtenet";

                    // Define node type
                    GN_heat.p_nodeType = OL_GridNodeType.HT;
                    GN_heat.p_energyCarrier = OL_EnergyCarriers.HEAT;

                    // Define GN location
                    GN_heat.p_latitude = 0;
                    GN_heat.p_longitude = 0;
                    GN_heat.setLatLon(GN_heat.p_latitude, GN_heat.p_longitude);

                    // Connect
                    GC.p_parentNodeHeat = GN_heat;

                    // Show warning that heat grid is not a simple solution
                    // HEADLESS ADAPTATION: source calls the UI-only f_setErrorScreen(...) error banner (absent
                    // headless, no physics) — rendered as traceln. Unreachable for BP (DISTRICTHEAT never planned).
                    Utilities.traceln("LET OP: Er is nu een 'warmtenet' gecreeerd. Maar er is geen warmtebron aanwezig in het model. Daarom zal de benodigde warmte voor het warmtenet in de resultaten te zien zijn als warmte import.");
                }
                GC.p_parentNodeHeatID = GC.p_parentNodeHeat.p_gridNodeID;
                break;

            case GAS_CHP:

                efficiency = em.avgc_data.avgEfficiencyCHP_thermal_fr() + em.avgc_data.avgEfficiencyCHP_electric_fr();
                outputTemperature_degC = em.avgc_data.avgOutputTemperatureCHP_degC();
                double outputCapacityElectric_kW = (capacityThermal_kW / em.avgc_data.avgEfficiencyCHP_thermal_fr()) * em.avgc_data.avgEfficiencyCHP_electric_fr();

                new J_EAConversionGasCHP(GC, outputCapacityElectric_kW, capacityThermal_kW, efficiency, timeParameters, outputTemperature_degC);

                break;
        }

        // Add a management for the chosen heating type
        GC.f_addHeatManagement(selectedHeatingType, false);
    }

    // ================================================================ PHASE 3c — assemble per-company apply

    /**
     * TO BE REMOVED, LIVES IN SCENARIOFUTURE NOW!!
     * applyFuture — drives the EXACT {@code f_setScenarioFuture} (UI_company Functions.java:1-95) order, reading
     * the GC's {@link J_scenario_Future} from {@code em.c_scenarioMap_Future} (keyed by {@code p_uid}). Slider/
     * radio/checkbox {@code setValue}/{@code setSelected} calls are folded into the effect functions their action
     * bodies invoke. Savings + curtailment are no-ops (fields never set, quirk 3). The vehicle setters and
     * trip-tracker reset are STUBBED this milestone. {@code f_setActive} runs LAST (rebuilds active-asset metadata
     * for a GC that flips active-state).
     */
    public static void applyFuture(EnergyModel em, GridConnection GC) {
        J_scenario_Future s = em.c_scenarioMap_Future.get(GC.p_uid);
        if (s == null) {
            return; // not a scenario-tracked company GC
        }

        // rb_scenariosPrivateUI.setValue(2, false) — UI radio, no-op headless.

        // Heating savings — sl_heatDemandCompanyReduction.setValue(plannedHeatSavings_pct, true).
        // plannedHeatSavings_pct is always 0 (quirk 3) and no reduction is applied at load -> guaranteed no-op.

        // Heating type — source maps plannedHeatingType->radio index->(disabled radio action). Folded to the
        // direct effect call; plannedHeatingType == currentHeatingType (loader) so f_setHeatingType early-returns.
        f_setHeatingType(em, GC, s.getPlannedHeatingType());

        // Electricity savings — sl_electricityDemandCompanyReduction.setValue(0, true) -> no-op (quirk 3).

        // Connection capacity (Physical + Delivery + Feedin)
        double requestedContractDeliveryCapacity_kW = s.getRequestedContractDeliveryCapacity_kW();
        double requestedContractFeedinCapacity_kW = s.getRequestedContractFeedinCapacity_kW();
        double requestedPhysicalConnectionCapacity_kW = s.getRequestedPhysicalConnectionCapacity_kW();
        GC.v_liveConnectionMetaData.setCapacities_kW(requestedContractDeliveryCapacity_kW, requestedContractFeedinCapacity_kW, requestedPhysicalConnectionCapacity_kW);
        f_setGCCapacity(em, GC, requestedContractDeliveryCapacity_kW, "DELIVERY");
        f_setGCCapacity(em, GC, requestedContractFeedinCapacity_kW, "FEEDIN");

        // Solar panel power — sl_rooftopPVCompany.setValue(plannedPV_kW, true). The REAL delta (7 survey GCs).
        f_setPVSystem(em, GC, s.getPlannedPV_kW());

        // Battery capacity — sl_batteryCompany.setValue(plannedBatteryCapacity_kWh, true). ==current for BP.
        f_setBattery(em, GC, s.getPlannedBatteryCapacity_kWh());

        // Curtailment — cb_curtailmentCompany.setSelected(plannedCurtailment, true). plannedCurtailment always
        // false (quirk 3); notify=TRUE here vs FALSE in applyCurrent (quirk 6 asymmetry). No curtailment loads on
        // BP companies -> nil effect; no headless curtailment subsystem to fire. Reproduced as a no-op.

        // Mobility savings — sl_mobilityDemandCompanyReduction.setValue(0, true) -> no-op (quirk 3).

        // ---- Vehicles (H2 THEN EV per class — "VOLGORDE BELANGRIJK", quirk 7) ----
        // MILESTONE B (live): f_setHydrogen/Electric/PetroleumFuelVehicleSliders + f_createVehicle over
        // c_orderedVehicles/c_additionalVehicles. Absolute planned targets; conversions reuse trip trackers,
        // brand-new additional vehicles get default trackers (f_connectTripTracker). REAL EV delta for the fixture.
        VehicleScenario.applyFutureVehicles(em, GC, s);

        // set active if active in future — LAST (rebuilds v_liveAssetsMetaData for a flipped GC).
        GC.f_setActive(s.getIsActiveInFuture(), em.p_timeParameters, em.p_timeVariables);

        // Reset triptrackers — f_resetAllVehiclesToOriginalTripTracker() (no-op headless: no custom trip config).
        VehicleScenario.f_resetAllVehiclesToOriginalTripTracker(em, GC);

        // rb_scenariosPrivateUI.setValue(1, false) — UI radio, no-op headless.
    }

    /**
     * TO BE REMOVED, LIVES IN SCENARIO CURRENT NOW!!
     * applyCurrent — mirrors {@code f_setScenarioCurrent} (UI_company Functions.java:136-232), reading the GC's
     * {@link J_scenario_Current} from {@code em.c_scenarioMap_Current}. Savings literally 0; PV/battery use the
     * preset mins ({@code v_minPVSlider=roundToInt(currentPV_kW)}, {@code v_minBatSlider=roundToInt(
     * currentBatteryCapacity_kWh)}); curtailment {@code setSelected(false, notify=FALSE)} (quirk 6 — does NOT fire
     * removal). For a model loaded in the Current state this is a faithful idempotent no-op (caps==current,
     * PV difference==0, battery 0, heating early-return, {@code f_setActive} no-op) — which is what keeps the
     * BP-Huidige golden byte-identical when the default scenario re-applies Current.
     */
    public static void applyCurrent(EnergyModel em, GridConnection GC) {
        J_scenario_Current s = em.c_scenarioMap_Current.get(GC.p_uid);
        if (s == null) {
            return; // not a scenario-tracked company GC
        }

        // rb_scenariosPrivateUI.setValue(2, false) — UI radio, no-op headless.

        // Heating savings — sl_heatDemandCompanyReduction.setValue(0, true) -> no-op.

        // Heating type — folded direct effect; currentHeatingType == GC.f_getCurrentHeatingType() -> early-return.
        f_setHeatingType(em, GC, s.getCurrentHeatingType());

        // Electricity savings — sl_electricityDemandCompanyReduction.setValue(0, true) -> no-op.

        // Connection capacity (Physical + Delivery + Feedin) — all == current (loaded) values -> idempotent.
        double currentContractDeliveryCapacity_kW = s.getCurrentContractDeliveryCapacity_kW();
        double currentContractFeedinCapacity_kW = s.getCurrentContractFeedinCapacity_kW();
        double currentPhysicalConnectionCapacity_kW = s.getCurrentPhysicalConnectionCapacity_kW();
        GC.v_liveConnectionMetaData.setCapacities_kW(currentContractDeliveryCapacity_kW, currentContractFeedinCapacity_kW, currentPhysicalConnectionCapacity_kW);
        f_setGCCapacity(em, GC, currentContractDeliveryCapacity_kW, "DELIVERY");
        f_setGCCapacity(em, GC, currentContractFeedinCapacity_kW, "FEEDIN");

        // Solar panel power — sl_rooftopPVCompany.setValue(v_minPVSlider, true); v_minPVSlider = roundToInt(
        // currentPV_kW). currentPV_kW equals the loaded PV asset's capacity -> setCapacityElectric_kW difference 0.
        int v_minPVSlider = roundToInt(s.getCurrentPV_kW());
        f_setPVSystem(em, GC, v_minPVSlider);

        // Battery capacity — sl_batteryCompany.setValue(v_minBatSlider, true); v_minBatSlider = roundToInt(
        // currentBatteryCapacity_kWh). 0 for BP -> no-op.
        int v_minBatSlider = roundToInt(s.getCurrentBatteryCapacity_kWh());
        f_setBattery(em, GC, v_minBatSlider);

        // Curtailment — cb_curtailmentCompany.setSelected(false, false): notify=FALSE, does NOT fire removal
        // (quirk 6 asymmetry). No-op here (no curtailment loads).

        // Mobility savings — sl_mobilityDemandCompanyReduction.setValue(0, true) -> no-op.

        // ---- Vehicles (H2 THEN EV per class) ----  target==current for every class -> ZERO delta -> no
        // vehicle creation/removal, no collection mutation, no RNG (the idempotence that keeps BP-Huidige
        // byte-identical). f_setScenarioCurrent order: hydrogen slider then electric slider per class.
        VehicleScenario.applyCurrentVehicles(em, GC, s);

        // set active if active in present — LAST.
        GC.f_setActive(s.getIsCurrentlyActive(), em.p_timeParameters, em.p_timeVariables);

        // Reset triptrackers — f_resetAllVehiclesToOriginalTripTracker() (no-op headless: no custom trip config).
        VehicleScenario.f_resetAllVehiclesToOriginalTripTracker(em, GC);

        // rb_scenariosPrivateUI.setValue(0, false) — UI radio, no-op headless.
    }
}
