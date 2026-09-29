package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.I_ChargingManagement;
import energy.lux.engine.managementclasses.assetmanagements.chargingmanagements.J_ChargingManagementMaxAvailablePower;
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.I_CurtailManagement;
import energy.lux.engine.optionlists.OL_ChargingAttitude;
import energy.lux.uiservices.engineinterfaces.electricity.CompanyBatterySlider;
import energy.lux.uiservices.engineinterfaces.electricity.CompanyPVSlider;
import energy.lux.uiservices.engineinterfaces.grid.CapacitySliders;
import energy.lux.uiservices.engineinterfaces.electricity.CurtailmentCheckbox;
import energy.lux.uiservices.engineinterfaces.electricity.ElectricityReductionIncreaseSlider;
import energy.lux.uiservices.engineinterfaces.heat.CompanyHeatingSystemsRadioButton;
import energy.lux.uiservices.engineinterfaces.heat.HeatReductionIncreaseSlider;
import energy.lux.uiservices.engineinterfaces.mobility.MobilityReductionIncreaseSlider;
import energy.lux.uiservices.engineinterfaces.mobility.SmartChargingInput;
import energy.lux.uiservices.scenarios.VehicleScenario;
import energy.lux.uiservices.scenarios.CompanyScenarioRadioButton;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Every control (InputDef) of the company dashboard.
 * Analogue of ElectricityInputs, HeatInputs, MobilityInputs
 *
 * One instance serves every company connection: the definitions hold no connection, the caller passes the
 * one whose screen is open.
 */
public final class CompanyInputs {
    private static final double SAVINGS_MIN = -50;
    private static final double SAVINGS_MAX = 50;
    /**
     * The scenario radio, applied by {@link #applyValue} but not modelled here.
     */
    public static final String SCENARIO_RADIO_ID = "rb_scenariosPrivateUI";

    private static final int HEATING_CUSTOM = 4;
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

    private final List<InputDef> inputObjects;
    private final Map<String, InputDef> byId;

    public CompanyInputs() {
        List<InputDef> all = new ArrayList<>();
        all.addAll(gridInputs());
        all.addAll(electricityInputs());
        all.addAll(heatInputs());
        all.addAll(mobilityInputs());
        this.inputObjects = List.copyOf(all);

        LinkedHashMap<String, InputDef> index = new LinkedHashMap<>();
        for (InputDef d : this.inputObjects) {
            index.put(d.id(), d);
        }
        this.byId = Map.copyOf(index);
    }

    public List<InputDef> getInputObjects() {
        return this.inputObjects;
    }

    public static Set<String> vehicleSliderIds() {
        return VEHICLE_LABELS.keySet();
    }

    /// The InputDefinitions
    private static List<InputDef> gridInputs() {
        return List.of(
                new InputDef(
                        "sl_GCCapacityCompany",
                        "Contr. capaciteit (af.)",
                        "grid",
                        0,
                        0,
                        1,
                        0,
                        "kW",
                        InputType.SLIDER,
                        (m, gcs) -> CapacitySliders.GCCapacity_kW(single(gcs), CapacitySliders.DELIVERY),
                        (m, v, gcs) -> CapacitySliders.setGCCapacity_kW(single(gcs), v, CapacitySliders.DELIVERY),
                        (m, gcs) -> CapacitySliders.GCCapacityRange_kW(single(gcs))
                ),
                new InputDef(
                        "sl_GCCapacityCompany_Feedin",
                        "Contr. capaciteit (te.)",
                        "grid",
                        0,
                        0,
                        1,
                        0,
                        "kW",
                        InputType.SLIDER,
                        (m, gcs) -> CapacitySliders.GCCapacity_kW(single(gcs), CapacitySliders.FEEDIN),
                        (m, v, gcs) -> CapacitySliders.setGCCapacity_kW(single(gcs), v, CapacitySliders.FEEDIN),
                        (m, gcs) -> CapacitySliders.GCCapacityRange_kW(single(gcs))
                ),
                new InputDef(
                        "cb_curtailmentCompany",
                        "Curtailment opwek",
                        "grid",
                        0,
                        InputType.CHECKBOX,
                        (m, gcs) -> single(gcs).f_isAssetManagementActive(I_CurtailManagement.class) ? 1 : 0,
                        (m, v, gcs) -> CurtailmentCheckbox.setCurtailment(m, v != 0, List.of(single(gcs)))
                )
        );
    }

