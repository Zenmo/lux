package energy.lux.uiservices.inputs;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.energyassets.J_EAStorageElectric;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.I_BatteryManagement;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementPeakShaving;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementPrice;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementSelfConsumptionGridNode;
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.I_CurtailManagement;
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.J_CurtailManagementContractCapacity;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_PVOrientation;
import energy.lux.uiservices.customgc.CustomGcKind;
import energy.lux.uiservices.customgc.CustomGcService;
import java.util.ArrayList;
import java.util.List;
import static energy.lux.uiservices.inputs.GridConnectionFilters.getSingle;

/**
 * Every control (InputDef) of a solar park, wind park or battery the user drew on the map.
 * Analogue of CompanyInputs.
 *
 * The definitions hold no connection: the caller passes the drawn asset whose settings are open.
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

    private static final double MIN_BATTERY_STORAGE_MWH = 0.2;
    private static final double MAX_BATTERY_STORAGE_MWH = 20;
    private static final double SLIDER_FP_EPSILON = 1E-10;

    private static final List<String> PV_ORIENTATION_OPTIONS = List.of("Zuid (35°)", "Oost/West (15°)");
    private static final List<String> BATTERY_ALGORITHM_OPTIONS =
            List.of("Zelfverbruik", "Peak shaving", "Prijssturing");

    private static final List<InputDef> INPUT_OBJECTS = inputObjects();

    private CustomGcInputs() {
    }

    /** The controls of one kind of drawn asset, in the order they are shown. */
    public static List<InputDef> inputsOf(CustomGcKind kind) {
        List<InputDef> out = new ArrayList<>();
        for (InputDef d : INPUT_OBJECTS) {
            if (d.group().equals(kind.toString())) {
                out.add(d);
            }
        }
        return out;
    }

    /**
     * Apply one control value to one drawn asset. A control of another kind of asset is ignored.
     *
     * @return whether anything was applied
     */
    public static boolean applyValue(EnergyModel em, GridConnection gc, String inputId, double value) {
        for (InputDef d : inputsOf(CustomGcService.kindOf(gc))) {
            if (d.id().equals(inputId)) {
                d.effect().apply(em, value, List.of(gc));
                return true;
            }
        }
        return false;
    }

    /// The InputDefinitions
    private static List<InputDef> inputObjects() {
        List<InputDef> all = new ArrayList<>();
        all.addAll(solarfarmInputs());
        all.addAll(windfarmInputs());
        all.addAll(batteryInputs());
        return List.copyOf(all);
    }

    private static List<InputDef> solarfarmInputs() {
        String group = CustomGcKind.SOLARFARM.toString();
        return List.of(
                new InputDef(
                        SOLAR_CAPACITY_KWPHA,
                        "Vermogen per hectare",
                        "Power per hectare",
                        group,
                        0,
                        0,
                        10,
                        0,
                        "kW/ha",
                        InputType.SLIDER,
                        (m, gcs) -> solarCapacity_kWpha(getSingle(gcs)),
                        (m, v, gcs) -> setSolarCapacity_kWpha(getSingle(gcs), v),
                        (m, gcs) -> new double[] {
                            (int) (0.8 * m.avgc_data.avgSolarFieldPower_kWppha()),
                            (int) (1.2 * m.avgc_data.avgSolarFieldPower_kWppha())
                        }
                ),
                new InputDef(
                        SOLAR_ORIENTATION,
                        "Oriëntatie",
                        "Orientation",
                        group,
                        0,
                        InputType.ENUM,
                        (m, gcs) -> pvOrientationIndex(m, getSingle(gcs)),
                        (m, v, gcs) -> setPvOrientation(m, getSingle(gcs), (int) v),
                        PV_ORIENTATION_OPTIONS
                ),
                curtailmentCheckbox(SOLAR_CURTAILMENT, group),
                new InputDef(
                        SOLAR_CONTRACTED_KW,
                        "Gecontracteerd vermogen",
                        "Contracted capacity",
                        group,
                        0,
                        0,
                        10,
                        0,
                        "kW",
                        InputType.SLIDER,
                        (m, gcs) -> getSingle(gcs).v_liveConnectionMetaData.getContractedFeedinCapacity_kW(),
                        (m, v, gcs) -> setContractedFeedin_kW(getSingle(gcs), v),
                        (m, gcs) -> new double[] {0, Math.ceil(pvCapacity_kW(getSingle(gcs)) / 10.0) * 10.0}
                ).withShown((m, gcs) -> isCurtailed(getSingle(gcs)))
        );
    }

    private static List<InputDef> windfarmInputs() {
        String group = CustomGcKind.WINDFARM.toString();
        return List.of(
                new InputDef(
                        WIND_CAPACITY_MW,
                        "Geïnstalleerd vermogen",
                        "Installed capacity",
                        group,
                        0.1,
                        0.1,
                        0.1,
                        0.1,
                        "MW",
                        InputType.SLIDER,
                        (m, gcs) -> windCapacity_MW(getSingle(gcs)),
                        (m, v, gcs) -> setWindCapacity_MW(getSingle(gcs), v),
                        (m, gcs) -> new double[] {0.1, m.avgc_data.largestWindTurbine_land_MW()}
                ),
                curtailmentCheckbox(WIND_CURTAILMENT, group),
                new InputDef(
                        WIND_CONTRACTED_MW,
                        "Gecontracteerd vermogen",
                        "Contracted capacity",
                        group,
                        0,
                        0,
                        0.1,
                        0,
                        "MW",
                        InputType.SLIDER,
                        (m, gcs) -> getSingle(gcs).v_liveConnectionMetaData.getContractedFeedinCapacity_kW() / 1000.0,
                        (m, v, gcs) -> setContractedFeedin_kW(getSingle(gcs), v * 1000.0),
                        (m, gcs) -> new double[] {0, windCapacity_MW(getSingle(gcs)) + SLIDER_FP_EPSILON}
                ).withShown((m, gcs) -> isCurtailed(getSingle(gcs)))
        );
    }

    private static List<InputDef> batteryInputs() {
        String group = CustomGcKind.BATTERY.toString();
        return List.of(
                new InputDef(
                        BATTERY_STORAGE_MWH,
                        "Opslagcapaciteit",
                        "Storage capacity",
                        group,
                        MIN_BATTERY_STORAGE_MWH,
                        MAX_BATTERY_STORAGE_MWH,
                        0.1,
                        MIN_BATTERY_STORAGE_MWH,
                        "MWh",
                        InputType.SLIDER,
                        (m, gcs) -> batteryStorage_MWh(getSingle(gcs)),
                        (m, v, gcs) -> setBatteryStorage_MWh(m, getSingle(gcs), v),
                        null
                ),
                new InputDef(
                        BATTERY_POWER_MW,
                        "Laadvermogen",
                        "Charging power",
                        group,
                        0,
                        0,
                        0.05,
                        0,
                        "MW",
                        InputType.SLIDER,
                        (m, gcs) -> batteryPower_MW(getSingle(gcs)),
                        (m, v, gcs) -> setBatteryPower_MW(getSingle(gcs), v),
                        (m, gcs) -> {
                            double ratio = m.avgc_data.avgRatioBatteryCapacity_v_Power();
                            return new double[] {
                                MIN_BATTERY_STORAGE_MWH / ratio / 2,
                                batteryStorage_MWh(getSingle(gcs)) / ratio + SLIDER_FP_EPSILON
                            };
                        }
                ),
                new InputDef(
                        BATTERY_ALGORITHM,
                        "Aansturing",
                        "Operating mode",
                        group,
                        0,
                        InputType.ENUM,
                        (m, gcs) -> batteryAlgorithmIndex(getSingle(gcs)),
                        (m, v, gcs) -> setBatteryAlgorithm(m, getSingle(gcs), (int) v),
                        BATTERY_ALGORITHM_OPTIONS
                )
        );
    }

    private static InputDef curtailmentCheckbox(String id, String group) {
        return new InputDef(
                id,
                "Curtailment opwek",
                "Generation curtailment",
                group,
                0,
                InputType.CHECKBOX,
                (m, gcs) -> isCurtailed(getSingle(gcs)) ? 1.0 : 0.0,
                (m, v, gcs) -> setCurtailment(m, getSingle(gcs), v != 0)
        );
    }

    /// Readers
    public static double pvCapacity_kW(GridConnection gc) {
        J_EAProduction pv = CustomGcService.productionAsset(gc, OL_EnergyAssetType.PHOTOVOLTAIC);
        return pv != null ? pv.getCapacityElectric_kW() : 0.0;
    }

    private static double solarCapacity_kWpha(GridConnection gc) {
        double area_ha = CustomGcService.solarfarmArea_ha(gc);
        return area_ha > 0 ? pvCapacity_kW(gc) / area_ha : 0.0;
    }

    private static double windCapacity_MW(GridConnection gc) {
        J_EAProduction turbine = CustomGcService.productionAsset(gc, OL_EnergyAssetType.WINDMILL);
        return (turbine != null ? turbine.getCapacityElectric_kW() : 0.0) / 1000.0;
    }

    private static double batteryStorage_MWh(GridConnection gc) {
        J_EAStorageElectric asset = gc.p_batteryAsset;
        return asset != null ? asset.getStorageCapacity_kWh() / 1000.0 : 0.0;
    }

    private static double batteryPower_MW(GridConnection gc) {
        J_EAStorageElectric asset = gc.p_batteryAsset;
        return asset != null ? asset.getCapacityElectric_kW() / 1000.0 : 0.0;
    }

    private static boolean isCurtailed(GridConnection gc) {
        return gc.f_isAssetManagementActive(I_CurtailManagement.class);
    }

    private static int pvOrientationIndex(EnergyModel energyModel, GridConnection gc) {
        J_EAProduction pv = CustomGcService.productionAsset(gc, OL_EnergyAssetType.PHOTOVOLTAIC);
        if (pv != null && pv.getProfilePointer() == energyModel.pp_PVProduction15DegEastWest_fr) {
            return 1;
        }
        return 0; // south, also when the profile matches neither
    }

    private static int batteryAlgorithmIndex(GridConnection gc) {
        I_BatteryManagement current = gc.f_getBatteryManagement();
        if (current instanceof J_BatteryManagementPeakShaving) {
            return 1;
        }
        if (current instanceof J_BatteryManagementPrice) {
            return 2;
        }
        return 0; // "Zelfverbruik", also for any other mode
    }

    /// Effects
    private static void setSolarCapacity_kWpha(GridConnection gc, double capacity_kWpha) {
        J_EAProduction pv = CustomGcService.productionAsset(gc, OL_EnergyAssetType.PHOTOVOLTAIC);
        if (pv == null) {
            return;
        }
        double installedCapacity_kW = capacity_kWpha * CustomGcService.solarfarmArea_ha(gc);
        double maxContractedCapacity_kW = Math.ceil(installedCapacity_kW / 10.0) * 10.0;
        pv.setCapacityElectric_kW(installedCapacity_kW, gc);
        gc.v_liveConnectionMetaData.setCapacities_kW(0, maxContractedCapacity_kW, maxContractedCapacity_kW);
    }

    private static void setWindCapacity_MW(GridConnection gc, double capacity_MW) {
        J_EAProduction turbine = CustomGcService.productionAsset(gc, OL_EnergyAssetType.WINDMILL);
        if (turbine == null) {
            return;
        }
        double capacity_kW = capacity_MW * 1000.0;
        turbine.setCapacityElectric_kW(capacity_kW, gc);
        gc.v_liveConnectionMetaData.setCapacities_kW(0, capacity_kW, capacity_kW);
    }

    private static void setContractedFeedin_kW(GridConnection gc, double contracted_kW) {
        double physicalCapacity_kW = gc.v_liveConnectionMetaData.getPhysicalCapacity_kW();
        gc.v_liveConnectionMetaData.setCapacities_kW(0, contracted_kW, physicalCapacity_kW);
    }

    private static void setCurtailment(EnergyModel energyModel, GridConnection gc, boolean on) {
        if (on) {
            gc.f_setExternalAssetManagement(new J_CurtailManagementContractCapacity(gc, energyModel.p_timeParameters));
        } else {
            gc.f_removeExternalAssetManagement(I_CurtailManagement.class);
        }
    }

    private static void setPvOrientation(EnergyModel energyModel, GridConnection gc, int index) {
        J_EAProduction pv = CustomGcService.productionAsset(gc, OL_EnergyAssetType.PHOTOVOLTAIC);
        if (pv == null || index < 0 || index >= PV_ORIENTATION_OPTIONS.size()) {
            return;
        }
        boolean south = index == 0;
        double installedCapacity_kW = pv.getCapacityElectric_kW();
        pv.removeEnergyAsset();
        new J_EAProduction(
                gc,
                OL_EnergyAssetType.PHOTOVOLTAIC,
                "Custom PV",
                OL_EnergyCarriers.ELECTRICITY,
                installedCapacity_kW,
                energyModel.p_timeParameters,
                south ? energyModel.pp_PVProduction35DegSouth_fr : energyModel.pp_PVProduction15DegEastWest_fr
        );
        gc.v_liveAssetsMetaData.PVOrientation = south ? OL_PVOrientation.SOUTH : OL_PVOrientation.EASTWEST;
    }

    private static void setBatteryStorage_MWh(EnergyModel energyModel, GridConnection gc, double storage_MWh) {
        J_EAStorageElectric asset = gc.p_batteryAsset;
        if (asset == null) {
            return;
        }
        double power_MW = storage_MWh / energyModel.avgc_data.avgRatioBatteryCapacity_v_Power();
        double power_kW = power_MW * 1000.0;
        asset.setStorageCapacity_kWh(storage_MWh * 1000.0, gc);
        asset.setCapacityElectric_kW(power_kW);
        gc.v_liveConnectionMetaData.setCapacities_kW(power_kW, power_kW, power_kW);
    }

    private static void setBatteryPower_MW(GridConnection gc, double power_MW) {
        J_EAStorageElectric asset = gc.p_batteryAsset;
        if (asset == null) {
            return;
        }
        double power_kW = power_MW * 1000.0;
        asset.setCapacityElectric_kW(power_kW);
        gc.v_liveConnectionMetaData.setCapacities_kW(power_kW, power_kW, power_kW);
    }

    private static void setBatteryAlgorithm(EnergyModel energyModel, GridConnection gc, int index) {
        if (index < 0 || index >= BATTERY_ALGORITHM_OPTIONS.size()) {
            return;
        }
        I_BatteryManagement algorithm =
                switch (index) {
                    case 1 -> {
                        J_BatteryManagementPeakShaving peakShaving =
                                new J_BatteryManagementPeakShaving(gc, energyModel.p_timeParameters);
                        peakShaving.setTarget(gc.p_parentNodeElectric);
                        yield peakShaving;
                    }
                    case 2 -> new J_BatteryManagementPrice(gc, energyModel.p_timeParameters);
                    default -> new J_BatteryManagementSelfConsumptionGridNode(gc, energyModel.p_timeParameters);
                };
        gc.f_setBatteryManagement(algorithm);
    }
}
