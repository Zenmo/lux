package energy.lux.uiservices.engineinterfaces.electricity.collective;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.energyassets.J_EA;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.energyassets.J_EAStorageElectric;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.GCEnergyProduction;
import energy.lux.engine.gridconnections.GCGridBattery;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.managementclasses.assetmanagements.batterymanagements.J_BatteryManagementSelfConsumptionGridNode;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_EnergyCarriers;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.engine.optionlists.OL_PVOrientation;
import energy.lux.engine.utils.GISUtil;
import energy.lux.loader.GISBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * The solar parks, wind parks and batteries a user draws on the map, each as a whole: making one, finding it
 * on the model and removing it. The settings of a drawn asset are the control classes in the folders next to
 * this one.
 */
public final class CustomGcService {

    private static final String OWNER_SOLARFARM = "Slider solarfarm owner";
    private static final String OWNER_WINDFARM = "Slider windfarm owner";
    private static final String OWNER_BATTERY = "Slider battery owner";

    private static final double WINDFARM_AREA_M2 = 1000;
    private static final double BATTERY_AREA_M2 = 400;
    private static final double DEFAULT_CAPACITY_KW = 1000;
    public static final int MIN_POLYGON_VERTICES = 3;
    public static final String TOO_FEW_CORNERS = "TOO_FEW_CORNERS";
    public static final String LINES_CROSS = "LINES_CROSS";
    /** Added to a slider's maximum so a rounding difference cannot keep the slider from reaching it. */
    public static final double SLIDER_FP_EPSILON = 1E-10;

    private static final String SOLARFARM_ID_PREFIX = "Custom_Solarfarm_";
    private static final String WINDFARM_ID_PREFIX = "Custom_Windfarm_";
    private static final String BATTERY_ID_PREFIX = "Custom_Grid_Battery_";

    /** The kind of a drawn asset: the type of its shape on the map. Null for a connection the user did not draw. */
    public static OL_GISObjectType kindOf(GridConnection gc) {
        String id = gc.p_gridConnectionID;
        boolean drawn = id != null
                && (id.startsWith(SOLARFARM_ID_PREFIX) || id.startsWith(WINDFARM_ID_PREFIX) || id.startsWith(BATTERY_ID_PREFIX));
        if (!drawn || gc.c_connectedGISObjects.isEmpty()) return null;
        return gc.c_connectedGISObjects.get(0).p_GISObjectType;
    }

    public static List<GridConnection> list(EnergyModel energyModel) {
        List<GridConnection> out = new ArrayList<>();
        for (GridConnection gc : energyModel.f_getAllGridConnections()) {
            if (kindOf(gc) != null) out.add(gc);
        }
        return out;
    }

    public static GridConnection find(EnergyModel energyModel, String gcId) {
        for (GridConnection gc : list(energyModel)) {
            if (gc.p_gridConnectionID.equals(gcId)) return gc;
        }
        return null;
    }

    public static GridConnection addCustomSolarfarm(EnergyModel energyModel, double[] ring, String gridNodeId) {
        GridNode gn = requireGridNode(energyModel, gridNodeId);
        requireRing(ring);

        int solarfarmNumber = nextNumber(energyModel, SOLARFARM_ID_PREFIX);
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

    public static GridConnection addCustomWindfarm(EnergyModel energyModel, double lat, double lon, String gridNodeId) {
        GridNode gn = requireGridNode(energyModel, gridNodeId);

        int windfarmNumber = nextNumber(energyModel, WINDFARM_ID_PREFIX);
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

    public static GridConnection addCustomBattery(EnergyModel energyModel, double lat, double lon, String gridNodeId) {
        GridNode gn = requireGridNode(energyModel, gridNodeId);

        int batteryNumber = nextNumber(energyModel, BATTERY_ID_PREFIX);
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
                GISUtil.calculateSquareCoordinates(lat, lon, BATTERY_AREA_M2), "Batterij " + batteryNumber);

        placeOnMap(battery, area);
        return battery;
    }

    public static boolean remove(EnergyModel energyModel, String gcId) {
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

    public static void removeAll(EnergyModel energyModel) {
        for (GridConnection gc : list(energyModel)) {
            remove(energyModel, gc.p_gridConnectionID);
        }
    }

    private static GIS_Object createAndLinkGisObject(EnergyModel energyModel, GridConnection gc, String id,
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

    public static double solarfarmArea_ha(GridConnection gc) {
        if (gc.c_connectedGISObjects.isEmpty()) return 0.0;
        GIS_Object area = gc.c_connectedGISObjects.get(0);
        double[] ring = GISBuilder.f_createGISObjectTokens(area.p_GISRegion_coords, area.p_GISObjectType);
        return GISUtil.polygonArea_m2(ring) / 10000.0;
    }

    public static J_EAProduction productionAsset(GridConnection gc, OL_EnergyAssetType type) {
        for (J_EAProduction ea : gc.c_productionAssets) {
            if (ea.getEAType() == type) return ea;
        }
        return null;
    }

    public static String annotationOf(GridConnection gc) {
        if (gc.c_connectedGISObjects.isEmpty()) return gc.p_gridConnectionID;
        String annotation = gc.c_connectedGISObjects.get(0).p_annotation;
        return annotation != null ? annotation : gc.p_gridConnectionID;
    }

    private static int nextNumber(EnergyModel energyModel, String idPrefix) {
        int highest = 0;
        for (GridConnection gc : list(energyModel)) {
            if (!gc.p_gridConnectionID.startsWith(idPrefix)) continue;
            try {
                highest = Math.max(highest, Integer.parseInt(gc.p_gridConnectionID.substring(idPrefix.length())));
            } catch (NumberFormatException ignored) {
            }
        }
        return highest + 1;
    }

    private static GridNode requireGridNode(EnergyModel energyModel, String gridNodeId) {
        for (GridNode gn : energyModel.pop_gridNodes) {
            if (gn.p_gridNodeID != null && gn.p_gridNodeID.equals(gridNodeId)) return gn;
        }
        throw new IllegalArgumentException("unknown gridNode: " + gridNodeId);
    }

    public static String shapeProblem(double[] ring) {
        if (ring == null || ring.length < MIN_POLYGON_VERTICES * 2 || ring.length % 2 != 0) {
            return TOO_FEW_CORNERS;
        }
        List<GISUtil.GISPoint> vertices = new ArrayList<>(ring.length / 2);
        for (int i = 0; i < ring.length; i += 2) {
            vertices.add(new GISUtil.GISPoint(ring[i], ring[i + 1], 0));
        }
        return GISUtil.arePolygonEdgesSelfIntersecting(vertices) ? LINES_CROSS : null;
    }

    private static void requireRing(double[] ring) {
        String problem = shapeProblem(ring);
        if (TOO_FEW_CORNERS.equals(problem)) {
            throw new IllegalArgumentException(
                    "a custom solar park needs at least " + MIN_POLYGON_VERTICES + " corners");
        }
        if (LINES_CROSS.equals(problem)) {
            throw new IllegalArgumentException("the drawn lines may not cross each other");
        }
    }
}