    private static List<InputDef> electricityInputs() {
        return List.of(
                new InputDef(
                        "sl_rooftopPVCompany",
                        "PV vermogen",
                        "electricity",
                        0,
                        0,
                        1,
                        0,
                        "kW",
                        InputType.SLIDER,
                        (m, gcs) -> CompanyPVSlider.companyPV_kWp(single(gcs)),
                        (m, v, gcs) -> CompanyPVSlider.setCompanyPV_kWp(m, v, single(gcs)),
                        (m, gcs) -> rounded(CompanyPVSlider.companyPVRange_kWp(m, single(gcs)))
                ),
                new InputDef(
                        "sl_batteryCompany",
                        "Batterij capaciteit",
                        "electricity",
                        0,
                        0,
                        1,
                        0,
                        "kWh",
                        InputType.SLIDER,
                        (m, gcs) -> CompanyBatterySlider.installedBattery_kWh(single(gcs)),
                        (m, v, gcs) -> CompanyBatterySlider.setBattery_kWh(m, v, single(gcs)),
                        (m, gcs) -> rounded(CompanyBatterySlider.batteryRange_kWh(single(gcs)))
                ),
                new InputDef(
                        "sl_electricityDemandCompanyReduction",
                        "Besparing elektriciteit",
                        "electricity",
                        SAVINGS_MIN,
                        SAVINGS_MAX,
                        1,
                        0,
                        "%",
                        InputType.SLIDER,
                        (m, gcs) -> ElectricityReductionIncreaseSlider.demandSavings_pct(List.of(single(gcs))),
                        (m, v, gcs) -> ElectricityReductionIncreaseSlider.setElectricityDemandReduction_pct(m, v, List.of(single(gcs))),
                        null
                )
        );
    }

    private static List<InputDef> heatInputs() {
        return List.of(
                new InputDef(
                        "rb_heatingTypePrivateUI",
                        "Warmte",
                        "heat",
                        HEATING_CUSTOM,
                        InputType.ENUM,
                        (m, gcs) -> CompanyHeatingSystemsRadioButton.companyHeatingTypeLabel(single(gcs)),
                        (m, v, gcs) -> CompanyHeatingSystemsRadioButton.setCompanyHeatingTypeFromLabelIndex(m, v, single(gcs)),
                        CompanyHeatingSystemsRadioButton.HEATING_LABELS,
                        List.of(HEATING_CUSTOM),
                        WHY_HEATING_CUSTOM
                ),
                new InputDef(
                        "sl_heatDemandCompanyReduction",
                        "Besparing warmte",
                        "heat",
                        SAVINGS_MIN,
                        SAVINGS_MAX,
                        1,
                        0,
                        "%",
                        InputType.SLIDER,
                        (m, gcs) -> HeatReductionIncreaseSlider.heatDemandReduction_pct(List.of(single(gcs))),
                        (m, v, gcs) -> HeatReductionIncreaseSlider.setHeatDemandReduction_pct(m, v, List.of(single(gcs))),
                        null
                )
        );
    }

