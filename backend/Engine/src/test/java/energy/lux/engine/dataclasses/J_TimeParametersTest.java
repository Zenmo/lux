package energy.lux.engine.dataclasses;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

public class J_TimeParametersTest {

    private final J_TimeParameters year2025 = new J_TimeParameters(0.25, 2025, 0, 8760, 18, 49);

    @Test
    public void thePeakWeekRunsFromThreeAndAHalfDaysBeforeThePeakToThreeAndAHalfDaysAfter() {
        double friday17January_0900 = 16 * 24 + 9;
        double monday13January_2100 = 12 * 24 + 21;
        assertEquals(monday13January_2100, year2025.getPeakWeekStart_h(friday17January_0900));
    }

    @Test
    public void aPeakInTheFirstThreeAndAHalfDaysGetsTheFirstWeekOfTheYear() {
        double thursday2January_1000 = 24 + 10;
        assertEquals(0.0, year2025.getPeakWeekStart_h(thursday2January_1000));
        assertEquals(0.0, year2025.getPeakWeekStart_h(3.5 * 24));
    }

    @Test
    public void aPeakInTheLastThreeAndAHalfDaysGetsTheLastWeekOfTheYear() {
        double wednesday31December_1200 = 364 * 24 + 12;
        assertEquals(8760 - 7 * 24.0, year2025.getPeakWeekStart_h(wednesday31December_1200));
        assertEquals(8760 - 7 * 24.0, year2025.getPeakWeekStart_h(8760 - 3.5 * 24));
    }

    @Test
    public void thePeakDayRunsFromTwelveHoursBeforeThePeakToTwelveHoursAfter() {
        double friday17January_0900 = 16 * 24 + 9;
        double thursday16January_2100 = 15 * 24 + 21;
        assertEquals(thursday16January_2100, year2025.getPeakDayStart_h(friday17January_0900));
    }

    @Test
    public void aPeakInTheFirstOrLastTwelveHoursGetsTheFirstOrLastDayOfTheYear() {
        double wednesday1January_0500 = 5;
        assertEquals(0.0, year2025.getPeakDayStart_h(wednesday1January_0500));
        double wednesday31December_1900 = 364 * 24 + 19;
        assertEquals(8760 - 24.0, year2025.getPeakDayStart_h(wednesday31December_1900));
    }
}
