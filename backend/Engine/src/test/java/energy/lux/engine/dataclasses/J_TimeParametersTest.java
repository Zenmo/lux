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
    public void thePeakDayIsTheCalendarDayOfThePeak() {
        double friday17January_0900 = 16 * 24 + 9;
        assertEquals(16 * 24.0, year2025.getCalendarDayStart_h(friday17January_0900));
        double sunday19January_2345 = 18 * 24 + 23.75;
        assertEquals(18 * 24.0, year2025.getCalendarDayStart_h(sunday19January_2345));
    }
}
