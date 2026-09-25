package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.I_ChargingManagement;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.J_ChargingManagementMaxAvailablePower;
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.I_CurtailManagement;
import energy.lux.engine.optionlists.OL_ChargingAttitude;
import energy.lux.engine.optionlists.OL_GridConnectionHeatingType;
import energy.lux.uiservices.catalog.CompanyEffects;
import energy.lux.uiservices.inputs.engineinterfaces.electricity.CompanyBatterySlider;
import energy.lux.uiservices.inputs.engineinterfaces.electricity.CompanyPVSlider;
import energy.lux.uiservices.inputs.engineinterfaces.grid.CapacitySliders;
import energy.lux.uiservices.inputs.engineinterfaces.electricity.CurtailmentCheckbox;
import energy.lux.uiservices.inputs.engineinterfaces.electricity.ElectricityReductionIncreaseSlider;
import energy.lux.uiservices.inputs.engineinterfaces.heat.HeatReductionIncreaseSlider;
import energy.lux.uiservices.inputs.engineinterfaces.mobility.MobilityReductionIncreaseSlider;
import energy.lux.uiservices.inputs.engineinterfaces.mobility.SmartChargingInput;
import energy.lux.uiservices.scenarios.VehicleScenario;
import energy.lux.uiservices.catalog.CompanyScenarioEffects;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Every control (InputDef) of the company dashboard.
 * Analogue of ElectricityInputs, HeatInputs, MobilityInputs
 */
public final class CompanyInputs {
    private static final double SAVINGS_MIN = -50;
    private static final double SAVINGS_MAX = 50;
    /**
     * The scenario radio, applied by {@link #applyValues} but not modelled here.
     */
    public static final String SCENARIO_RADIO_ID = "rb_scenariosPrivateUI";
    private static final List<String> HEATING_LABELS =
            List.of("HR ketel aardgas", "Hybride warmtepomp", "Elek. warmtepomp", "Warmtenet", "Custom");
    private static final List<OL_GridConnectionHeatingType> HEATING_OPTIONS = List.of(
            OL_GridConnectionHeatingType.GAS_BURNER,
            OL_GridConnectionHeatingType.HYBRID_HEATPUMP,
            OL_GridConnectionHeatingType.ELECTRIC_HEATPUMP,
            OL_GridConnectionHeatingType.DISTRICTHEAT
    );
    private static final String WHY_HEATING_CUSTOM =
            "\"Custom\" is geen optie die geselecteerd kan worden voor bedrijven. Deze optie is gereserveerd voor"
            + " bedrijven die ingeladen worden met verwarmingssystemen die niet onder bovenstaande opties vallen,"
            + " of een combinatie zijn van meerdere van deze opties.";
    private static final Map<String, String> VEHICLE_LABELS = Map.ofEntries(
            Map.entry("sl_electricCarsCompany", "Auto's — Elektrisch"),
            Map.entry("sl_hydrogenCarsCompany", "Auto's — Waterstof"),
            Map.entry("sl_petroleumFuelCarsCompany", "Auto's — Fossiele brandstof"),
            Map.entry("sl_electricVansCompany", "Busjes — Elektrisch"),
            Map.entry("sl_hydrogenVansCompany", "Busjes — Waterstof"),
            Map.entry("sl_petroleumFuelVansCompany", "Busjes — Fossiele brandstof"),
            Map.entry("sl_electricTrucksCompany", "Trucks — Elektrisch"),
            Map.entry("sl_hydrogenTrucksCompany", "Trucks — Waterstof"),
            Map.entry("sl_petroleumFuelTrucksCompany", "Trucks — Fossiele brandstof")
    );
    /**
     * TODO: Remove this ordering? We don't want to allow the user to 'batch apply',
     * in our own tests we can avoid it ourselves? Maybe replace it with an error
     * if you apply a scenario change in batch with other changes,
     * or multiple vehicle fuel changes of the same vehicle type.
     */
    /**
     * Application order, inherited byte-identical from {@code CompanyCatalog.applyValues} (its two loops —
     * twelve ids, then the nine vehicle sliders — flattened into one list).
     *
     * <p>The scenario radio must run first: {@code CompanyScenarioEffects.applyCurrentToCompany}/{@code applyFutureToCompany} write the
     * heating type, all three capacities, PV, battery, curtailment, the savings sliders and the whole fleet, so
     * a slider in the same batch has to land after it or be silently overwritten. The pause toggle is last of
     * the twelve but BEFORE the vehicles, unlike {@code applyCurrent} which runs {@code f_setActive} after
     * them; {@code f_updateActiveAssetsMetaData} runs after every effect anyway. The middle ten are the
     * screen's group order — reproducibility, not a verified dependency.
     *
     * <p>The nine vehicle sliders run last in ALPHABETICAL id order, which matches neither the screen
     * (class-then-fuel) nor the source's H2-before-EV-per-class ("VOLGORDE BELANGRIJK", quirk #7 in
     * {@link VehicleScenario}). Each setter converts vehicles BETWEEN fuels within a class, so a batch touching
     * two sliders of one class can land differently than the source would. FLAGGED, not changed.
     */
    private static final List<String> APPLY_ORDER = buildApplyOrder();

