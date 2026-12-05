package entity;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the DailyStudyGoalResult entity.
 */
class DailyStudyGoalResultTest {

    @Test
    void goalMetWhenCompletedMinutesExceedTarget() {
        DailyStudyGoalResult result = new DailyStudyGoalResult(
                LocalDate.of(2026, 11, 23), 60, 75);

        assertTrue(result.isGoalMet());
    }

    @Test
    void goalMetWhenCompletedMinutesEqualTarget() {
        DailyStudyGoalResult result = new DailyStudyGoalResult(
                LocalDate.of(2026, 11, 23), 60, 60);

        assertTrue(result.isGoalMet());
    }

    @Test
    void goalNotMetWhenCompletedMinutesBelowTarget() {
        DailyStudyGoalResult result = new DailyStudyGoalResult(
                LocalDate.of(2026, 11, 23), 60, 45);

        assertFalse(result.isGoalMet());
    }

    @Test
    void gettersReturnCorrectValues() {
        LocalDate date = LocalDate.of(2026, 11, 23);

        DailyStudyGoalResult result =
                new DailyStudyGoalResult(date, 60, 75);

        assertEquals(date, result.getDate());
        assertEquals(60, result.getTargetMinutes());
        assertEquals(75, result.getCompletedMinutes());
    }

    @Test
    void constructorRejectsInvalidValues() {
        LocalDate date = LocalDate.of(2026, 11, 23);

        assertThrows(IllegalArgumentException.class,
                () -> new DailyStudyGoalResult(null, 60, 75));

        assertThrows(IllegalArgumentException.class,
                () -> new DailyStudyGoalResult(date, 0, 75));

        assertThrows(IllegalArgumentException.class,
                () -> new DailyStudyGoalResult(date, -10, 75));

        assertThrows(IllegalArgumentException.class,
                () -> new DailyStudyGoalResult(date, 60, -5));
    }
}
