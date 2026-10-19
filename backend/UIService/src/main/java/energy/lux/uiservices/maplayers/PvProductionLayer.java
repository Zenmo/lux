package energy.lux.uiservices.maplayers;

import energy.lux.engine.gis.GIS_Building;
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
    public static double installedOf(GIS_Building building) {
        return building.f_getInstalledPVPower_kW();
    }

    /**
     * The PV installed on a connection, in kW. A loose asset such as a solar farm is coloured by it.
     */
    public static double installedOf(GridConnection gridConnection) {
        return gridConnection.f_getInstalledPVPower_kW();
    }
}
