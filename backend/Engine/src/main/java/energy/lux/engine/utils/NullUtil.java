package energy.lux.engine.utils;

/**
 * NullUtil
 */
public class NullUtil {

    public static int zeroIfNull(Integer value) {
        return value != null ? value : 0;
    }

    public static double zeroIfNull(Double value) {
        return value != null ? value : 0.0;
    }

    public static float zeroIfNull(Float value) {
        return value != null ? value : 0f;
    }
}
