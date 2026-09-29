package energy.lux.engine.dataclasses;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

public class J_TimeParametersTest {

    // 1 January 2025 is a Wednesday.
    private final J_TimeParameters year2025 = new J_TimeParameters(0.25, 2025, 0, 8760, 18, 49);

    @Test
    public void aPeakOnFridayGetsTheWeekFromMondayToMonday() {
        double friday17January_0900 = 16 * 24 + 9;
        assertEquals(12 * 24.0, year2025.getCalendarWeekStart_h(friday17January_0900));
        assertEquals(16 * 24.0, year2025.getCalendarDayStart_h(friday17January_0900));
    }

    @Test
    public void lateSundayStillBelongsToTheWeekThatStartedOnMonday() {
        double sunday19January_2345 = 18 * 24 + 23.75;
        assertEquals(12 * 24.0, year2025.getCalendarWeekStart_h(sunday19January_2345));
        assertEquals(18 * 24.0, year2025.getCalendarDayStart_h(sunday19January_2345));
    }

    @Test
    public void mondayMidnightStartsANewWeek() {
        double monday20January_0000 = 19 * 24;
        assertEquals(19 * 24.0, year2025.getCalendarWeekStart_h(monday20January_0000));
    }

    @Test
    public void theWeekAndTheDayStayInsideTheYear() {
        double thursday2January_1000 = 24 + 10;
        assertEquals(0.0, year2025.getCalendarWeekStart_h(thursday2January_1000));
        double wednesday31December_1200 = 364 * 24 + 12;
        assertEquals(8760 - 7 * 24.0, year2025.getCalendarWeekStart_h(wednesday31December_1200));
        assertEquals(364 * 24.0, year2025.getCalendarDayStart_h(wednesday31December_1200));
    }

    @Test
    public void anotherYearStartsOnAnotherWeekday() {
        // 1 January 2023 is a Sunday.
        J_TimeParameters year2023 = new J_TimeParameters(0.25, 2023, 0, 8760, 18, 49);
        double wednesday4January_1200 = 3 * 24 + 12;
        assertEquals(24.0, year2023.getCalendarWeekStart_h(wednesday4January_1200));
    }
}
