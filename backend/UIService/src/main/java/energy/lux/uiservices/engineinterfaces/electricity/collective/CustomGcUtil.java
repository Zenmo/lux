package energy.lux.uiservices.engineinterfaces.electricity.collective;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.GridNode;
import energy.lux.engine.energyassets.EAProduction;
import energy.lux.engine.gis.GISObject;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.optionlists.OL_EnergyAssetType;
import energy.lux.engine.optionlists.OL_GISObjectType;
import energy.lux.engine.utils.GISUtil;
import energy.lux.loader.GISBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * What the classes of the solar parks, wind parks and batteries a user draws on the map share: finding a drawn
 * asset on the model and the steps every new one goes through. How each kind is made, and its settings, are in
 * the folder of that kind next to this class; the buttons that remove them are next to this class.
 */
public final class CustomGcUtil {

    /** Added to a slider's maximum so a rounding difference cannot keep the slider from reaching it. */
    public static final double SLIDER_FP_EPSILON = 1E-10;

    public static final String SOLARFARM_ID_PREFIX = "Custom_Solarfarm_";
    public static final String WINDFARM_ID_PREFIX = "Custom_Windfarm_";
    public static final String BATTERY_ID_PREFIX = "Custom_Grid_Battery_";

    /** The kind of a drawn asset: the type of its shape on the map. Null for a connection the user did not draw. */
    public static OL_GISObjectType kindOf(GridConnection gc) {
        String id = gc.gridConnectionID;
        boolean drawn = id != null
                && (id.startsWith(SOLARFARM_ID_PREFIX) || id.startsWith(WINDFARM_ID_PREFIX) || id.startsWith(BATTERY_ID_PREFIX));
        if (!drawn || gc.connectedGISObjects.isEmpty()) return null;
        return gc.connectedGISObjects.get(0).gisObjectType;
    }

    public static List<GridConnection> list(EnergyModel energyModel) {
        List<GridConnection> out = new ArrayList<>();
        for (GridConnection gc : energyModel.getAllGridConnections()) {
            if (kindOf(gc) != null) out.add(gc);
        }
        return out;
    }

    public static GridConnection find(EnergyModel energyModel, String gcId) {
        for (GridConnection gc : list(energyModel)) {
            if (gc.gridConnectionID.equals(gcId)) return gc;
        }
        return null;
    }

    /// The steps every new drawn asset goes through
    public static GridNode requireGridNode(EnergyModel energyModel, String gridNodeId) {
        for (GridNode gn : energyModel.gridNodes) {
            if (gn.gridNodeID != null && gn.gridNodeID.equals(gridNodeId)) return gn;
        }
        throw new IllegalArgumentException("unknown gridNode: " + gridNodeId);
    }

    public static int nextNumber(EnergyModel energyModel, String idPrefix) {
        int highest = 0;
        for (GridConnection gc : list(energyModel)) {
            if (!gc.gridConnectionID.startsWith(idPrefix)) continue;
            try {
                highest = Math.max(highest, Integer.parseInt(gc.gridConnectionID.substring(idPrefix.length())));
            } catch (NumberFormatException ignored) {
            }
        }
        return highest + 1;
    }

    public static GISObject createAndLinkGisObject(EnergyModel energyModel, GridConnection gc, String id,
                                                    OL_GISObjectType gisType, double[] ring, String annotation) {
        GISObject area = energyModel.addGISObject();
        area.energyModel = energyModel;
        area.id = id;
        area.gisObjectType = gisType;
        area.annotation = annotation;
        area.latitude = ring[0];
        area.longitude = ring[1];
        area.setLatLon(area.latitude, area.longitude);
        area.gisRegionCoordinates = GISUtil.toPolygonString(ring);

        area.containedGridConnections.add(gc);
        gc.connectedGISObjects.add(area);
        return area;
    }

    public static void placeOnMap(GridConnection gc, GISObject area) {
        gc.latitude = area.latitude;
        gc.longitude = area.longitude;
        gc.setLatLon(gc.latitude, gc.longitude);
    }

    /// Look-ups the settings share
    public static double solarfarmArea_ha(GridConnection gc) {
        if (gc.connectedGISObjects.isEmpty()) return 0.0;
        GISObject area = gc.connectedGISObjects.get(0);
        double[] ring = GISBuilder.f_createGISObjectTokens(area.gisRegionCoordinates, area.gisObjectType);
        return GISUtil.polygonArea_m2(ring) / 10000.0;
    }

    public static EAProduction productionAsset(GridConnection gc, OL_EnergyAssetType type) {
        for (EAProduction ea : gc.productionAssets) {
            if (ea.getEAType() == type) return ea;
        }
        return null;
    }

    public static String annotationOf(GridConnection gc) {
        if (gc.connectedGISObjects.isEmpty()) return gc.gridConnectionID;
        String annotation = gc.connectedGISObjects.get(0).annotation;
        return annotation != null ? annotation : gc.gridConnectionID;
    }
}
