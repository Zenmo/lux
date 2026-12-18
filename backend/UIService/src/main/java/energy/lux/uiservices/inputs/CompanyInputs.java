package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.uiservices.scenarios.CompanyScenarioRadioButton;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Every control (InputDefDefault) of the company dashboard.
 * Analogue of ElectricityInputs, HeatInputs, MobilityInputs
 *
 * One instance serves every company connection: the definitions hold no connection, the caller passes the
 * one whose screen is open.
 */
public class CompanyInputs {
    /**
     * The scenario radio, applied by {@link #applyValue} but not modelled here.
     */
    public static final String SCENARIO_RADIO_ID = "rb_scenariosPrivateUI";

    record VehicleLabel(String dutch, String english) {
    }

    static final Map<String, VehicleLabel> VEHICLE_LABELS = Map.ofEntries(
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

    protected final List<InputDefDefault> inputObjects;
    protected final Map<String, InputDefDefault> byId;

    public CompanyInputs(List<InputDefDefault> inputObjects) {
        this.inputObjects = List.copyOf(inputObjects);

        LinkedHashMap<String, InputDefDefault> index = new LinkedHashMap<>();
        for (InputDefDefault d : this.inputObjects) {
            index.put(d.id(), d);
        }
        this.byId = Map.copyOf(index);
    }

    public List<InputDefDefault> getInputObjects() {
        return this.inputObjects;
    }

    public static Set<String> vehicleSliderIds() {
        return VEHICLE_LABELS.keySet();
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
            InputDefDefault def = byId.get(inputId);
            if (def == null || def.effect() == null) {
                return false;
            }
            rejectImpossibleCapacity(gc, inputId, value);
            rejectRefusedOption(def, value);
            rejectLeavingRefusedOption(em, def, gc);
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

    private static void rejectRefusedOption(InputDefDefault def, double value) {
        if (def.kind() != InputType.ENUM) {
            return;
        }
        int option = (int) Math.round(value);
        if (option < 0 || option >= def.options().size() || def.disabledOptions().contains(option)) {
            String reason = def.optionReason() != null ? " — " + def.optionReason() : "";
            throw new IllegalArgumentException(def.id() + " = " + option + " is not an option this engine can apply" + reason);
        }
    }

    /**
     * Whether the connection is on an option of this control that the engine can not apply, such as a company
     * loaded with "Custom" heating. The engine can not build that option again, so the connection can not leave
     * it either: the screen shows the control disabled, and {@link #applyValue} refuses any other value.
     */
    public static boolean isOnRefusedOption(EnergyModel em, InputDefDefault def, List<GridConnection> gcs) {
        if (def.kind() != InputType.ENUM || def.reader() == null || def.disabledOptions().isEmpty()) {
            return false;
        }
        // A control that is not on the screen of this connection (a company without heating) is on no option.
        if (def.shown() != null && !def.shown().read(em, gcs)) {
            return false;
        }
        double current = def.reader().read(em, gcs);
        return Double.isFinite(current) && def.disabledOptions().contains((int) Math.round(current));
    }

    private static void rejectLeavingRefusedOption(EnergyModel em, InputDefDefault def, GridConnection gc) {
        if (isOnRefusedOption(em, def, List.of(gc))) {
            String reason = def.optionReason() != null ? " — " + def.optionReason() : "";
            throw new IllegalArgumentException(def.id() + " can not be changed for " + gc.p_gridConnectionID
                    + ": it is on an option this engine can not build again" + reason);
        }
    }
}
