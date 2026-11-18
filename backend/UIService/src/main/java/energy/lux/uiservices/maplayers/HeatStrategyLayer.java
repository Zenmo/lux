package energy.lux.uiservices.maplayers;

import energy.lux.dto.HeatStrategy;
import energy.lux.engine.gis.GIS_Object;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.engine.gridconnections.GridConnection;
import java.util.Locale;

public final class HeatStrategyLayer {

    private HeatStrategyLayer() {
    }

    public static HeatStrategy of(GIS_Object gisObject) {
        for (GridConnection gridConnection : gisObject.c_containedGridConnections) {
            if (!gridConnection.v_isActive) {
                continue;
            }
            HeatStrategy strategy = of(gridConnection);
            if (strategy != null) {
                return strategy;
            }
        }
        return null;
    }

    private static HeatStrategy of(GridConnection gridConnection) {
        if (!(gridConnection instanceof GCNeighborhood neighbourhood) || neighbourhood.regionScenarioData == null) {
            return null;
        }
        String strategy = neighbourhood.regionScenarioData.heatStrategy();
        if (strategy == null || strategy.isBlank()) {
            return null;
        }
        try {
            return HeatStrategy.valueOf(strategy.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknownStrategy) {
            return null;
        }
    }
}
