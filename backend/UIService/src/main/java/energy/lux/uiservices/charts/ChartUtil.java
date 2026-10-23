package energy.lux.uiservices.charts;

public final class ChartUtil {

    private ChartUtil() {
    }

    /**
     * The value, or null when it is not a number: the results carry no infinite or undefined amounts.
     */
    public static Double finiteOrNull(Double value) {
        return value != null && Double.isFinite(value) ? value : null;
    }
}
