package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.CustomGridConnections;
import energy.lux.engine.gridconnections.CustomGridConnections.Kind;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_BatteryOperationMode;
import energy.lux.engine.optionlists.OL_PVOrientation;
import energy.lux.uiservices.engineinterfaces.electricity.CurtailmentCheckbox;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Every setting (InputDef) of the solar parks, wind parks and batteries a user draws on the map.
 * Analogue of CompanyInputs: each setting carries its label, range, reader and effect, and the engine does the
 * work behind them.
 *
 * One instance serves every drawn connection: the definitions hold no connection, the caller passes the one whose
 * settings are open.
 */
public final class CustomGcInputs {
    public static final String SOLAR_CAPACITY_KWPHA = "customGCSolarfarmInstalledCapacity_kWpha";
    public static final String SOLAR_CONTRACTED_KW = "customGCSolarfarmContractedCapacity_kW";
    public static final String SOLAR_CURTAILMENT = "customGCSolarfarmCurtailment";
    public static final String SOLAR_ORIENTATION = "customGCSolarfarmPVOrientation";
    public static final String WIND_CAPACITY_MW = "customGCWindfarmInstalledCapacity_MW";
    public static final String WIND_CONTRACTED_MW = "customGCWindfarmContractedCapacity_MW";
    public static final String WIND_CURTAILMENT = "customGCWindfarmCurtailment";
    public static final String BATTERY_STORAGE_MWH = "customGCGridBatteryInstalledCapacity_MWh";
    public static final String BATTERY_POWER_MW = "customGCGridBatteryInstalledCapacity_MW";
    public static final String BATTERY_ALGORITHM = "customGCGridBatteryAlgorithm";

    private static final List<String> PV_ORIENTATION_OPTIONS = List.of("Zuid (15°)", "Oost/West (35°)");
    private static final List<OL_PVOrientation> PV_ORIENTATIONS =
            List.of(OL_PVOrientation.SOUTH, OL_PVOrientation.EASTWEST);
    private static final List<String> BATTERY_MODE_OPTIONS = List.of("Zelfverbruik", "Peak shaving", "Prijssturing");
    private static final List<OL_BatteryOperationMode> BATTERY_MODES = List.of(
            OL_BatteryOperationMode.SELF_CONSUMPTION_PARENT_NODE,
            OL_BatteryOperationMode.PEAK_SHAVING_PARENT_NODE,
            OL_BatteryOperationMode.PRICE
    );

    /**
     * A contract only matters while curtailment is on: it is the limit curtailment holds production to. So the
     * contract is only shown then.
     */
    private static final Map<String, String> SHOWN_ONLY_WITH = Map.of(
            SOLAR_CONTRACTED_KW, SOLAR_CURTAILMENT,
            WIND_CONTRACTED_MW, WIND_CURTAILMENT
    );

    private final Map<Kind, List<InputDef>> byKind = new EnumMap<>(Kind.class);

    public CustomGcInputs() {
        byKind.put(Kind.SOLARFARM, solarfarmInputs());
        byKind.put(Kind.WINDFARM, windfarmInputs());
        byKind.put(Kind.BATTERY, batteryInputs());
    }

    /** The settings of one kind, in the order the page shows them. */
    public List<InputDef> inputsOf(Kind kind) {
        return byKind.get(kind);
    }

    /** Whether a setting belongs on the page of this connection right now. */
    public boolean isShown(EnergyModel em, Kind kind, InputDef def, GridConnection gc) {
        String toggleId = SHOWN_ONLY_WITH.get(def.id());
        if (toggleId == null) {
            return true;
        }
        InputDef toggle = find(kind, toggleId);
        return toggle != null && toggle.reader().read(em, List.of(gc)) != 0;
    }

    /**
     * Apply one setting to one drawn connection. Does not run the year. An id that is not a setting of this
     * kind is ignored.
     *
     * @return whether anything was applied
     */
    public boolean applyValue(EnergyModel em, Kind kind, String inputId, double value, GridConnection gc) {
        InputDef def = find(kind, inputId);
        if (def == null || def.effect() == null) {
            return false;
        }
        def.effect().apply(em, value, List.of(gc));
        return true;
    }

    /// The InputDefinitions
    private static List<InputDef> solarfarmInputs() {
        String group = Kind.SOLARFARM.name();
        return List.of(
                new InputDef(
                        SOLAR_CAPACITY_KWPHA,
                        "Vermogen per hectare",
                        group,
                        0,
                        0,
                        10,
                        0,
                        "kW/ha",
                        InputType.SLIDER,
                        (m, gcs) -> CustomGridConnections.solarPower_kWpha(single(gcs)),
                        (m, v, gcs) -> CustomGridConnections.setSolarPower_kWpha(single(gcs), v),
                        (m, gcs) -> CustomGridConnections.solarPowerRange_kWpha(m)
                ),
                new InputDef(
                        SOLAR_ORIENTATION,
                        "Oriëntatie",
                        group,
                        0,
                        InputType.ENUM,
                        (m, gcs) -> PV_ORIENTATIONS.indexOf(CustomGridConnections.solarOrientation(m, single(gcs))),
                        (m, v, gcs) -> CustomGridConnections.setSolarOrientation(m, single(gcs), option(PV_ORIENTATIONS, v)),
                        PV_ORIENTATION_OPTIONS
                ),
                curtailment(SOLAR_CURTAILMENT, group),
                new InputDef(
                        SOLAR_CONTRACTED_KW,
                        "Gecontracteerd vermogen",
                        group,
                        0,
                        0,
                        10,
                        0,
                        "kW",
                        InputType.SLIDER,
                        (m, gcs) -> CustomGridConnections.contractedFeedin_kW(single(gcs)),
                        (m, v, gcs) -> CustomGridConnections.setContractedFeedin_kW(single(gcs), v),
                        (m, gcs) -> CustomGridConnections.solarContractRange_kW(single(gcs))
                )
        );
    }