    private static List<String> buildApplyOrder() {
        List<String> order = new ArrayList<>(List.of(
                SCENARIO_RADIO_ID,
                "sl_GCCapacityCompany",
                "sl_GCCapacityCompany_Feedin",
                "cb_curtailmentCompany",
                "sl_rooftopPVCompany",
                "sl_batteryCompany",
                "sl_electricityDemandCompanyReduction",
                "rb_heatingTypePrivateUI",
                "sl_heatDemandCompanyReduction",
                "sl_mobilityDemandCompanyReduction",
                "cb_smartChargingCompany"
        ));
        order.addAll(VEHICLE_LABELS.keySet().stream().sorted().toList());
        return List.copyOf(order);
    }

    private final GridConnection gc;
    private final CompanyEffects.Baseline baseline;
    private final String vehicleBoundsSource;
    private final List<InputDef> inputObjects;
    private final Map<String, InputDef> byId;

    private CompanyInputs(EnergyModel em, GridConnection gc) {
        this.gc = gc;
        this.baseline = CompanyEffects.baseline(em, gc);

        List<VehicleScenario.VehicleSlider> vehicles = VehicleScenario.companySliders(em, gc);
        this.vehicleBoundsSource = vehicles.isEmpty() ? null : vehicles.get(0).boundsSource();

        List<InputDef> all = new ArrayList<>();
        all.addAll(gridInputs(em));
        all.addAll(electricityInputs(em));
        all.addAll(heatInputs());
        all.addAll(mobilityInputs(vehicles));
        this.inputObjects = List.copyOf(all);

        LinkedHashMap<String, InputDef> index = new LinkedHashMap<>();
        for (InputDef d : this.inputObjects) {
            index.put(d.id(), d);
        }
        this.byId = Map.copyOf(index);
    }

    public static CompanyInputs forConnection(EnergyModel em, GridConnection gc) {
        return new CompanyInputs(em, gc);
    }

    public List<InputDef> getInputObjects() {
        return this.inputObjects;
    }

    public CompanyEffects.Baseline getBaseline() {
        return this.baseline;
    }

    public String getVehicleBoundsSource() {
        return this.vehicleBoundsSource;
    }

    public static Set<String> vehicleSliderIds() {
        return VEHICLE_LABELS.keySet();
    }

    /// The InputDefinitions
    private List<InputDef> gridInputs(EnergyModel em) {
        List<GridConnection> one = List.of(gc);
        return List.of(
                new InputDef(
                        "sl_GCCapacityCompany",
                        "Contr. capaciteit (af.)",
                        "grid",
                        0,
                        baseline.physical_kW(),
                        1,
                        gc.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(),
                        "kW",
                        InputType.SLIDER,
                        m -> gc.v_liveConnectionMetaData.getContractedDeliveryCapacity_kW(),
                        (m, v) -> CapacitySliders.setGCCapacity(gc, v, CapacitySliders.DELIVERY),
                        null
                ),
                new InputDef(
                        "sl_GCCapacityCompany_Feedin",
                        "Contr. capaciteit (te.)",
                        "grid",
                        0,
                        baseline.physical_kW(),
                        1,
                        gc.v_liveConnectionMetaData.getContractedFeedinCapacity_kW(),
                        "kW",
                        InputType.SLIDER,
                        m -> gc.v_liveConnectionMetaData.getContractedFeedinCapacity_kW(),
                        (m, v) -> CapacitySliders.setGCCapacity(gc, v, CapacitySliders.FEEDIN),
                        null
                ),
                new InputDef("cb_curtailmentCompany", "Curtailment opwek", "grid", 0, InputType.CHECKBOX, m -> gc.f_isAssetManagementActive(
                        I_CurtailManagement.class
                )
                ? 1
                : 0, (m, v) -> CurtailmentCheckbox.setCurtailment(m, v != 0, one))
        );
    }

