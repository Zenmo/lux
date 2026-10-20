package energy.lux.uiservices.maplayers;

import energy.lux.dto.BuildingType;
import energy.lux.engine.gis.GIS_Building;
import energy.lux.engine.gridconnections.GCHouse;
import energy.lux.engine.gridconnections.GCUtility;
import energy.lux.engine.gridconnections.GridConnection;

/**
 * The standard map layer: what kind of building it is, worked out from the connections in it that are
 * switched on.
 */
public final class BuildingTypeLayer {

    private BuildingTypeLayer() {
    }

    /**
     * A building with both a house and a company in it is mixed. A building with companies only is a
     * detailed company as soon as one of them filled in the survey. Empty when it holds no house and no
     * company.
     */
    public static BuildingType of(GIS_Building building) {
        boolean hasHouse = false;
        BuildingType company = null;
        for (GridConnection gridConnection : building.c_containedGridConnections) {
            if (!gridConnection.v_isActive) {
                continue;
            }
            if (gridConnection instanceof GCHouse) {
                hasHouse = true;
            } else if (gridConnection instanceof GCUtility) {
                if (gridConnection.p_owner != null && gridConnection.p_owner.p_detailedCompany) {
                    company = BuildingType.DETAILED_COMPANY;
                } else if (company == null) {
                    company = BuildingType.GENERIC_COMPANY;
                }
            }
        }
        if (hasHouse && company != null) {
            return BuildingType.MIXED;
        }
        if (company != null) {
            return company;
        }
        return hasHouse ? BuildingType.HOUSE : null;
    }
}
