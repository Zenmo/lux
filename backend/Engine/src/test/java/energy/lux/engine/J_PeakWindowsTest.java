package energy.lux.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

/**
 * Where the peak week and the peak day start, on a year of quarter-hour values with one moment of highest
 * offtake and one moment of highest feed-in.
 */
public class J_PeakWindowsTest {
    private static final double STEP_h = 0.25;
    private static final double YEAR_h = 8760;

    private static J_PeakWindows windows(double deliveryPeak_h, double feedinPeak_h) {
        double[] balance_kW = new double[(int) (YEAR_h / STEP_h)];
        Arrays.fill(balance_kW, 10.0);
        balance_kW[(int) (deliveryPeak_h / STEP_h)] = 100.0;
        balance_kW[(int) (feedinPeak_h / STEP_h)] = -100.0;
        return new J_PeakWindows(balance_kW, STEP_h);
    }

    @Test
    void aPeakInTheMiddleOfTheYearIsInTheMiddleOfItsWeekAndItsDay() {
        J_PeakWindows windows = windows(4000, 5000.25);

        assertEquals(4000 - 3.5 * 24, windows.deliveryWeekStart_h);
        assertEquals(4000 - 12, windows.deliveryDayStart_h);
        assertEquals(5000.25 - 3.5 * 24, windows.feedinWeekStart_h);
        assertEquals(5000.25 - 12, windows.feedinDayStart_h);
    }

    @Test
    void aPeakInTheFirstThreeAndAHalfDaysGivesTheFirstSevenDays() {
        J_PeakWindows windows = windows(83.75, 40);

        assertEquals(0, windows.deliveryWeekStart_h);
        assertEquals(0, windows.feedinWeekStart_h);
        // the day is still around its peak: both peaks are more than half a day into the year
        assertEquals(83.75 - 12, windows.deliveryDayStart_h);
        assertEquals(40 - 12, windows.feedinDayStart_h);
    }

    @Test
    void aPeakInTheFirstHalfDayGivesTheFirstDay() {
        J_PeakWindows windows = windows(11.75, 0);

        assertEquals(0, windows.deliveryDayStart_h);
        assertEquals(0, windows.feedinDayStart_h);
        assertEquals(0, windows.deliveryWeekStart_h);
        assertEquals(0, windows.feedinWeekStart_h);
    }

    @Test
    void aPeakInTheLastThreeAndAHalfDaysGivesTheLastSevenDays() {
        J_PeakWindows windows = windows(YEAR_h - 84 + STEP_h, YEAR_h - 40);

        assertEquals(YEAR_h - 7 * 24, windows.deliveryWeekStart_h);
        assertEquals(YEAR_h - 7 * 24, windows.feedinWeekStart_h);
        assertEquals(YEAR_h - 84 + STEP_h - 12, windows.deliveryDayStart_h);
        assertEquals(YEAR_h - 40 - 12, windows.feedinDayStart_h);
    }

    @Test
    void aPeakInTheLastHalfDayGivesTheLastDay() {
        J_PeakWindows windows = windows(YEAR_h - 12 + STEP_h, YEAR_h - STEP_h);

        assertEquals(YEAR_h - 24, windows.deliveryDayStart_h);
        assertEquals(YEAR_h - 24, windows.feedinDayStart_h);
        assertEquals(YEAR_h - 7 * 24, windows.deliveryWeekStart_h);
        assertEquals(YEAR_h - 7 * 24, windows.feedinWeekStart_h);
    }

    @Test
    void aPeakExactlyHalfAWindowFromTheEdgeIsStillInTheMiddle() {
        J_PeakWindows windows = windows(84, YEAR_h - 84);

        assertEquals(0, windows.deliveryWeekStart_h);
        assertEquals(YEAR_h - 7 * 24, windows.feedinWeekStart_h);
    }

    @Test
    void theDayIsAlwaysInsideTheWeekAndTheWeekInsideTheYear() {
        for (double peak_h : new double[] {0, 5, 11.75, 12, 50, 83.75, 84, 4000, 8676, 8700, 8748, 8759.75}) {
            // the feed-in peak is put somewhere else, so both sides are checked on every position
            J_PeakWindows windows = windows(peak_h, YEAR_h - STEP_h - peak_h);
            for (double[] weekAndDay :
                    new double[][] {
                    {windows.deliveryWeekStart_h, windows.deliveryDayStart_h},
                    {windows.feedinWeekStart_h, windows.feedinDayStart_h}
            }) {
                double weekStart_h = weekAndDay[0];
                double dayStart_h = weekAndDay[1];
                assertTrue(weekStart_h >= 0 && weekStart_h + 7 * 24 <= YEAR_h, "the week is inside the year");
                assertTrue(
                        dayStart_h >= weekStart_h && dayStart_h + 24 <= weekStart_h + 7 * 24,
                        "the day is inside the week, peak at " + peak_h
                );
            }
        }
    }

    @Test
    void theFirstOfTwoEqualPeaksCounts() {
        double[] balance_kW = new double[(int) (YEAR_h / STEP_h)];
        balance_kW[(int) (1000 / STEP_h)] = 100.0;
        balance_kW[(int) (6000 / STEP_h)] = 100.0;

        assertEquals(1000 - 84, new J_PeakWindows(balance_kW, STEP_h).deliveryWeekStart_h);
    }

    @Test
    void aRunShorterThanTheWindowStartsAtItsBeginning() {
        double[] balance_kW = new double[40];
        balance_kW[30] = 100.0;
        J_PeakWindows windows = new J_PeakWindows(balance_kW, STEP_h);

        assertEquals(0, windows.deliveryWeekStart_h);
        assertEquals(0, windows.deliveryDayStart_h);
    }
}
