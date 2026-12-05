package use_case.study_streak;

import entity.DailyStudyGoalResult;
import entity.StudyStreak;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the StudyStreakCalculator.
 */
class StudyStreakCalculatorTest {

    private final StudyStreakCalculator calculator =
            new StudyStreakCalculator();

    private final LocalDate today = LocalDate.of(2026, 11, 29);

    /**
     * Creates a daily result with a 60-minute goal.
     */
    private DailyStudyGoalResult result(int day, int completedMinutes) {
        return new DailyStudyGoalResult(
                LocalDate.of(2026, 11, day),
                60,
                completedMinutes);
    }

    @Test
    void noStudyHistoryReturnsZeroStreaks() {
        StudyStreak streak = calculator.calculate(
                List.of(), today, false);

        assertEquals(0, streak.getCurrentStreak());
        assertEquals(0, streak.getLongestStreak());
    }

    @Test
    void meetingGoalTodayStartsFirstStreak() {
        StudyStreak streak = calculator.calculate(
                List.of(), today, true);

        assertEquals(1, streak.getCurrentStreak());
        assertEquals(1, streak.getLongestStreak());
    }

    @Test
    void retainsYesterdayStreakWhileTodayIsUnfinished() {
        List<DailyStudyGoalResult> results = List.of(
                result(26, 70),
                result(27, 60),
                result(28, 90));

        StudyStreak streak = calculator.calculate(
                results, today, false);

        assertEquals(3, streak.getCurrentStreak());
        assertEquals(3, streak.getLongestStreak());
    }

    @Test
    void meetingGoalTodayExtendsStreak() {
        List<DailyStudyGoalResult> results = List.of(
                result(26, 70),
                result(27, 60),
                result(28, 90));

        StudyStreak streak = calculator.calculate(
                results, today, true);

        assertEquals(4, streak.getCurrentStreak());
        assertEquals(4, streak.getLongestStreak());
    }

    @Test
    void failedDaysResetCurrentStreak() {
        List<DailyStudyGoalResult> results = List.of(
                result(25, 70),
                result(26, 80),
                result(27, 30),
                result(28, 20));

        StudyStreak streak = calculator.calculate(
                results, today, false);

        assertEquals(0, streak.getCurrentStreak());
        assertEquals(2, streak.getLongestStreak());
    }

    @Test
    void meetingGoalTodayStartsNewStreakAfterFailure() {
        List<DailyStudyGoalResult> results = List.of(
                result(27, 30),
                result(28, 20));

        StudyStreak streak = calculator.calculate(
                results, today, true);

        assertEquals(1, streak.getCurrentStreak());
        assertEquals(1, streak.getLongestStreak());
    }

    @Test
    void missingDatesBreakConsecutiveStreak() {
        List<DailyStudyGoalResult> results = List.of(
                result(25, 90),
                result(28, 80));

        StudyStreak streak = calculator.calculate(
                results, today, false);

        assertEquals(1, streak.getCurrentStreak());
        assertEquals(1, streak.getLongestStreak());
    }

    @Test
    void sortsResultsBeforeCalculatingStreak() {
        List<DailyStudyGoalResult> results = List.of(
                result(28, 80),
                result(26, 90),
                result(27, 70));

        StudyStreak streak = calculator.calculate(
                results, today, false);

        assertEquals(3, streak.getCurrentStreak());
        assertEquals(3, streak.getLongestStreak());
    }

    @Test
    void longestStreakRemainsAfterOlderStreakBreaks() {
        List<DailyStudyGoalResult> results = List.of(
                result(20, 70),
                result(21, 80),
                result(22, 90),
                result(23, 20),
                result(27, 70),
                result(28, 80));

        StudyStreak streak = calculator.calculate(
                results, today, false);

        assertEquals(2, streak.getCurrentStreak());
        assertEquals(3, streak.getLongestStreak());
    }

    @Test
    void rejectsDuplicateDailyResults() {
        List<DailyStudyGoalResult> results = List.of(
                result(28, 70),
                result(28, 80));

        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculate(results, today, false));
    }

    @Test
    void rejectsInvalidInputs() {
        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculate(null, today, false));

        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculate(List.of(), null, false));

        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculate(
                        List.of(result(29, 70)), today, false));

        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculate(
                        java.util.Arrays.asList(result(28, 70), null),
                        today, false));
    }
}
