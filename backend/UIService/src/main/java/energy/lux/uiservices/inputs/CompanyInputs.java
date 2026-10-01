package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.uiservices.engineinterfaces.electricity.companydashboard.CompanyBatterySlider;
import energy.lux.uiservices.engineinterfaces.electricity.companydashboard.DashboardCurtailmentCheckbox;
import energy.lux.uiservices.engineinterfaces.electricity.companydashboard.DashboardElectricityReductionSlider;
import energy.lux.uiservices.engineinterfaces.electricity.companydashboard.DashboardPVSlider;
import energy.lux.uiservices.engineinterfaces.grid.DashboardDeliveryCapacitySlider;
import energy.lux.uiservices.engineinterfaces.grid.DashboardFeedinCapacitySlider;
import energy.lux.uiservices.engineinterfaces.heat.companyDashboard.CompanyHeatingSystemsRadioButton;
import energy.lux.uiservices.engineinterfaces.heat.companyDashboard.DashboardHeatReductionSlider;
import energy.lux.uiservices.engineinterfaces.mobility.companydashboard.DashboardMobilityReductionSlider;
import energy.lux.uiservices.engineinterfaces.mobility.companydashboard.DashboardSmartChargingCheckbox;
import energy.lux.uiservices.scenarios.VehicleScenario;
import energy.lux.uiservices.scenarios.CompanyScenarioRadioButton;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

/**
 * Every control (InputDef) of the company dashboard.
 * Analogue of ElectricityInputs, HeatInputs, MobilityInputs
 *
 * One instance serves every company connection: the definitions hold no connection, the caller passes the
 * one whose screen is open.
 */
public final class CompanyInputs {
    /**
     * The scenario radio, applied by {@link #applyValue} but not modelled here.
     */
    public static final String SCENARIO_RADIO_ID = "rb_scenariosPrivateUI";

    private record VehicleLabel(String dutch, String english) {
    }

    private static final Map<String, VehicleLabel> VEHICLE_LABELS = Map.ofEntries(
            Map.entry("sl_electricCarsCompany", new VehicleLabel("Auto's — Elektrisch", "Cars — Electric")),
            Map.entry("sl_hydrogenCarsCompany", new VehicleLabel("Auto's — Waterstof", "Cars — Hydrogen")),
            Map.entry("sl_petroleumFuelCarsCompany", new VehicleLabel("Auto's — Fossiele brandstof", "Cars — Fossil fuel")),
            Map.entry("sl_electricVansCompany", new VehicleLabel("Busjes — Elektrisch", "Vans — Electric")),
            Map.entry("sl_hydrogenVansCompany", new VehicleLabel("Busjes — Waterstof", "Vans — Hydrogen")),
            Map.entry("sl_petroleumFuelVansCompany", new VehicleLabel("Busjes — Fossiele brandstof", "Vans — Fossil fuel")),
            Map.entry("sl_electricTrucksCompany", new VehicleLabel("Trucks — Elektrisch", "Trucks — Electric")),
            Map.entry("sl_hydrogenTrucksCompany", new VehicleLabel("Trucks — Waterstof", "Trucks — Hydrogen")),
            Map.entry("sl_petroleumFuelTrucksCompany", new VehicleLabel("Trucks — Fossiele brandstof", "Trucks — Fossil fuel"))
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
                new DashboardDeliveryCapacitySlider().getInputDefWithDescriptions(),
                new DashboardFeedinCapacitySlider().getInputDefWithDescriptions(),
                new DashboardCurtailmentCheckbox().getInputDefWithDescriptions()
        );
    }

    private static List<InputDef> electricityInputs() {
        return List.of(
                new DashboardPVSlider().getInputDefWithDescriptions(),
                new CompanyBatterySlider().getInputDefWithDescriptions(),
                new DashboardElectricityReductionSlider().getInputDefWithDescriptions()
        );
    }

    private static List<InputDef> heatInputs() {
        return List.of(
                new CompanyHeatingSystemsRadioButton().getInputDefWithDescriptions(),
                new DashboardHeatReductionSlider().getInputDefWithDescriptions()
        );
    }

    private static List<InputDef> mobilityInputs() {
        List<InputDef> out = new ArrayList<>();
        out.add(new DashboardMobilityReductionSlider().getInputDefWithDescriptions());
        out.add(new DashboardSmartChargingCheckbox().getInputDefWithDescriptions());
        for (String id : VehicleScenario.companySliderIds()) {
            out.add(
                    new InputDef(
                            id,
                            VEHICLE_LABELS.get(id).dutch(),
                            VEHICLE_LABELS.get(id).english(),
                            "mobility",
                            0,
                            0,
                            1,
                            0,
                            "voertuigen",
                            InputType.SLIDER,
                            (m, gcs) -> VehicleScenario.companySlider(m, getSingle(gcs), id).value(),
                            (m, v, gcs) -> applyVehicleSlider(m, getSingle(gcs), id, v),
                            (m, gcs) -> {
                                VehicleScenario.VehicleSlider slider = VehicleScenario.companySlider(m, getSingle(gcs), id);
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
}
