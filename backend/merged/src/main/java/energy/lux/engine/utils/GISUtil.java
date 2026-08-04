package energy.lux.engine.utils;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;

/**
 * GISUtil
 */
public class GISUtil {
    public static double calculateManhattanDistance_m(
            double latitude1,
            double longitude1,
            double latitude2,
            double longitude2
    ) {
        double latDist_m = getDistanceGIS(
                latitude1,
                longitude1,
                latitude2,
                // Use anylogic getDistanceGIS function for point 1
                longitude1
        );
        double longDist_m = getDistanceGIS(
                // Use anylogic getDistanceGIS function
                latitude2,
                // Use anylogic getDistanceGIS function
                longitude1,
                // Use anylogic getDistanceGIS function
                latitude2,
                longitude2
        );
        double totalDist_m = latDist_m + longDist_m;
        return totalDist_m;
    }
}
