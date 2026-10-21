package energy.lux.uiservices.maplayers;

import energy.lux.engine.gis.GIS_Building;
import energy.lux.engine.gridconnections.GridConnection;

/**
 * The build year map layer: when a building was built.
 */
public final class BuildYearLayer {

    private BuildYearLayer() {
    }

    /**
     * The oldest build year among the connections in the building that are switched on. Empty when none of
     * them has one.
     */
    public static Integer oldestOf(GIS_Building building) {
        Integer oldest = null;
        for (GridConnection gridConnection : building.c_containedGridConnections) {
            int buildYear = gridConnection.p_buildYear;
            if (gridConnection.v_isActive && buildYear > 0 && (oldest == null || buildYear < oldest)) {
                oldest = buildYear;
            }
        }
        return oldest;
    }
}
