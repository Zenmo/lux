package energy.lux.uiservices.catalog;

import static com.anylogic.engine.UtilitiesCollection.findFirst;
import com.anylogic.engine.Utilities;
import energy.lux.engine.*;
import energy.lux.engine.dataclasses.J_TimeParameters;
import energy.lux.engine.dataclasses.J_scenario_Current;
import energy.lux.engine.energyassets.*;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.*;
import energy.lux.engine.optionlists.*;
import java.util.*;

/**
 * G4-4 — the PER-GRID-CONNECTION mutation bodies of the remake's {@code UI_company} screen
 * ({@code Agents/UI_company/Code/Functions.java}), ported verbatim.
 *
 * <p><b>Why this file exists.</b> Every effect in the collection-wide input effects addresses a COLLECTION (all houses, all
 * companies, the three slider grid-connections). The company screen is the one screen in the model whose
 * controls address exactly ONE {@code GridConnection} — Ate's issue-#14 bullet "sliders specifically for a
 * single (company) GC". Three of its slider bodies have no collection-level twin at all
 * ({@code f_setGCCapacity}, {@code f_setBattery}, {@code f_setPVSystem}); they live here, verbatim, with only
 * the AnyLogic UI tail stripped (the {@code f_setScenario(2)} + {@code f_setSimulateYearScreen()} pair that
 * every company ActionCode ends with — the server does one batched {@code f_runRapidSimulation} instead, exactly
 * as the collection-wide input effects declares for its own stripped tails).
 *
 * <p><b>The other five live company controls need nothing new.</b> {@code sl_electricityDemandCompanyReduction},
 * {@code sl_heatDemandCompanyReduction}, {@code sl_mobilityDemandCompanyReduction}, {@code cb_curtailmentCompany}
 * and {@code cb_smartChargingCompany} run the SAME statements as their collection-level siblings — the company
 * ActionCode is literally the loop body of {@code f_setDemandReduction} / {@code f_setHeatDemandReduction} /
 * {@code f_setMobilityDemandReduction} / {@code f_setCurtailment} / {@code f_setChargingAttitude} over one GC.
 * {@link energy.lux.uiservices.inputs.CompanyInputs} therefore builds those effects with a single-element list rather than
 * duplicating them here: same code path, same anchors.
 *
 * <p><b>Provisional (Track K standing constraint).</b> Additive only — nothing existing changes shape. This
 * whole layer moves to the middle layer when Erik's API design (issue #2) lands.
 *
 * <p><i>PORT-DOC (bucket B) - written for the lux2 port, not AnyLogic-era text.</i>
 */
public final class CompanyEffects {
    private CompanyEffects() {
    }

    // ------------------------------------------------------------------ baseline
    /**
     * The loaded values a company slider's RANGE is measured against — {@code p_scenarioSettings_Current} in the
     * source, where {@code f_setGCCapacitySliderPresets} / {@code f_setPVSliderPresets} /
     * {@code f_setBatSliderPresets} read their bounds.
     *
     * <p>Read from {@link J_scenario_Current}, not snapshotted. See {@link #baseline}.
     */
    public record Baseline(double pv_kW, double battery_kWh, double delivery_kW, double feedin_kW, double physical_kW) {}

    /**
     * One connection's baseline, off the model's own per-company record.
     *
     * <p><b>Why the record and not a live snapshot.</b> {@link J_scenario_Current} is
     * {@code p_scenarioSettings_Current} ported — the loaders fill it at load
     * ({@code GenericCompanyBuilder}, {@code ZormCompanyBuilder}) and nothing writes it afterwards, so it is
     * the loaded state by construction. The catalogue used to take its own snapshot on the FIRST
     * {@code GET /company} instead, which is not the same instant: the main interface's company-PV slider
     * ({@code CompanyPVSlider}) mutates these very connections, so a snapshot taken after the user moved it
     * captured the MOVED value as the floor and the company screen could not be lowered back. That slider
     * already reads {@code getCurrentPV_kW()} for exactly this reason; this makes both screens agree.
     *
     * <p><b>The fallback.</b> Every {@code GCUtility} gets a record from the loaders, but
     * {@code GET /company} resolves an id against ALL grid connections and does not filter by type, so a
     * request naming a house or a battery lands here with nothing to read. Those connections fall back to
     * their live values — precisely what the old snapshot did, so nothing about that path changes. The boxed
     * getters are guarded rather than unboxed blind: a null deep inside a slider range would surface as an
     * NPE with no clue attached.
     */
    public static Baseline baseline(EnergyModel em, GridConnection GC) {
        J_scenario_Current current = em.c_scenarioMap_Current.get(GC.p_uid);
        if (current == null) {
            return new Baseline(
                    installedPV_kW(GC),
                    installedBattery_kWh(GC),
                    GC.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(),
                    GC.v_liveConnectionMetaData.getContractedFeedinCapacity_kW(),
                    GC.v_liveConnectionMetaData.getPhysicalCapacity_kW()
            );
        }
        return new Baseline(
                orZero(current.getCurrentPV_kW()),
                orZero(current.getCurrentBatteryCapacity_kWh()),
                orZero(current.getCurrentContractDeliveryCapacity_kW()),
                orZero(current.getCurrentContractFeedinCapacity_kW()),
                orZero(current.getCurrentPhysicalConnectionCapacity_kW())
        );
    }
}
