package energy.lux.uiservices.engineinterfaces.mobility;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import java.util.List;

public class MobilityReductionIncreaseUtil {
    // Reader
    public static double transportSavings_pct(List<? extends GridConnection> gcs) {
        double sum = 0;
        int n = 0;
        for (GridConnection gc : gcs) {
            if (!gc.isActive) {
                continue;
            }
            for (var tt : gc.tripTrackers) {
                sum += (1 - tt.getDistanceScaling_fr()) * 100;
                n++;
            }
        }
        return n > 0 ? sum / n : 0;
    }

    // Effect
    public static void setMobilityDemandReduction_pct(
            EnergyModel em,
            double demandReduction_pct,
            List<? extends GridConnection> gcList
    ) {
        double scalingFactor = 1 - demandReduction_pct / 100;
        for (GridConnection gc : gcList) {
            gc.tripTrackers.forEach(tt -> tt.setDistanceScaling_fr(scalingFactor));
        }
    }
}