    private List<InputDef> electricityInputs(EnergyModel em) {
        List<GridConnection> one = List.of(gc);
        double[] pvRange = CompanyPVSlider.companyPVRange_kWp(em, gc);
        double pvMin = Math.round(pvRange[0]);
        double pvMax = Math.round(pvRange[1]);
        double batMin = Math.round(baseline.battery_kWh());
        double batMax = Math.max(batMin * 2, 1000 + 1000 * Math.ceil(baseline.pv_kW() / 1000.0));
        return List.of(
                new InputDef(
                        "sl_rooftopPVCompany",
                        "PV vermogen",
                        "electricity",
                        pvMin,
                        pvMax,
                        1,
                        CompanyEffects.installedPV_kW(gc),
                        "kW",
                        InputType.SLIDER,
                        m -> CompanyPVSlider.companyPV_kWp(gc),
                        (m, v) -> CompanyPVSlider.setCompanyPV_kWp(m, v, gc),
                        m -> CompanyPVSlider.companyPVRange_kWp(gc)
                ),
                new InputDef(
                        "sl_batteryCompany",
                        "Batterij capaciteit",
                        "electricity",
                        batMin,
                        batMax,
                        1,
                        CompanyEffects.installedBattery_kWh(gc),
                        "kWh",
                        InputType.SLIDER,
                        m -> CompanyEffects.installedBattery_kWh(gc),
                        (m, v) -> CompanyBatterySlider.setBattery(m, gc, v),
                        null
                ),
                new InputDef(
                        "sl_electricityDemandCompanyReduction",
                        "Besparing elektriciteit",
                        "electricity",
                        SAVINGS_MIN,
                        SAVINGS_MAX,
                        1,
                        CompanyEffects.electricitySavingsPct(gc),
                        "%",
                        InputType.SLIDER,
                        m -> CompanyEffects.electricitySavingsPct(gc),
                        (m, v) -> ElectricityReductionIncreaseSlider.setElectricityDemandReduction_pct(m, v, one),
                        null
                )
        );
    }

    private List<InputDef> heatInputs() {
        List<GridConnection> one = List.of(gc);
        return List.of(
                new InputDef(
                        "rb_heatingTypePrivateUI",
                        "Warmte",
                        "heat",
                        heatingRadioIndex(gc),
                        InputType.ENUM,
                        m -> heatingRadioIndex(gc),
                        (m, v) -> CompanyEffects.setHeatingType(m, gc, HEATING_OPTIONS.get((int) Math.round(v))),
                        HEATING_LABELS,
                        List.of(4),
                        WHY_HEATING_CUSTOM
                ),
                new InputDef(
                        "sl_heatDemandCompanyReduction",
                        "Besparing warmte",
                        "heat",
                        SAVINGS_MIN,
                        SAVINGS_MAX,
                        1,
                        CompanyEffects.heatSavingsPct(gc),
                        "%",
                        InputType.SLIDER,
                        m -> CompanyEffects.heatSavingsPct(gc),
                        (m, v) -> HeatReductionIncreaseSlider.setHeatDemandReduction_pct(m, v, one),
                        null
                )
        );
    }

