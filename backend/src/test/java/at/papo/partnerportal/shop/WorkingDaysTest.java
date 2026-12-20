package at.papo.partnerportal.shop;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// shop-settings spec "Working-day calendar": Mon-Fri without Austrian public holidays.
class WorkingDaysTest {

    @Test
    void easterSundayOverSeveralYears() {
        assertEquals(LocalDate.of(2019, 4, 21), WorkingDays.easterSunday(2019));
        assertEquals(LocalDate.of(2024, 3, 31), WorkingDays.easterSunday(2024));
        assertEquals(LocalDate.of(2025, 4, 20), WorkingDays.easterSunday(2025));
        assertEquals(LocalDate.of(2026, 4, 5), WorkingDays.easterSunday(2026));
        assertEquals(LocalDate.of(2027, 3, 28), WorkingDays.easterSunday(2027));
        assertEquals(LocalDate.of(2028, 4, 16), WorkingDays.easterSunday(2028));
        assertEquals(LocalDate.of(2038, 4, 25), WorkingDays.easterSunday(2038));
    }

    @Test
    void movableAndFixedHolidays() {
        // 2026: Ostermontag 6.4., Christi Himmelfahrt 14.5., Pfingstmontag 25.5., Fronleichnam 4.6.
        for (LocalDate holiday : new LocalDate[] { LocalDate.of(2026, 4, 6), LocalDate.of(2026, 5, 14),
                LocalDate.of(2026, 5, 25), LocalDate.of(2026, 6, 4), LocalDate.of(2027, 3, 29),
                LocalDate.of(2027, 5, 6), LocalDate.of(2027, 5, 17), LocalDate.of(2027, 5, 27) }) {
            assertFalse(WorkingDays.isWorkingDay(holiday), holiday.toString());
        }
        for (int[] day : new int[][] { { 1, 1 }, { 1, 6 }, { 5, 1 }, { 8, 15 }, { 10, 26 }, { 11, 1 }, { 12, 8 },
                { 12, 25 }, { 12, 26 } }) {
            assertTrue(WorkingDays.isHoliday(LocalDate.of(2026, day[0], day[1])));
        }
        // Christmas Eve and Good Friday are working days; weekends never are.
        assertTrue(WorkingDays.isWorkingDay(LocalDate.of(2026, 12, 24)));
        assertTrue(WorkingDays.isWorkingDay(LocalDate.of(2026, 4, 3)));
        assertFalse(WorkingDays.isWorkingDay(LocalDate.of(2026, 12, 27)));
    }

    @Test
    void deadlineSkipsHolidaysAndWeekends() {
        // Spec example: first submitted Wed 23.12.2026, reminder after 3 working days.
        assertEquals(LocalDate.of(2026, 12, 29), WorkingDays.plus(LocalDate.of(2026, 12, 23), 3));
        // Mon + 3 = Thu.
        assertEquals(LocalDate.of(2027, 1, 14), WorkingDays.plus(LocalDate.of(2027, 1, 11), 3));
        assertEquals(3, WorkingDays.between(LocalDate.of(2026, 12, 23), LocalDate.of(2026, 12, 29)));
        assertEquals(0, WorkingDays.between(LocalDate.of(2026, 12, 23), LocalDate.of(2026, 12, 23)));
    }
}
