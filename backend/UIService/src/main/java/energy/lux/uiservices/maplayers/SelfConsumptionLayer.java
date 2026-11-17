package energy.lux.uiservices.maplayers;

import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.gis.GIS_Building;
import energy.lux.engine.gridconnections.GridConnection;

public final class SelfConsumptionLayer {

    private SelfConsumptionLayer() {
    }

    public static Double selfConsumptionOf(GIS_Building building) {
        double produced_MWh = 0.0;
        double selfConsumed_MWh = 0.0;
        for (GridConnection gridConnection : building.c_containedGridConnections) {
            J_RapidRunData yearResults = gridConnection.getRapidRunData();
            if (!gridConnection.v_isActive || yearResults == null) {
                continue;
            }
            double connectionProduced_MWh = yearResults.getTotalElectricityProduced_MWh();
            double connectionSelfConsumed_MWh = yearResults.getTotalElectricitySelfConsumed_MWh();
            if (Double.isFinite(connectionProduced_MWh) && Double.isFinite(connectionSelfConsumed_MWh)) {
                produced_MWh += connectionProduced_MWh;
                selfConsumed_MWh += connectionSelfConsumed_MWh;
            }
        }
        if (produced_MWh <= 0.0) {
            return null;
        }
        return selfConsumed_MWh / produced_MWh;
    }
}
