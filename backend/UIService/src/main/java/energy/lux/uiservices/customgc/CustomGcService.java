package energy.lux.uiservices.customgc;

import energy.lux.uiservices.inputs.GridConnectionFilters;
import energy.lux.dto.CustomGcControl;
import energy.lux.dto.CustomGcEntry;
import energy.lux.dto.CustomGcSettings;
import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.energyassets.J_EA;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.energyassets.J_EAStorageElectric;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.GCEnergyProduction;
import energy.lux.engine.gridconnections.GCGridBattery;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.I_BatteryManagement;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementPeakShaving;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementPrice;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementSelfConsumptionGridNode;
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.I_CurtailManagement;
import energy.lux.engine.managementclasses.assetmanagements.curtailmanagements.J_CurtailManagementContractCapacity;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.engine.optionlists.OL_PVOrientation;
import energy.lux.engine.utils.GISUtil;
import energy.lux.loader.GISBuilder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CustomGcService {

    private static final String OWNER_SOLARFARM = "Slider solarfarm owner";
    private static final String OWNER_WINDFARM = "Slider windfarm owner";
    private static final String OWNER_BATTERY = "Slider battery owner";

    private static final double WINDFARM_AREA_M2 = 1000;
    private static final double BATTERY_AREA_M2 = 400;
    private static final double DEFAULT_CAPACITY_KW = 1000;
    public static final int MIN_POLYGON_VERTICES = 3;

    private static final double MIN_BATTERY_STORAGE_MWH = 0.2;
    private static final double MAX_BATTERY_STORAGE_MWH = 20;
    private static final double SLIDER_FP_EPSILON = 1E-10;

    private static final List<String> PV_ORIENTATION_OPTIONS = List.of("Zuid (15°)", "Oost/West (35°)");
    private static final List<String> BATTERY_ALGORITHM_OPTIONS =
            List.of("Zelfverbruik", "Peak shaving", "Prijssturing");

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

    private final Map<String, Integer> highestNumberIssued = new LinkedHashMap<>();

    private static final String SOLARFARM_ID_PREFIX = "Custom_Solarfarm_";
    private static final String WINDFARM_ID_PREFIX = "Custom_Windfarm_";
    private static final String BATTERY_ID_PREFIX = "Custom_Grid_Battery_";

    public List<GCEnergyProduction> getCustomSolarfarms(EnergyModel energyModel) {
        return withIdPrefix(GridConnectionFilters.getEnergyProductionSites(energyModel.f_getAllGridConnections()), SOLARFARM_ID_PREFIX);
    }

    public List<GCEnergyProduction> getCustomWindfarms(EnergyModel energyModel) {
        return withIdPrefix(GridConnectionFilters.getEnergyProductionSites(energyModel.f_getAllGridConnections()), WINDFARM_ID_PREFIX);
    }

    public List<GCGridBattery> getCustomBatteries(EnergyModel energyModel) {
        return withIdPrefix(GridConnectionFilters.getGridBatteries(energyModel.f_getAllGridConnections()), BATTERY_ID_PREFIX);
    }

    public CustomGcKind kindOf(EnergyModel energyModel, String gcId) {
        if (gcId == null) return null;
        if (contains(getCustomSolarfarms(energyModel), gcId)) return CustomGcKind.SOLARFARM;
        if (contains(getCustomWindfarms(energyModel), gcId)) return CustomGcKind.WINDFARM;
        if (contains(getCustomBatteries(energyModel), gcId)) return CustomGcKind.BATTERY;
        return null;
    }

    public boolean isEmpty(EnergyModel energyModel) {
        return getCustomSolarfarms(energyModel).isEmpty() && getCustomWindfarms(energyModel).isEmpty() && getCustomBatteries(energyModel).isEmpty();
    }

    public List<CustomGcEntry> list(EnergyModel energyModel) {
        List<CustomGcEntry> out = new ArrayList<>();
        for (GCEnergyProduction solarFarm : getCustomSolarfarms(energyModel)) out.add(entry(solarFarm, CustomGcKind.SOLARFARM));
        for (GCEnergyProduction windFarm : getCustomWindfarms(energyModel)) out.add(entry(windFarm, CustomGcKind.WINDFARM));
        for (GCGridBattery battery : getCustomBatteries(energyModel)) out.add(entry(battery, CustomGcKind.BATTERY));
        return out;
    }

    public GridConnection addCustomSolarfarm(EnergyModel energyModel, double[] ring, String gridNodeId) {
        GridNode gn = requireGridNode(energyModel, gridNodeId);
        requireRing(ring);

        int solarfarmNumber = nextNumber(getCustomSolarfarms(energyModel), SOLARFARM_ID_PREFIX);
        String id = SOLARFARM_ID_PREFIX + solarfarmNumber;

        GridConnection solarpark = energyModel.createGridConnectionDuringRuntime(
                GCEnergyProduction.class, id, OWNER_SOLARFARM, gn.p_gridNodeID, null);

        GIS_Object area = createAndLinkGisObject(energyModel, solarpark, id, OL_GISObjectType.SOLARFARM, ring,
                "Zonnepark " + solarfarmNumber);

        double area_ha = GISUtil.polygonArea_m2(ring) / 10000.0;
        double installedCapacity_kW = area_ha * energyModel.avgc_data.avgSolarFieldPower_kWppha();
        double maxContractedCapacity_kW = Math.ceil(installedCapacity_kW / 10.0) * 10.0;

        solarpark.v_liveConnectionMetaData.setCapacities_kW(0.0, maxContractedCapacity_kW, maxContractedCapacity_kW);
        solarpark.v_liveConnectionMetaData.setCapacitiesKnown(true, true, true);
        solarpark.v_liveAssetsMetaData.PVOrientation = OL_PVOrientation.SOUTH;

        new J_EAProduction(solarpark, OL_EnergyAssetType.PHOTOVOLTAIC, "Custom PV", OL_EnergyCarriers.ELECTRICITY,
                installedCapacity_kW, energyModel.p_timeParameters, energyModel.pp_PVProduction35DegSouth_fr);

        placeOnMap(solarpark, area);
        return solarpark;
    }

    public GridConnection addCustomWindfarm(EnergyModel energyModel, double lat, double lon, String gridNodeId) {
        GridNode gn = requireGridNode(energyModel, gridNodeId);

        int windfarmNumber = nextNumber(getCustomWindfarms(energyModel), WINDFARM_ID_PREFIX);
        String id = WINDFARM_ID_PREFIX + windfarmNumber;

        GridConnection windpark = energyModel.createGridConnectionDuringRuntime(
                GCEnergyProduction.class, id, OWNER_WINDFARM, gn.p_gridNodeID, null);

        windpark.v_liveConnectionMetaData.setCapacities_kW(0.0, DEFAULT_CAPACITY_KW, DEFAULT_CAPACITY_KW);
        windpark.v_liveConnectionMetaData.setCapacitiesKnown(true, true, true);

        new J_EAProduction(windpark, OL_EnergyAssetType.WINDMILL, "Custom Windpark", OL_EnergyCarriers.ELECTRICITY,
                DEFAULT_CAPACITY_KW, energyModel.p_timeParameters, energyModel.pp_windProduction_fr);

        GIS_Object area = createAndLinkGisObject(energyModel, windpark, id, OL_GISObjectType.WINDFARM,
                GISUtil.calculateCircleCoordinates(lat, lon, WINDFARM_AREA_M2), "Windpark " + windfarmNumber);

        placeOnMap(windpark, area);
        return windpark;
    }

    public GridConnection addCustomBattery(EnergyModel energyModel, double lat, double lon, String gridNodeId) {
        GridNode gn = requireGridNode(energyModel, gridNodeId);

        int batteryNumber = nextNumber(getCustomBatteries(energyModel), BATTERY_ID_PREFIX);
        String id = BATTERY_ID_PREFIX + batteryNumber;

        GridConnection battery = energyModel.createGridConnectionDuringRuntime(
                GCGridBattery.class, id, OWNER_BATTERY, gn.p_gridNodeID, null);

        double storageCapacity_kWh = energyModel.avgc_data.avgRatioBatteryCapacity_v_Power() * DEFAULT_CAPACITY_KW;
        battery.v_liveConnectionMetaData.setCapacities_kW(
                DEFAULT_CAPACITY_KW, DEFAULT_CAPACITY_KW, DEFAULT_CAPACITY_KW);
        battery.v_liveConnectionMetaData.setCapacitiesKnown(true, true, true);

        new J_EAStorageElectric(battery, DEFAULT_CAPACITY_KW, storageCapacity_kWh, 0.5, energyModel.p_timeParameters);
        battery.f_setBatteryManagement(new J_BatteryManagementSelfConsumptionGridNode(battery, energyModel.p_timeParameters));

        GIS_Object area = createAndLinkGisObject(energyModel, battery, id, OL_GISObjectType.BATTERY,
                GISUtil.calculateSquareCoordinates(lat, lon, BATTERY_AREA_M2), "Buurtbatterij " + batteryNumber);

        placeOnMap(battery, area);
        return battery;
    }

    public boolean remove(EnergyModel energyModel, String gcId) {
        GridConnection gc = find(energyModel, gcId);
        if (gc == null) return false;

        gc.f_setActive(false, energyModel.p_timeParameters, energyModel.p_timeVariables);

        for (J_EA ea : new ArrayList<>(gc.c_energyAssets)) {
            ea.removeEnergyAsset();
        }

        for (GIS_Object obj : new ArrayList<>(gc.c_connectedGISObjects)) {
            obj.c_containedGridConnections.remove(gc);
            energyModel.remove_pop_GIS_Objects(obj);
        }
        gc.c_connectedGISObjects.clear();

        energyModel.c_pausedGridConnections.remove(gc);
        energyModel.c_gridConnections.remove(gc);
        if (gc instanceof GCEnergyProduction production) {
            energyModel.remove_EnergyProductionSites(production);
        } else if (gc instanceof GCGridBattery gridBattery) {
            energyModel.remove_GridBatteries(gridBattery);
        }
        return true;
    }

    public void removeAll(EnergyModel energyModel) {
        for (CustomGcEntry entry : list(energyModel)) {
            remove(energyModel, entry.getId());
        }
    }

    public CustomGcSettings settings(EnergyModel energyModel, String gcId) {
        CustomGcKind kind = kindOf(energyModel, gcId);
        if (kind == null) return null;
        GridConnection gridConnection = find(energyModel, gcId);

        Map<String, Double> readouts = new LinkedHashMap<>();
        List<CustomGcControl> controls = new ArrayList<>();

        switch (kind) {
            case SOLARFARM -> {
                J_EAProduction pv = productionAsset(gridConnection, OL_EnergyAssetType.PHOTOVOLTAIC);
                double capacity_kW = pv != null ? pv.getCapacityElectric_kW() : 0.0;
                double area_ha = solarfarmArea_ha(gridConnection);
                double capacity_kWpha = area_ha > 0 ? capacity_kW / area_ha : 0.0;
                double avg_kWppha = energyModel.avgc_data.avgSolarFieldPower_kWppha();

                readouts.put("area_ha", area_ha);
                readouts.put("installedCapacity_kW", capacity_kW);

                controls.add(slider(SOLAR_CAPACITY_KWPHA, "Vermogen per hectare", "kW/ha",
                        (int) (0.8 * avg_kWppha), (int) (1.2 * avg_kWppha), 10, capacity_kWpha));
                controls.add(enumControl(SOLAR_ORIENTATION, "Oriëntatie", PV_ORIENTATION_OPTIONS,
                        pvOrientationIndex(energyModel, pv)));
                controls.add(checkbox(SOLAR_CURTAILMENT, "Curtailment opwek",
                        gridConnection.f_isAssetManagementActive(I_CurtailManagement.class)));
                controls.add(slider(SOLAR_CONTRACTED_KW, "Gecontracteerd vermogen", "kW",
                        0, Math.ceil(capacity_kW / 10.0) * 10.0, 10,
                        gridConnection.v_liveConnectionMetaData.getContractedFeedinCapacity_kW()));
            }
            case WINDFARM -> {
                J_EAProduction turbine = productionAsset(gridConnection, OL_EnergyAssetType.WINDMILL);
                double capacity_MW = (turbine != null ? turbine.getCapacityElectric_kW() : 0.0) / 1000.0;

                controls.add(slider(WIND_CAPACITY_MW, "Geïnstalleerd vermogen", "MW",
                        0.1, energyModel.avgc_data.largestWindTurbine_land_MW(), 0.1, capacity_MW));
                controls.add(checkbox(WIND_CURTAILMENT, "Curtailment opwek",
                        gridConnection.f_isAssetManagementActive(I_CurtailManagement.class)));
                controls.add(slider(WIND_CONTRACTED_MW, "Gecontracteerd vermogen", "MW",
                        0, capacity_MW + SLIDER_FP_EPSILON, 0.1,
                        gridConnection.v_liveConnectionMetaData.getContractedFeedinCapacity_kW() / 1000.0));
            }
            case BATTERY -> {
                J_EAStorageElectric asset = gridConnection.p_batteryAsset;
                double storage_MWh = asset != null ? asset.getStorageCapacity_kWh() / 1000.0 : 0.0;
                double power_MW = asset != null ? asset.getCapacityElectric_kW() / 1000.0 : 0.0;
                double ratio = energyModel.avgc_data.avgRatioBatteryCapacity_v_Power();
                double minPower_MW = MIN_BATTERY_STORAGE_MWH / ratio / 2;

                controls.add(slider(BATTERY_STORAGE_MWH, "Opslagcapaciteit", "MWh",
                        MIN_BATTERY_STORAGE_MWH, MAX_BATTERY_STORAGE_MWH, 0.1, storage_MWh));
                controls.add(slider(BATTERY_POWER_MW, "Laadvermogen", "MW",
                        minPower_MW, storage_MWh / ratio + SLIDER_FP_EPSILON, 0.05, power_MW));
                controls.add(enumControl(BATTERY_ALGORITHM, "Aansturing", BATTERY_ALGORITHM_OPTIONS,
                        batteryAlgorithmIndex(gridConnection)));
            }
        }

        return new CustomGcSettings(
                gridConnection.p_gridConnectionID,
                kind.toString(),
                annotationOf(gridConnection),
                gridConnection.p_parentNodeElectricID,
                readouts,
                controls
        );
    }

    public List<String> apply(EnergyModel energyModel, String gcId, Map<String, Double> values) {
        CustomGcKind kind = kindOf(energyModel, gcId);
        List<String> applied = new ArrayList<>();
        if (kind == null || values == null || values.isEmpty()) return applied;
        GridConnection gc = find(energyModel, gcId);

        for (Map.Entry<String, Double> e : values.entrySet()) {
            String id = e.getKey();
            double v = e.getValue();
            boolean ok = switch (id) {
                case SOLAR_CAPACITY_KWPHA -> kind == CustomGcKind.SOLARFARM && setSolarCapacity_kWpha(energyModel, gc, v);
                case SOLAR_CONTRACTED_KW -> kind == CustomGcKind.SOLARFARM && setContractedFeedin_kW(gc, v);
                case SOLAR_CURTAILMENT -> kind == CustomGcKind.SOLARFARM && setCurtailment(energyModel, gc, v != 0);
                case SOLAR_ORIENTATION -> kind == CustomGcKind.SOLARFARM && setPvOrientation(energyModel, gc, (int) v);
                case WIND_CAPACITY_MW -> kind == CustomGcKind.WINDFARM && setWindCapacity_MW(gc, v);
                case WIND_CONTRACTED_MW -> kind == CustomGcKind.WINDFARM && setContractedFeedin_kW(gc, v * 1000.0);
                case WIND_CURTAILMENT -> kind == CustomGcKind.WINDFARM && setCurtailment(energyModel, gc, v != 0);
                case BATTERY_STORAGE_MWH -> kind == CustomGcKind.BATTERY && setBatteryStorage_MWh(energyModel, gc, v);
                case BATTERY_POWER_MW -> kind == CustomGcKind.BATTERY && setBatteryPower_MW(gc, v);
                case BATTERY_ALGORITHM -> kind == CustomGcKind.BATTERY && setBatteryAlgorithm(energyModel, gc, (int) v);
                default -> false;
            };
            if (ok) applied.add(id);
        }
        return applied;
    }

    private boolean setSolarCapacity_kWpha(EnergyModel energyModel, GridConnection gc, double capacity_kWpha) {
        J_EAProduction pv = productionAsset(gc, OL_EnergyAssetType.PHOTOVOLTAIC);
        if (pv == null) return false;
        double installedCapacity_kW = capacity_kWpha * solarfarmArea_ha(gc);
        double maxContractedCapacity_kW = Math.ceil(installedCapacity_kW / 10.0) * 10.0;
        pv.setCapacityElectric_kW(installedCapacity_kW, gc);
        gc.v_liveConnectionMetaData.setCapacities_kW(0, maxContractedCapacity_kW, maxContractedCapacity_kW);
        return true;
    }

    private boolean setWindCapacity_MW(GridConnection gc, double capacity_MW) {
        J_EAProduction turbine = productionAsset(gc, OL_EnergyAssetType.WINDMILL);
        if (turbine == null) return false;
        double capacity_kW = capacity_MW * 1000.0;
        turbine.setCapacityElectric_kW(capacity_kW, gc);
        gc.v_liveConnectionMetaData.setCapacities_kW(0, capacity_kW, capacity_kW);
        return true;
    }

    private boolean setContractedFeedin_kW(GridConnection gc, double contracted_kW) {
        double physicalCapacity_kW = gc.v_liveConnectionMetaData.getPhysicalCapacity_kW();
        gc.v_liveConnectionMetaData.setCapacities_kW(0, contracted_kW, physicalCapacity_kW);
        return true;
    }

    private boolean setCurtailment(EnergyModel energyModel, GridConnection gc, boolean on) {
        if (on) {
            gc.f_setExternalAssetManagement(new J_CurtailManagementContractCapacity(gc, energyModel.p_timeParameters));
        } else {
            gc.f_removeExternalAssetManagement(I_CurtailManagement.class);
        }
        return true;
    }

    private boolean setPvOrientation(EnergyModel energyModel, GridConnection gc, int index) {
        if (index < 0 || index >= PV_ORIENTATION_OPTIONS.size()) return false;
        J_EAProduction pv = productionAsset(gc, OL_EnergyAssetType.PHOTOVOLTAIC);
        if (pv == null) return false;
        boolean south = index == 0;
        double installedCapacity_kW = pv.getCapacityElectric_kW();
        pv.removeEnergyAsset();
        new J_EAProduction(gc, OL_EnergyAssetType.PHOTOVOLTAIC, "Custom PV", OL_EnergyCarriers.ELECTRICITY,
                installedCapacity_kW, energyModel.p_timeParameters,
                south ? energyModel.pp_PVProduction35DegSouth_fr : energyModel.pp_PVProduction15DegEastWest_fr);
        gc.v_liveAssetsMetaData.PVOrientation = south ? OL_PVOrientation.SOUTH : OL_PVOrientation.EASTWEST;
        return true;
    }

    private boolean setBatteryStorage_MWh(EnergyModel energyModel, GridConnection gc, double storage_MWh) {
        J_EAStorageElectric asset = gc.p_batteryAsset;
        if (asset == null) return false;
        double power_MW = storage_MWh / energyModel.avgc_data.avgRatioBatteryCapacity_v_Power();
        double power_kW = power_MW * 1000.0;
        asset.setStorageCapacity_kWh(storage_MWh * 1000.0, gc);
        asset.setCapacityElectric_kW(power_kW);
        gc.v_liveConnectionMetaData.setCapacities_kW(power_kW, power_kW, power_kW);
        return true;
    }

    private boolean setBatteryPower_MW(GridConnection gc, double power_MW) {
        J_EAStorageElectric asset = gc.p_batteryAsset;
        if (asset == null) return false;
        double power_kW = power_MW * 1000.0;
        asset.setCapacityElectric_kW(power_kW);
        gc.v_liveConnectionMetaData.setCapacities_kW(power_kW, power_kW, power_kW);
        return true;
    }

    private boolean setBatteryAlgorithm(EnergyModel energyModel, GridConnection gc, int index) {
        if (index < 0 || index >= BATTERY_ALGORITHM_OPTIONS.size()) return false;
        I_BatteryManagement algorithm = switch (index) {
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
        return true;
    }

    private GIS_Object createAndLinkGisObject(EnergyModel energyModel, GridConnection gc, String id,
                                              OL_GISObjectType gisType, double[] ring, String annotation) {
        GIS_Object area = energyModel.add_pop_GIS_Objects();
        area.energyModel = energyModel;
        area.p_id = id;
        area.p_GISObjectType = gisType;
        area.p_annotation = annotation;
        area.p_latitude = ring[0];
        area.p_longitude = ring[1];
        area.setLatLon(area.p_latitude, area.p_longitude);
        area.p_GISRegion_coords = toWkt(ring);

        area.c_containedGridConnections.add(gc);
        gc.c_connectedGISObjects.add(area);
        return area;
    }

    private static void placeOnMap(GridConnection gc, GIS_Object area) {
        gc.p_latitude = area.p_latitude;
        gc.p_longitude = area.p_longitude;
        gc.setLatLon(gc.p_latitude, gc.p_longitude);
    }

    private static String toWkt(double[] ring) {
        StringBuilder wkt = new StringBuilder("POLYGON ((");
        for (int i = 0; i < ring.length; i += 2) {
            if (i > 0) wkt.append(',');
            wkt.append(ring[i + 1]).append(',').append(ring[i]);
        }
        return wkt.append("))").toString();
    }

    private static double solarfarmArea_ha(GridConnection gc) {
        if (gc.c_connectedGISObjects.isEmpty()) return 0.0;
        GIS_Object area = gc.c_connectedGISObjects.get(0);
        double[] ring = GISBuilder.f_createGISObjectTokens(area.p_GISRegion_coords, area.p_GISObjectType);
        return GISUtil.polygonArea_m2(ring) / 10000.0;
    }

    private static J_EAProduction productionAsset(GridConnection gc, OL_EnergyAssetType type) {
        for (J_EAProduction ea : gc.c_productionAssets) {
            if (ea.getEAType() == type) return ea;
        }
        return null;
    }

    private static int pvOrientationIndex(EnergyModel energyModel, J_EAProduction pv) {
        if (pv != null && pv.getProfilePointer() == energyModel.pp_PVProduction15DegEastWest_fr) return 1;
        return 0; // the source's own default when the profile matches neither
    }

    private static int batteryAlgorithmIndex(GridConnection gc) {
        I_BatteryManagement current = gc.f_getBatteryManagement();
        if (current instanceof J_BatteryManagementPeakShaving) return 1;
        if (current instanceof J_BatteryManagementPrice) return 2;
        return 0; // "Zelfverbruik" — the source's Default fallback
    }

    private static String annotationOf(GridConnection gc) {
        if (gc.c_connectedGISObjects.isEmpty()) return gc.p_gridConnectionID;
        String annotation = gc.c_connectedGISObjects.get(0).p_annotation;
        return annotation != null ? annotation : gc.p_gridConnectionID;
    }

    private GridConnection find(EnergyModel energyModel, String gcId) {
        for (GCEnergyProduction gc : getCustomSolarfarms(energyModel)) if (gc.p_gridConnectionID.equals(gcId)) return gc;
        for (GCEnergyProduction gc : getCustomWindfarms(energyModel)) if (gc.p_gridConnectionID.equals(gcId)) return gc;
        for (GCGridBattery gc : getCustomBatteries(energyModel)) if (gc.p_gridConnectionID.equals(gcId)) return gc;
        return null;
    }

    private static <T extends GridConnection> List<T> withIdPrefix(List<T> gridConnections, String idPrefix) {
        List<T> out = new ArrayList<>();
        for (T gc : gridConnections) {
            if (gc.p_gridConnectionID != null && gc.p_gridConnectionID.startsWith(idPrefix)) {
                out.add(gc);
            }
        }
        return out;
    }

    private int nextNumber(List<? extends GridConnection> gridConnections, String idPrefix) {
        int highest = highestNumberIssued.getOrDefault(idPrefix, 0);
        for (GridConnection gc : gridConnections) {
            try {
                highest = Math.max(highest, Integer.parseInt(gc.p_gridConnectionID.substring(idPrefix.length())));
            } catch (NumberFormatException ignored) {
            }
        }
        highestNumberIssued.put(idPrefix, highest + 1);
        return highest + 1;
    }

    private static boolean contains(List<? extends GridConnection> list, String gcId) {
        for (GridConnection gc : list) if (gcId.equals(gc.p_gridConnectionID)) return true;
        return false;
    }

    private static CustomGcEntry entry(GridConnection gridConnection, CustomGcKind kind) {
        return new CustomGcEntry(gridConnection.p_gridConnectionID, kind.toString(), annotationOf(gridConnection));
    }

    private static GridNode requireGridNode(EnergyModel energyModel, String gridNodeId) {
        for (GridNode gn : energyModel.pop_gridNodes) {
            if (gn.p_gridNodeID != null && gn.p_gridNodeID.equals(gridNodeId)) return gn;
        }
        throw new IllegalArgumentException("unknown gridNode: " + gridNodeId);
    }

    private static void requireRing(double[] ring) {
        if (ring == null || ring.length < MIN_POLYGON_VERTICES * 2 || ring.length % 2 != 0) {
            throw new IllegalArgumentException(
                    "a custom solar park needs at least " + MIN_POLYGON_VERTICES + " corners");
        }
        List<GISUtil.GISPoint> vertices = new ArrayList<>(ring.length / 2);
        for (int i = 0; i < ring.length; i += 2) {
            vertices.add(new GISUtil.GISPoint(ring[i], ring[i + 1], 0));
        }
        if (GISUtil.arePolygonEdgesSelfIntersecting(vertices)) {
            throw new IllegalArgumentException("the drawn lines may not cross each other");
        }
    }

    private static CustomGcControl slider(
            String identifier,
            String label,
            String unit,
            double min,
            double max,
            double step,
            double value
    ) {
        return new CustomGcControl(
                identifier,
                label,
                "SLIDER",
                unit,
                min,
                max,
                step,
                Double.isFinite(value) ? value : min,
                List.of()
        );
    }

    private static CustomGcControl checkbox(
            String identifier,
            String label,
            boolean value
    ) {
        return new CustomGcControl(
                identifier,
                label,
                "CHECKBOX",
                "",
                0.0,
                1.0,
                1.0,
                value ? 1.0 : 0.0,
                List.of()
        );
    }

    private static CustomGcControl enumControl(String identifier, String label, List<String> options, int index) {
        return new CustomGcControl(
                identifier,
                label,
                "ENUM",
                "",
                0.0,
                options.size() - 1.0,
                1.0,
                (double) index,
                options
        );
    }
}
