package energy.lux.uiservices.charts;

/**
 * What the cost charts share.
 */
public final class CostChartUtil {

    private CostChartUtil() {
    }

    /**
     * The value, or null when it is not a number: the results carry no infinite or undefined amounts.
     */
    public static Double finiteOrNull(double value) {
        return Double.isFinite(value) ? value : null;
    }
}
