package energy.lux.uiservices.maplayers;

import energy.lux.dto.HeatStrategy;
import energy.lux.engine.gridconnections.GCNeighborhood;
import energy.lux.engine.gridconnections.GridConnection;
import java.util.Locale;

public final class HeatStrategyLayer {

    private HeatStrategyLayer() {
    }

    public static HeatStrategy of(GridConnection gridConnection) {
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