    private List<InputDef> mobilityInputs(List<VehicleScenario.VehicleSlider> vehicles) {
        List<GridConnection> one = List.of(gc);
        List<InputDef> out = new ArrayList<>();
        out.add(
                new InputDef(
                        "sl_mobilityDemandCompanyReduction",
                        "Besparing transport",
                        "mobility",
                        SAVINGS_MIN,
                        SAVINGS_MAX,
                        1,
                        CompanyEffects.transportSavingsPct(gc),
                        "%",
                        InputType.SLIDER,
                        m -> CompanyEffects.transportSavingsPct(gc),
                        (m, v) -> MobilityReductionIncreaseSlider.setMobilityDemandReduction_pct(m, v, one),
                        null
                )
        );
        out.add(
                new InputDef("cb_smartChargingCompany", "Slim laden", "mobility", 0, InputType.CHECKBOX, m -> smartChargingOn(
                        gc
                )
                ? 1
                : 0, (m, v) -> SmartChargingInput.setChargingAttitude(
                        m,
                        v != 0 ? OL_ChargingAttitude.MAX_POWER : OL_ChargingAttitude.SIMPLE,
                        one))
        );
        for (VehicleScenario.VehicleSlider v : vehicles) {
            // Bounds are the preset formulas over the connection's scenario record and do not move
            // The min is passed to the reader because the quarter-hourly EV (ghost assets) clause adds it
            final int sliderMin = v.min();
            out.add(
                    new InputDef(
                            v.id(),
                            VEHICLE_LABELS.get(v.id()),
                            "mobility",
                            v.min(),
                            v.max(),
                            1,
                            v.value(),
                            "voertuigen",
                            InputType.SLIDER,
                            m -> VehicleScenario.companySliderValue(gc, v.type(), v.fuel(), sliderMin),
                            (m, value) -> applyVehicleSlider(m, v.id(), value),
                            null
                    )
            );
        }
        return out;
    }

    /**
     * One of the nine vehicle sliders, driven to an absolute target through the source's own setter.
     *
     * <p>An apply the replacement loops could not finish is REPORTED, not swallowed: {@code applyCompanySlider}
     * returns false when its guard tripped, and a silent false would leave the connection half-converted while
     * the response claimed success.
     */
    private void applyVehicleSlider(EnergyModel em, String id, double value) {
        if (!VehicleScenario.applyCompanySlider(em, gc, id, (int) Math.round(value))) {
            throw new IllegalStateException(
                    id
                    + ": de vervangings-loops konden deze wijziging niet afmaken "
                    + "(de tellers van deze aansluiting en haar voertuiglijsten spreken elkaar tegen). "
                    + "Er is niets stilzwijgend half toegepast — zie de engine-log, regel 'VEHICLE SLIDER GUARD'."
            );
        }
    }

    // ------------------------------------------------------------------ apply
    /**
     * Apply a batch of company-control values to this connection.
     *
     * <p>Unknown ids and ids whose control is display-only are IGNORED — the frontend never sends them, and a
     * hand-crafted request cannot reach unported physics through this door. Does NOT recompute; the server
     * batches one {@code f_runRapidSimulation}.
     *
     * <p><b>Deliberately NOT {@link InputCatalog#applyValues}.</b> That one ignores unknowns, applies in
     * definition order and returns void. This one pre-validates and rejects the WHOLE batch before touching
     * the model ({@link #rejectImpossibleCapacities}, {@link #rejectUndefinedChoices}), applies in a fixed
     * order ({@link #APPLY_ORDER}) and echoes what it applied. The two endpoints are not even served by the
     * same server, so there is nothing to converge on yet.
     *
     * <p><b>The scenario radio is handled here but not defined here.</b> Reworking per-company scenarios is
     * out of scope for this refactor, so its branch is the verbatim one from {@code CompanyCatalog}: it must
     * still run first, and it is still the one control whose "applied" echo can overstate what happened — for
     * a connection with no scenario record, {@code applyCurrent}/{@code applyFuture} early-return and this
     * still reports the id as applied. Known, unchanged, documented.
     *
     * @return the ids that were actually applied, in application order
     */
    public List<String> applyValues(EnergyModel em, Map<String, Double> values) {
        rejectImpossibleCapacities(values);
        rejectUndefinedChoices(values);
        List<String> applied = new ArrayList<>();
        for (String id : APPLY_ORDER) {
            Double v = values.get(id);
            if (v == null) {
                continue;
            }
            if (SCENARIO_RADIO_ID.equals(id)) {
                applyScenarioRadio(em, v);
            } else {
                // A throw from a vehicle slider's guard leaves the metadata refresh below unreached. That is the
                // one place this differs from the pre-refactor loop, and it is on a path that aborts the whole
                // response anyway — the connection is half-converted either way, which is what the message says.
                byId.get(id).effect().apply(em, v);
            }
            // faithful: f_resetSettings refreshes activeAssetFlows per effect
            em.f_updateActiveAssetsMetaData();
            applied.add(id);
        }
        return applied;
    }

