package energy.lux.Engine.Utils;

import static com.anylogic.engine.Utilities.*;
import static com.anylogic.engine.UtilitiesArray.*;
import static com.anylogic.engine.UtilitiesCollection.*;

import com.anylogic.engine.*;
import com.anylogic.engine.analysis.*;

/**
 * DoubleCompare
 */
public class DoubleCompare {
    private static final int FLOATINGPOINTPRECISION = 10;
    private static final double EPSILON = 1e-10;

    // private static double round(double d) {
    // return Math.floor(d * Math.pow(10, FLOATINGPOINTPRECISION) + 0.5) / Math.pow(10,
    // FLOATINGPOINTPRECISION);
    // }
    public static boolean equalsZero(double d) {
        // d = round(d);
        // return d == 0.0;
        return Math.abs(d) < EPSILON;
    }

    public static boolean lessThanZero(double d) {
        // d = round(d);
        // return d < 0.0;
        return d < -EPSILON;
    }

    public static boolean greaterThanZero(double d) {
        // d = round(d);
        // return d > 0.0;
        return d > EPSILON;
    }

    public static boolean equals(double a, double b) {
        // a = round(a);
        // b = round(b);
        // return a == b;
        return Math.abs(a - b) < EPSILON;
    }
}
