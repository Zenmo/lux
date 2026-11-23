package energy.lux.uiservices.maplayers;

import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.GCNeighborhood;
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
    public static double consumedOf(GIS_Object building) {
        double consumed_MWh = 0.0;
        for (GridConnection gridConnection : building.c_containedGridConnections) {
            J_RapidRunData yearResults = gridConnection.getRapidRunData();
            if (!gridConnection.v_isActive || yearResults == null) {
                continue;
            }
            double connectionConsumed_MWh = yearResults.getTotalElectricityConsumed_MWh();
            if (Double.isFinite(connectionConsumed_MWh)) {
                consumed_MWh += consumedOf(gridConnection, connectionConsumed_MWh);
            }
        }
        return consumed_MWh;
    }

    private static double consumedOf(GridConnection gridConnection, double connectionConsumed_MWh) {
        if (gridConnection instanceof GCNeighborhood neighbourhood) {
            int houseAndCompanyCount = neighbourhood.p_nbHouseholds + neighbourhood.p_nbCompaniesTotal;
            if (houseAndCompanyCount > 0) {
                return connectionConsumed_MWh / houseAndCompanyCount;
            }
        }
        return connectionConsumed_MWh;
    }
}
