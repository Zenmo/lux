package energy.lux.uiservices.maplayers;

import energy.lux.dto.ParkingSpaceType;
import energy.lux.engine.gis.GIS_Building;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GridConnection;

/**
 * The parking type map layer for buildings: where the people in a building park.
 */
public final class ParkingTypeLayer {

    private ParkingTypeLayer() {
    }

    /**
     * One house without a driveway of its own makes the whole building public parking. A building whose
     * houses all have one is private parking. Empty when no house in it is switched on.
     */
    public static ParkingSpaceType of(GIS_Building building) {
        boolean hasHouse = false;
        for (GridConnection gridConnection : building.c_containedGridConnections) {
            if (!gridConnection.v_isActive || !(gridConnection instanceof GCHouse house)) {
                continue;
            }
            if (!house.p_eigenOprit) {
                return ParkingSpaceType.PUBLIC;
            }
            hasHouse = true;
        }
        return hasHouse ? ParkingSpaceType.PRIVATE : null;
    }
}