    private static List<InputDef> mobilityInputs() {
        List<InputDef> out = new ArrayList<>();
        out.add(
                new InputDef(
                        "sl_mobilityDemandCompanyReduction",
                        "Besparing transport",
                        "mobility",
                        SAVINGS_MIN,
                        SAVINGS_MAX,
                        1,
                        0,
                        "%",
                        InputType.SLIDER,
                        (m, gcs) -> MobilityReductionIncreaseSlider.transportSavings_pct(List.of(single(gcs))),
                        (m, v, gcs) -> MobilityReductionIncreaseSlider.setMobilityDemandReduction_pct(m, v, List.of(single(gcs))),
                        null
                )
        );
        out.add(
                new InputDef(
                        "cb_smartChargingCompany",
                        "Slim laden",
                        "mobility",
                        0,
                        InputType.CHECKBOX,
                        (m, gcs) -> smartChargingOn(single(gcs)) ? 1 : 0,
                        (m, v, gcs) -> SmartChargingInput.setChargingAttitude(
                                m,
                                v != 0 ? OL_ChargingAttitude.MAX_POWER : OL_ChargingAttitude.SIMPLE,
                                List.of(single(gcs))
                        )
                )
        );
        for (String id : VehicleScenario.companySliderIds()) {
            out.add(
                    new InputDef(
                            id,
                            VEHICLE_LABELS.get(id),
                            "mobility",
                            0,
                            0,
                            1,
                            0,
                            "voertuigen",
                            InputType.SLIDER,
                            (m, gcs) -> VehicleScenario.companySlider(m, single(gcs), id).value(),
                            (m, v, gcs) -> applyVehicleSlider(m, single(gcs), id, v),
                            (m, gcs) -> {
                                VehicleScenario.VehicleSlider slider = VehicleScenario.companySlider(m, single(gcs), id);
                                return new double[] {slider.min(), slider.max()};
                            }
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
    private static void applyVehicleSlider(EnergyModel em, GridConnection gc, String id, double value) {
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
     * Apply one company-control value to one connection. Does not rapid run, but does update asset metadata.
     * Unknown and display-only ids are ignored.
     *
     * @return whether anything was applied
     */
    public boolean applyValue(EnergyModel em, String inputId, double value, GridConnection gc) {
        if (SCENARIO_RADIO_ID.equals(inputId)) {
            applyScenarioRadio(em, gc, value);
        } else {
            InputDef def = byId.get(inputId);
            if (def == null || def.effect() == null) {
                return false;
            }
            rejectImpossibleCapacity(gc, inputId, value);
            rejectRefusedOption(def, value);
            def.effect().apply(em, value, List.of(gc));
        }
        em.f_updateActiveAssetsMetaData();
        return true;
    }

    /**
     * The per-company scenario radio: the value is the position of a {@link CompanyScenarioRadioButton}.
     */
    private static void applyScenarioRadio(EnergyModel em, GridConnection gc, double value) {
        int preset = (int) Math.round(value);
        CompanyScenarioRadioButton[] scenarios = CompanyScenarioRadioButton.values();
        if (preset < 0 || preset >= scenarios.length) {
            throw new IllegalArgumentException(
                    SCENARIO_RADIO_ID + " = " + preset + " is outside [0, " + (scenarios.length - 1) + "]");
        }
        scenarios[preset].applyScenario(em, gc);
    }

    /**
     * Checked here because the engine checks too late: {@code J_ConnectionMetaData.setCapacities_kW} writes the
     * new capacity first and only then throws, leaving the impossible value on the connection.
     */
    private static void rejectImpossibleCapacity(GridConnection gc, String inputId, double capacity_kW) {
        if (!inputId.equals("sl_GCCapacityCompany") && !inputId.equals("sl_GCCapacityCompany_Feedin")) {
            return;
        }
        double physical_kW = gc.v_liveConnectionMetaData.getPhysicalCapacity_kW();
        if (capacity_kW < 0 || capacity_kW > physical_kW) {
            throw new IllegalArgumentException(
                    inputId + " = " + capacity_kW + " kW is outside [0, " + physical_kW
                    + "] — a contracted capacity can never exceed the physical capacity of the connection"
            );
        }
    }

    private static void rejectRefusedOption(InputDef def, double value) {
        if (def.kind() != InputType.ENUM) {
            return;
        }
        int option = (int) Math.round(value);
        if (option < 0 || option >= def.options().size() || def.disabledOptions().contains(option)) {
            String reason = def.optionReason() != null ? " — " + def.optionReason() : "";
            throw new IllegalArgumentException(def.id() + " = " + option + " is not an option this engine can apply" + reason);
        }
    }

    // ------------------------------------------------------------------ helpers

    /** A company control acts on exactly one connection: the one whose screen is open. */
    private static GridConnection single(List<GridConnection> gcs) {
        if (gcs.size() != 1) {
            throw new IllegalArgumentException(
                    "a company control acts on exactly one grid connection, not " + gcs.size()
            );
        }
        return gcs.get(0);
    }

    private static double[] rounded(double[] range) {
        return new double[] {Math.round(range[0]), Math.round(range[1])};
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
