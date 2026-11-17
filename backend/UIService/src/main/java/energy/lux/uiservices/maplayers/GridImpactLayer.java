package energy.lux.uiservices.maplayers;

import energy.lux.engine.dataclasses.J_RapidRunData;
import energy.lux.engine.gis.GIS_Building;
import energy.lux.engine.gridconnections.GridConnection;
import java.util.function.ToDoubleFunction;

public final class GridImpactLayer {

    private GridImpactLayer() {
    }

    public static Double peakDeliveryOf(GIS_Building building) {
        return sumOf(building, false, J_RapidRunData::getPeakDelivery_kW);
    }

    public static Double originalPeakDeliveryOf(GIS_Building building) {
        return sumOf(building, true, J_RapidRunData::getPeakDelivery_kW);
    }

    public static Double peakFeedinOf(GIS_Building building) {
        return sumOf(building, false, J_RapidRunData::getPeakFeedin_kW);
    }

    public static Double originalPeakFeedinOf(GIS_Building building) {
        return sumOf(building, true, J_RapidRunData::getPeakFeedin_kW);
    }

    private static Double sumOf(GIS_Building building, boolean original, ToDoubleFunction<J_RapidRunData> peakOf) {
        Double total_kW = null;
        for (GridConnection gridConnection : building.c_containedGridConnections) {
            J_RapidRunData current = gridConnection.getRapidRunData();
            J_RapidRunData before = gridConnection.v_originalRapidRunData;
            if (!gridConnection.v_isActive || current == null || before == null) {
                continue;
            }
            double currentPeak_kW = peakOf.applyAsDouble(current);
            double originalPeak_kW = peakOf.applyAsDouble(before);
            if (!Double.isFinite(currentPeak_kW) || !Double.isFinite(originalPeak_kW)) {
                continue;
            }
            total_kW = (total_kW == null ? 0.0 : total_kW) + (original ? originalPeak_kW : currentPeak_kW);
        }
        return total_kW;
    }
}
