package energy.lux.uiservices.maplayers;

import energy.lux.engine.dataclasses.RapidRunData;
import energy.lux.engine.gis.GISObject;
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
    public static double consumedOf(GISObject building) {
        double consumed_MWh = 0.0;
        for (GridConnection gridConnection : building.containedGridConnections) {
            RapidRunData yearResults = gridConnection.getRapidRunData();
            if (!gridConnection.isActive || yearResults == null) {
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
            int houseAndCompanyCount = neighbourhood.numberOfHouseholds + neighbourhood.numberOfCompaniesTotal;
            if (houseAndCompanyCount > 0) {
                return connectionConsumed_MWh / houseAndCompanyCount;
            }
        }
        return connectionConsumed_MWh;
    }
}
