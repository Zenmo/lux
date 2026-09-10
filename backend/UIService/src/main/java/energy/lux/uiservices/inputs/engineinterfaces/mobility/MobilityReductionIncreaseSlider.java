package energy.lux.uiservices.inputs.engineinterfaces.mobility;

import energy.lux.engine.EnergyModel;
import energy.lux.engine.gridconnections.GridConnection;
import java.util.List;

public class MobilityReductionIncreaseSlider {
    // Reader
    public static double transportSavings_pct(List<? extends GridConnection> gcs) {
        double sum = 0;
        int n = 0;
        for (GridConnection gc : gcs) {
            if (!gc.v_isActive) {
                continue;
            }
            for (var tt : gc.c_tripTrackers) {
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
            gc.c_tripTrackers.forEach(tt -> tt.setDistanceScaling_fr(scalingFactor));
        }
    }
}
