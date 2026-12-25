package energy.lux.uiservices.scenarios;
import static com.anylogic.engine.Utilities.roundToInt;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.dataclasses.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.uiservices.engineinterfaces.electricity.companydashboard.CompanyBatterySlider;
import energy.lux.uiservices.engineinterfaces.electricity.CompanyPVUtil;
import energy.lux.uiservices.engineinterfaces.grid.CapacityUtil;
import energy.lux.uiservices.engineinterfaces.heat.companyDashboard.CompanyHeatingSystemsRadioButton;

import java.util.function.BiConsumer;

/**
 * The scenario buttons of the company screen. The declaration order is the order of the buttons: the screen
 * posts the position of the one that was pressed.
 *
 * <p>The effects below are PHASE 3c of the BUSINESSPARK Current&harr;Future scenario port
 * (docs/handoffs/BP_FUTURE_MACHINERY_BLUEPRINT.md). The two per-company assemble-and-apply entry points,
 * ported VERBATIM from AnyLogic {@code UI_company/Code/Functions.java}
 * ({@code zero_Interface}-references rewritten to the passed {@link EnergyModel em}; UI slider/radio/checkbox
 * {@code setValue}/{@code setSelected} calls folded into the effect functions their action bodies invoke —
 * confirmed against {@code UI_company/Levels/Level.level.xml}).
 *
 * <p><b>MILESTONE A scope.</b> Only the NON-vehicle effects are live. The vehicle-conversion layer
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
 *   <li>#6 asymmetry: {@code applyFutureToCompany} fires the curtailment checkbox with {@code notify=true};
 *       {@code applyCurrentToCompany} with {@code notify=false} (does NOT fire removal). Nil effect here (no curtailment
 *       loads) but the flag is reproduced.</li>
 *   <li>#3 {@code plannedHeatSavings/ElectricitySavings/TransportSavings/Curtailment} are DEFINED but NEVER set
 *       (always 0/false) &rarr; savings/curtailment steps are no-ops; not wired.</li>
 * </ul>
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public enum CompanyScenarioRadioButton {

    CURRENT(
            "Huidige situatie",
            "Zet de instellingen van dit bedrijf terug naar de huidige situatie. Dit omvat o.a. de huidige " +
                    "hoeveelheid zonnepanelen, het huidige verwarmingssysteem en het originele aantal en type voertuigen.",
            "Reset this company's settings to the current situation. This covers, among other things, the solar " +
                    "panels installed today, the current heating system and the original number and types of vehicles.",
            CompanyScenarioRadioButton::applyCurrentToCompany
    ),
    FUTURE(
            "Toekomstplannen",
            "Pas de toekomstplannen van dit bedrijf toe zoals ze in de enquête zijn ingevuld. Dit omvat o.a. de " +
                    "toekomstige zonnepanelen, het nieuwe verwarmingssysteem en de elektrificatie van de voertuigvloot.",
            "Apply the future plans of this company as entered in the survey. This covers, among other things, the " +
                    "future solar panels, the new heating system and the electrification of the vehicle fleet.",
            CompanyScenarioRadioButton::applyFutureToCompany
    );

    private final String scenarioNameDutch;
    private final String scenarioInfoDutch;
    private final String scenarioInfoEnglish;
    private final BiConsumer<EnergyModel, GridConnection> effect;

    CompanyScenarioRadioButton(String scenarioNameDutch, String scenarioInfoDutch, String scenarioInfoEnglish,
                               BiConsumer<EnergyModel, GridConnection> effect) {
        this.scenarioNameDutch = scenarioNameDutch;
        this.scenarioInfoDutch = scenarioInfoDutch;
        this.scenarioInfoEnglish = scenarioInfoEnglish;
        this.effect = effect;
    }

    public String getScenarioNameDutch() { return scenarioNameDutch; }
    public String getScenarioInfoDutch() { return scenarioInfoDutch; }
    public String getScenarioInfoEnglish() { return scenarioInfoEnglish; }

    public void applyScenario(EnergyModel energyModel, GridConnection gc) {
        effect.accept(energyModel, gc);
    }

    // ================================================================ PHASE 3c — assemble per-company apply
    // Static, because ScenarioFuturePlansCompanies also applies the future plan to every company.

    /**
     * applyCurrentToCompany — mirrors {@code f_setScenarioCurrent} (UI_company Functions.java:136-232), reading the
     * GC's {@link CompanyScenarioCurrent} from {@code em.c_scenarioMap_Current}. Savings literally 0; PV/battery use the
     * preset mins ({@code v_minPVSlider=roundToInt(currentPV_kW)}, {@code v_minBatSlider=roundToInt(
     * currentBatteryCapacity_kWh)}); curtailment {@code setSelected(false, notify=FALSE)} (quirk 6 — does NOT fire
     * removal). {@code f_setActive} runs LAST.
     */
    public static void applyCurrentToCompany(EnergyModel em, GridConnection GC) {
        CompanyScenarioCurrent s = em.c_scenarioMap_Current.get(GC.p_uid);
        if (s == null) {
            return; // not a scenario-tracked company GC
        }

        ////FIX THIS OLD CODE OF PORT -> MISSES A LOT
        // rb_scenariosPrivateUI.setValue(2, false) — UI radio, no-op headless.

        // Heating savings — sl_heatDemandCompanyReduction.setValue(0, true) -> no-op.

        // Heating type — folded direct effect; currentHeatingType == GC.f_getCurrentHeatingType() -> early-return.
        CompanyHeatingSystemsRadioButton.setCompanyHeatingType(em, GC, s.getCurrentHeatingType());

        // Electricity savings — sl_electricityDemandCompanyReduction.setValue(0, true) -> no-op.

        // Connection capacity (Physical + Delivery + Feedin) — all == current (loaded) values -> idempotent.
        double currentContractDeliveryCapacity_kW = s.getCurrentContractDeliveryCapacity_kW();
        double currentContractFeedinCapacity_kW = s.getCurrentContractFeedinCapacity_kW();
        double currentPhysicalConnectionCapacity_kW = s.getCurrentPhysicalConnectionCapacity_kW();
        GC.v_liveConnectionMetaData.setCapacities_kW(currentContractDeliveryCapacity_kW, currentContractFeedinCapacity_kW, currentPhysicalConnectionCapacity_kW);
        CapacityUtil.setGCCapacity_kW(GC, currentContractDeliveryCapacity_kW, CapacityUtil.DELIVERY);
        CapacityUtil.setGCCapacity_kW(GC, currentContractFeedinCapacity_kW, CapacityUtil.FEEDIN);

        // Solar panel power — sl_rooftopPVCompany.setValue(v_minPVSlider, true); v_minPVSlider = roundToInt(
        // currentPV_kW). currentPV_kW equals the loaded PV asset's capacity -> setCapacityElectric_kW difference 0.
        int v_minPVSlider = roundToInt(s.getCurrentPV_kW());
        CompanyPVUtil.setCompanyPV_kWp(em, v_minPVSlider, GC);

        // Battery capacity — sl_batteryCompany.setValue(v_minBatSlider, true); v_minBatSlider = roundToInt(
        // currentBatteryCapacity_kWh). 0 for BP -> no-op.
        int v_minBatSlider = roundToInt(s.getCurrentBatteryCapacity_kWh());
        CompanyBatterySlider.setBattery_kWh(em, v_minBatSlider, GC);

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

    /**
     * applyFutureToCompany — drives the EXACT {@code f_setScenarioFuture} (UI_company Functions.java:1-95) order,
     * reading the GC's {@link CompanyScenarioFuture} from {@code em.c_scenarioMap_Future} (keyed by {@code p_uid}).
     * Slider/radio/checkbox {@code setValue}/{@code setSelected} calls are folded into the effect functions their
     * action bodies invoke. Savings + curtailment are no-ops (fields never set, quirk 3). {@code f_setActive} runs
     * LAST (rebuilds active-asset metadata for a GC that flips active-state).
     */
    public static void applyFutureToCompany(EnergyModel em, GridConnection GC) {
        CompanyScenarioFuture s = em.c_scenarioMap_Future.get(GC.p_uid);
        if (s == null) {
            return; // not a scenario-tracked company GC
        }

        // rb_scenariosPrivateUI.setValue(2, false) — UI radio, no-op headless.

        // Heating savings — sl_heatDemandCompanyReduction.setValue(plannedHeatSavings_pct, true).
        // plannedHeatSavings_pct is always 0 (quirk 3) and no reduction is applied at load -> guaranteed no-op.

        // Heating type — source maps plannedHeatingType->radio index->(disabled radio action). Folded to the
        // direct effect call; plannedHeatingType == currentHeatingType (loader) so f_setHeatingType early-returns.
        CompanyHeatingSystemsRadioButton.setCompanyHeatingType(em, GC, s.getPlannedHeatingType());

        // Electricity savings — sl_electricityDemandCompanyReduction.setValue(0, true) -> no-op (quirk 3).

        // Connection capacity (Physical + Delivery + Feedin)
        double requestedContractDeliveryCapacity_kW = s.getRequestedContractDeliveryCapacity_kW();
        double requestedContractFeedinCapacity_kW = s.getRequestedContractFeedinCapacity_kW();
        double requestedPhysicalConnectionCapacity_kW = s.getRequestedPhysicalConnectionCapacity_kW();
        GC.v_liveConnectionMetaData.setCapacities_kW(requestedContractDeliveryCapacity_kW, requestedContractFeedinCapacity_kW, requestedPhysicalConnectionCapacity_kW);
        CapacityUtil.setGCCapacity_kW(GC, requestedContractDeliveryCapacity_kW, CapacityUtil.DELIVERY);
        CapacityUtil.setGCCapacity_kW(GC, requestedContractFeedinCapacity_kW, CapacityUtil.FEEDIN);

        // Solar panel power — sl_rooftopPVCompany.setValue(plannedPV_kW, true). The REAL delta (7 survey GCs).
        CompanyPVUtil.setCompanyPV_kWp(em, s.getPlannedPV_kW(), GC);

        // Battery capacity — sl_batteryCompany.setValue(plannedBatteryCapacity_kWh, true). ==current for BP.
        CompanyBatterySlider.setBattery_kWh(em, s.getPlannedBatteryCapacity_kWh(), GC);

        // Curtailment — cb_curtailmentCompany.setSelected(plannedCurtailment, true). plannedCurtailment always
        // false (quirk 3); notify=TRUE here vs FALSE in applyCurrentToCompany (quirk 6 asymmetry). No curtailment
        // loads on BP companies -> nil effect; no headless curtailment subsystem to fire. Reproduced as a no-op.

        // Mobility savings — sl_mobilityDemandCompanyReduction.setValue(0, true) -> no-op (quirk 3).

        // ---- Vehicles (H2 THEN EV per class — "VOLGORDE BELANGRIJK", quirk 7) ----
        // MILESTONE B (live): f_setHydrogen/Electric/PetroleumFuelVehicleSliders + f_createVehicle over
        // orderedCollections.orderedVehicles/orderedCollections.additionalVehicles. Absolute planned targets; conversions reuse trip trackers,
        // brand-new additional vehicles get default trackers (f_connectTripTracker). REAL EV delta for the fixture.
        VehicleScenario.applyFutureVehicles(em, GC, s);

        // set active if active in future — LAST (rebuilds v_liveAssetsMetaData for a flipped GC).
        GC.f_setActive(s.getIsActiveInFuture(), em.p_timeParameters, em.p_timeVariables);

        // Reset triptrackers — f_resetAllVehiclesToOriginalTripTracker() (no-op headless: no custom trip config).
        VehicleScenario.f_resetAllVehiclesToOriginalTripTracker(em, GC);

        // rb_scenariosPrivateUI.setValue(1, false) — UI radio, no-op headless.
    }

}
