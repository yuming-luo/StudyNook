package use_case.study_goal_progress;

import entity.GoalType;
import org.junit.jupiter.api.Test;
import use_case.view_study_history.StudyHistoryEntry;
import use_case.view_study_history.StudySessionDataAccessInterface;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FocusSessionGoalMinutesTest {
    @Test
    void combinesSubMinuteAndLegacyRecordsWithinStartDateAndWeek() {
        LocalDate sunday = LocalDate.of(2026, 11, 29);
        List<StudyHistoryEntry> entries = List.of(
                new StudyHistoryEntry(sunday.atTime(23, 59), 31L, "Tea"),
                new StudyHistoryEntry(sunday.atStartOfDay(), 29L, "Tea"),
                new StudyHistoryEntry(sunday.minusDays(6).atStartOfDay(), 2, "Tea"),
                new StudyHistoryEntry(sunday.minusDays(7).atStartOfDay(), 10, "Tea"),
                new StudyHistoryEntry(sunday.plusDays(1).atStartOfDay(), 4, "Tea"));
        StudyGoalMinutesCalculator calculator = new StudyGoalMinutesCalculator(new StudySessionDataAccessInterface() {
            @Override public List<StudyHistoryEntry> getCompletedSessions() { return entries; }
            @Override public void addSession(StudyHistoryEntry entry) { throw new UnsupportedOperationException(); }
        });
        assertEquals(1, calculator.getCompletedMinutes(GoalType.DAILY, sunday));
        assertEquals(3, calculator.getCompletedMinutes(GoalType.WEEKLY, sunday));
        assertEquals(4, calculator.getCompletedMinutes(GoalType.WEEKLY, sunday.plusDays(1)));
    }
}
