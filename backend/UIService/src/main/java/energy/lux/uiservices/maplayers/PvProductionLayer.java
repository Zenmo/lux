package energy.lux.uiservices.maplayers;

import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.engine.gridconnections.GridConnection;

/**
 * The PV generation map layer: how much PV is installed. The engine adds it up; this only passes it on.
 */
public final class PvProductionLayer {

    private PvProductionLayer() {
    }

    /**
     * The PV installed on the connections in the building that are switched on, in kW.
     */
    public static double installedOf(GIS_Object building) {
        double installed_kW = 0.0;
        for (GridConnection gridConnection : building.c_containedGridConnections) {
            if (gridConnection.v_isActive) {
                installed_kW += installedOf(gridConnection);
            }
        }
        return installed_kW;
    }

    private static double installedOf(GridConnection gridConnection) {
        double installed_kW = gridConnection.f_getInstalledPVPower_kW();
        if (gridConnection instanceof GCNeighborhood neighbourhood) {
            int houseAndCompanyCount = neighbourhood.p_nbHouseholds + neighbourhood.p_nbCompaniesTotal;
            if (houseAndCompanyCount > 0) {
                return installed_kW / houseAndCompanyCount;
            }
        }
        return installed_kW;
    }
}