    private static List<InputDef> windfarmInputs() {
        String group = Kind.WINDFARM.name();
        return List.of(
                new InputDef(
                        WIND_CAPACITY_MW,
                        "Geïnstalleerd vermogen",
                        group,
                        0,
                        0,
                        0.1,
                        0,
                        "MW",
                        InputType.SLIDER,
                        (m, gcs) -> CustomGridConnections.windPower_MW(single(gcs)),
                        (m, v, gcs) -> CustomGridConnections.setWindPower_MW(single(gcs), v),
                        (m, gcs) -> CustomGridConnections.windPowerRange_MW(m)
                ),
                curtailment(WIND_CURTAILMENT, group),
                new InputDef(
                        WIND_CONTRACTED_MW,
                        "Gecontracteerd vermogen",
                        group,
                        0,
                        0,
                        0.1,
                        0,
                        "MW",
                        InputType.SLIDER,
                        (m, gcs) -> CustomGridConnections.contractedFeedin_MW(single(gcs)),
                        (m, v, gcs) -> CustomGridConnections.setContractedFeedin_MW(single(gcs), v),
                        (m, gcs) -> CustomGridConnections.windContractRange_MW(single(gcs))
                )
        );
    }

    private static List<InputDef> batteryInputs() {
        String group = Kind.BATTERY.name();
        return List.of(
                new InputDef(
                        BATTERY_STORAGE_MWH,
                        "Opslagcapaciteit",
                        group,
                        0,
                        0,
                        0.1,
                        0,
                        "MWh",
                        InputType.SLIDER,
                        (m, gcs) -> CustomGridConnections.batteryStorage_MWh(single(gcs)),
                        (m, v, gcs) -> CustomGridConnections.setBatteryStorage_MWh(m, single(gcs), v),
                        (m, gcs) -> CustomGridConnections.batteryStorageRange_MWh()
                ),
                new InputDef(
                        BATTERY_POWER_MW,
                        "Laadvermogen",
                        group,
                        0,
                        0,
                        0.05,
                        0,
                        "MW",
                        InputType.SLIDER,
                        (m, gcs) -> CustomGridConnections.batteryPower_MW(single(gcs)),
                        (m, v, gcs) -> CustomGridConnections.setBatteryPower_MW(single(gcs), v),
                        (m, gcs) -> CustomGridConnections.batteryPowerRange_MW(m, single(gcs))
                ),
                new InputDef(
                        BATTERY_ALGORITHM,
                        "Aansturing",
                        group,
                        0,
                        InputType.ENUM,
                        (m, gcs) -> BATTERY_MODES.indexOf(CustomGridConnections.batteryOperationMode(single(gcs))),
                        (m, v, gcs) -> CustomGridConnections.setBatteryOperationMode(m, single(gcs), option(BATTERY_MODES, v)),
                        BATTERY_MODE_OPTIONS
                )
        );
    }

    private static InputDef curtailment(String id, String group) {
        return new InputDef(
                id,
                "Curtailment opwek",
                group,
                0,
                InputType.CHECKBOX,
                (m, gcs) -> CurtailmentCheckbox.curtailmentActive(List.of(single(gcs))),
                (m, v, gcs) -> CurtailmentCheckbox.setCurtailment(m, v != 0, List.of(single(gcs)))
        );
    }

    // ------------------------------------------------------------------ helpers

    private InputDef find(Kind kind, String inputId) {
        for (InputDef def : byKind.get(kind)) {
            if (def.id().equals(inputId)) {
                return def;
            }
        }
        return null;
    }

    /** A drawn connection's setting acts on exactly one connection: the one whose settings are open. */
    private static GridConnection single(List<GridConnection> gcs) {
        if (gcs.size() != 1) {
            throw new IllegalArgumentException(
                    "a drawn connection's setting acts on exactly one grid connection, not " + gcs.size()
            );
        }
        return gcs.get(0);
    }

    /** The option a dropdown value points at. */
    private static <T> T option(List<T> options, double value) {
        int index = (int) Math.round(value);
        if (index < 0 || index >= options.size()) {
            throw new IllegalArgumentException("option " + index + " does not exist; there are " + options.size());
        }
        return options.get(index);
    }
}
