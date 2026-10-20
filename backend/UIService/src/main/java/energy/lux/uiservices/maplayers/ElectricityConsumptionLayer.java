package energy.lux.uiservices.maplayers;

import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.gis.GIS_Building;
import energy.lux.engine.gridconnections.GridConnection;

/**
 * The electricity consumption map layer: how much electricity a building used in the year that was run.
 */
public final class ElectricityConsumptionLayer {

    private ElectricityConsumptionLayer() {
    }

    /**
     * The yearly electricity use of the connections in the building that are switched on, added up. A
     * connection without year results adds nothing.
     */
    public static double consumedOf(GIS_Building building) {
        double consumed_MWh = 0.0;
        for (GridConnection gridConnection : building.c_containedGridConnections) {
            J_RapidRunData yearResults = gridConnection.getRapidRunData();
            if (!gridConnection.v_isActive || yearResults == null) {
                continue;
            }
            double connectionConsumed_MWh = yearResults.getTotalElectricityConsumed_MWh();
            if (Double.isFinite(connectionConsumed_MWh)) {
                consumed_MWh += connectionConsumed_MWh;
            }
        }
        return consumed_MWh;
    }
}
