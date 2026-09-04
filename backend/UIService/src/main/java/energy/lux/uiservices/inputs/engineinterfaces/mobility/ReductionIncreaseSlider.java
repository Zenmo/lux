package energy.lux.uiservices.inputs.engineinterfaces.mobility;

import energy.lux.engine.gridconnections.GridConnection;

import java.util.List;

public class ReductionIncreaseSlider {
    // Reader
    private static double transportSavings_pct(List<? extends GridConnection> gcs) {
        double sum = 0;
        int n = 0;
        for (GridConnection gc : gcs) {
            if (!gc.v_isActive) continue;
            for (var tt : gc.c_tripTrackers) {
                sum += (1 - tt.getDistanceScaling_fr()) * 100;
                n++;
            }
        }
        return n > 0 ? sum / n : 0;
    }
}
