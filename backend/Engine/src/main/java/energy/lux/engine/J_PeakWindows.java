package energy.lux.engine;

/**
 * J_PeakWindows
 *
 * <p>The week and the day around the highest offtake of a balance, and around its highest feed-in.
 */
public class J_PeakWindows {
    public static final double WEEK_h = 7 * 24;
    public static final double DAY_h = 24;
    // All in hours since the start of the run
    public final double deliveryWeekStart_h;
    public final double deliveryDayStart_h;
    public final double feedinWeekStart_h;
    public final double feedinDayStart_h;

    /**
     * @param balance_kW the balance over the run: above zero is offtake, below zero is feed-in
     * @param signalResolution_h the time between two values of the balance
     */
    public J_PeakWindows(double[] balance_kW, double signalResolution_h) {
        double duration_h = balance_kW.length * signalResolution_h;
        // index with peak import
        int maxIndex = 0;
        // index with peak export
        int minIndex = 0;
        for (int i = 1; i < balance_kW.length; i++) {
            if (balance_kW[i] > balance_kW[maxIndex]) {
                maxIndex = i;
            }
            if (balance_kW[i] < balance_kW[minIndex]) {
                minIndex = i;
            }
        }
        double deliveryPeakTime_h = maxIndex * signalResolution_h;
        double feedinPeakTime_h = minIndex * signalResolution_h;

        this.deliveryWeekStart_h = getWindowStart_h(deliveryPeakTime_h, WEEK_h, duration_h);
        this.deliveryDayStart_h = getWindowStart_h(deliveryPeakTime_h, DAY_h, duration_h);
        this.feedinWeekStart_h = getWindowStart_h(feedinPeakTime_h, WEEK_h, duration_h);
        this.feedinDayStart_h = getWindowStart_h(feedinPeakTime_h, DAY_h, duration_h);
    }

    /**
     * Where a window around a peak starts. The peak is in the middle of the window. When the peak is too
     * close to the start or the end of the run for that, the window is the first or the last full window
     * of the run. So a window never wraps around the year and never holds fewer values.
     */
    public static double getWindowStart_h(double peakTime_h, double window_h, double duration_h) {
        return Math.max(0, Math.min(duration_h - window_h, peakTime_h - window_h / 2));
    }
}