    /**
     * The per-company scenario radio, verbatim from {@code CompanyCatalog.applyValues}. Choice 2 ("Custom")
     * applies nothing, which is what the source's own radio does — its ActionCode has no Custom branch.
     */
    private void applyScenarioRadio(EnergyModel em, double value) {
        int choice = (int) Math.round(value);
        if (choice == 0) {
            CompanyScenarioEffects.applyCurrentToCompany(em, gc);
        } else if (choice == 1) {
            CompanyScenarioEffects.applyFutureToCompany(em, gc);
        }
    }

    /**
     * Refuse a whole batch BEFORE touching the model when it asks for a contracted capacity above the physical
     * one.
     *
     * <p><b>Why this guard is here and not left to the engine.</b> {@code J_ConnectionMetaData.setCapacities_kW}
     * writes its three fields FIRST and throws its "can never be higher than physical" check AFTERWARDS, so a
     * rejected write leaves the connection carrying the impossible capacity and skips the parent-coop
     * propagation. That is a real wart in engine code we port verbatim and do not fix. This layer therefore
     * never hands the setter a value it will reject: the same bound the source's own slider enforces
     * ({@code f_setGCCapacitySliderPresets}: max = the physical capacity), applied before any mutation so a
     * multi-control batch is all-or-nothing.
     *
     * <p>Measured against the LIVE physical capacity rather than the baseline's, because that is the number
     * the engine's own check will use.
     */
    private void rejectImpossibleCapacities(Map<String, Double> values) {
        double physical = gc.v_liveConnectionMetaData.getPhysicalCapacity_kW();
        for (String id : List.of("sl_GCCapacityCompany", "sl_GCCapacityCompany_Feedin")) {
            Double v = values.get(id);
            if (v == null) {
                continue;
            }
            if (v < 0 || v > physical) {
                throw new IllegalArgumentException(
                        id
                        + " = "
                        + v
                        + " kW is outside [0, "
                        + physical
                        + "] — a contracted capacity can never exceed the physical capacity of the connection"
                );
            }
        }
    }

    /**
     * Refuse the choices the engine has no definition for, before touching the model — the same all-or-nothing
     * discipline {@link #rejectImpossibleCapacities} applies.
     *
     * <p>The heating radio's refused index is read off the definition's own {@code disabledOptions} rather than
     * restated here: the read path and the write path enforce ONE list, which is the whole point of that field
     * living on {@link InputDef}.
     */
    private void rejectUndefinedChoices(Map<String, Double> values) {
        InputDef heating = byId.get("rb_heatingTypePrivateUI");
        Double heatingValue = values.get("rb_heatingTypePrivateUI");
        if (heating != null && heatingValue != null) {
            int i = (int) Math.round(heatingValue);
            if (i < 0 || i >= HEATING_OPTIONS.size() || heating.disabledOptions().contains(i)) {
                throw new IllegalArgumentException(
                        "rb_heatingTypePrivateUI = " + i + " is not a heating type this engine can build — " + heating.optionReason()
                );
            }
        }
        Double scenario = values.get(SCENARIO_RADIO_ID);
        if (scenario != null) {
            int i = (int) Math.round(scenario);
            if (i < 0 || i > 2) {
                throw new IllegalArgumentException(SCENARIO_RADIO_ID + " = " + i + " is outside [0, 2]");
            }
        }
    }

    // ------------------------------------------------------------------ readers shared with the mapper
    /**
     * {@code f_setSelectedGCSliders} heating-radio reader (ALCODESTART::1725439625846), verbatim mapping:
     * GAS_BURNER 0, HYBRID_HEATPUMP 1, ELECTRIC_HEATPUMP 2, DISTRICTHEAT/LT_DISTRICTHEAT 3, else 4 (Custom).
     */
    private static int heatingRadioIndex(GridConnection gc) {
        return switch (gc.f_getCurrentHeatingType()) {
            case GAS_BURNER -> 0;
            case HYBRID_HEATPUMP -> 1;
            case ELECTRIC_HEATPUMP -> 2;
            case DISTRICTHEAT, LT_DISTRICTHEAT -> 3;
            default -> 4;
        };
    }

    /**
     * {@code f_setSelectedGCSliders} smart-charging reader (REMAKE_SPEC §4.3): the checkbox is on when the
     * connection's charging management is the max-available-power one.
     */
    private static boolean smartChargingOn(GridConnection gc) {
        if (!gc.f_isAssetManagementActive(I_ChargingManagement.class)) {
            return false;
        }
        return gc.f_getExternalAssetManagement(I_ChargingManagement.class) instanceof J_ChargingManagementMaxAvailablePower;
    }
}
