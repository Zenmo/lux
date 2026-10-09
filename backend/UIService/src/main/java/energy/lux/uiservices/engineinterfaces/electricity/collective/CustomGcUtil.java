package energy.lux.uiservices.engineinterfaces.electricity.collective;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.energyassets.J_EA;
import energy.lux.engine.energyassets.J_EAProduction;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.GCEnergyProduction;
import energy.lux.engine.gridconnections.GCGridBattery;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.engine.utils.GISUtil;
import energy.lux.loader.GISBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * What the classes of the solar parks, wind parks and batteries a user draws on the map share: finding a drawn
 * asset on the model, the steps every new one goes through, and removing one. How each kind is made, and its
 * settings, are in the folder of that kind next to this class.
 */
public final class CustomGcUtil {

    /** Added to a slider's maximum so a rounding difference cannot keep the slider from reaching it. */
    public static final double SLIDER_FP_EPSILON = 1E-10;

    public static final String SOLARFARM_ID_PREFIX = "Custom_Solarfarm_";
    public static final String WINDFARM_ID_PREFIX = "Custom_Windfarm_";
    public static final String BATTERY_ID_PREFIX = "Custom_Grid_Battery_";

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

    /// The steps every new drawn asset goes through
    public static GridNode requireGridNode(EnergyModel energyModel, String gridNodeId) {
        for (GridNode gn : energyModel.pop_gridNodes) {
            if (gn.p_gridNodeID != null && gn.p_gridNodeID.equals(gridNodeId)) return gn;
        }
        throw new IllegalArgumentException("unknown gridNode: " + gridNodeId);
    }

    public static int nextNumber(EnergyModel energyModel, String idPrefix) {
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

    public static GIS_Object createAndLinkGisObject(EnergyModel energyModel, GridConnection gc, String id,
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

    public static void placeOnMap(GridConnection gc, GIS_Object area) {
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

    /// Look-ups the settings share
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
}
