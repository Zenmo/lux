package energy.lux.uiservices.charts;

import energy.lux.dto.NetLoadHeatmap;
import energy.lux.dto.NetLoadHeatmapCell;

/**
 * The numbers of the net load heatmap: twelve months by twenty-four hours, and in each cell the net quarter
 * hour of that month and hour that is furthest from zero, offtake positive and feed-in negative. An average
 * would smooth away the peak this chart exists to show.
 *
 * The months have fixed lengths without a leap day, so a year of quarter hours fills the grid exactly. A run
 * shorter than a year leaves the cells after its end empty. Worked out on every request, nothing is kept.
 */
public final class NetLoadHeatmapChart {
    private static final int[] DAYS_IN_MONTH = {31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31};

    private NetLoadHeatmapChart() {
    }

    public static NetLoadHeatmap of(double[] balance_kW, double timeStep_h) {
        if (balance_kW == null) {
            return new NetLoadHeatmap(new NetLoadHeatmapCell[0], 0);
        }
        double resolution_h = timeStep_h > 0 ? timeStep_h : 0.25;
        double[][] strongest_kW = new double[12][24];
        int[][] samples = new int[12][24];
        int sampleIndex = 0;
        int samplesExpected = 0;
        for (int month = 0; month < 12; month++) {
            int samplesInMonth = (int) Math.round(DAYS_IN_MONTH[month] * 24 / resolution_h);
            samplesExpected += samplesInMonth;
            for (int sampleInMonth = 0; sampleInMonth < samplesInMonth; sampleInMonth++, sampleIndex++) {
                int hour = (int) ((sampleInMonth * resolution_h) % 24);
                if (sampleIndex >= balance_kW.length || !Double.isFinite(balance_kW[sampleIndex])) {
                    continue;
                }
                double value_kW = balance_kW[sampleIndex];
                if (samples[month][hour] == 0 || Math.abs(value_kW) > Math.abs(strongest_kW[month][hour])) {
                    strongest_kW[month][hour] = value_kW;
                }
                samples[month][hour]++;
            }
        }
        NetLoadHeatmapCell[] cells = new NetLoadHeatmapCell[12 * 24];
        for (int month = 0; month < 12; month++) {
            for (int hour = 0; hour < 24; hour++) {
                cells[month * 24 + hour] = new NetLoadHeatmapCell(
                        month,
                        hour,
                        strongest_kW[month][hour],
                        samples[month][hour]
                );
            }
        }
        return new NetLoadHeatmap(cells, samplesExpected);
    }
}
