package energy.lux.uiservices.maplayers;

import energy.lux.engine.dataclasses.RapidRunData;
import energy.lux.engine.gis.GISObject;
import energy.lux.engine.gridconnections.GridConnection;
import energy.lux.engine.utils.NullUtil;
import java.util.function.ToDoubleFunction;

public final class GridImpactLayer {

    private GridImpactLayer() {
    }

    public static Double peakDeliveryOf(GISObject building) {
        return sumOf(building, false, RapidRunData::getPeakDelivery_kW);
    }

    public static Double originalPeakDeliveryOf(GISObject building) {
        return sumOf(building, true, RapidRunData::getPeakDelivery_kW);
    }

    public static Double peakFeedinOf(GISObject building) {
        return sumOf(building, false, RapidRunData::getPeakFeedin_kW);
    }

    public static Double originalPeakFeedinOf(GISObject building) {
        return sumOf(building, true, RapidRunData::getPeakFeedin_kW);
    }

    private static Double sumOf(GISObject building, boolean original, ToDoubleFunction<RapidRunData> peakOf) {
        Double total_kW = null;
        for (GridConnection gridConnection : building.c_containedGridConnections) {
            RapidRunData current = gridConnection.getRapidRunData();
            RapidRunData before = gridConnection.v_originalRapidRunData;
            if (!gridConnection.v_isActive || current == null || before == null) {
                continue;
            }
            double currentPeak_kW = peakOf.applyAsDouble(current);
            double originalPeak_kW = peakOf.applyAsDouble(before);
            if (!Double.isFinite(currentPeak_kW) || !Double.isFinite(originalPeak_kW)) {
                continue;
            }
            total_kW = NullUtil.zeroIfNull(total_kW) + (original ? originalPeak_kW : currentPeak_kW);
        }
        return total_kW;
    }
}
