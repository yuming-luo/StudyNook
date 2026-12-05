package use_case.study_streak;

import data_access.InMemoryStudyGoalDataAccessObject;
import data_access.InMemoryStudySessionDataAccessObject;
import data_access.InMemoryStudyStreakDataAccessObject;
import data_access.InMemoryDailyGoalTargetHistoryDataAccessObject;
import entity.DailyStudyGoalResult;
import entity.GoalType;
import entity.StudyGoal;
import org.junit.jupiter.api.Test;
import use_case.study_goal_progress.StudyGoalMinutesCalculator;
import use_case.view_study_history.StudyHistoryEntry;

import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the StudyStreakInteractor.
 */
class StudyStreakInteractorTest {

    private final LocalDate today =
            LocalDate.of(2026, 11, 29);

    private final InMemoryStudyStreakDataAccessObject streakDao =
            new InMemoryStudyStreakDataAccessObject();

    private final InMemoryStudyGoalDataAccessObject goalDao =
            new InMemoryStudyGoalDataAccessObject();

    private final InMemoryStudySessionDataAccessObject sessionDao =
            new InMemoryStudySessionDataAccessObject();

    private final AtomicReference<StudyStreakOutputData> received =
            new AtomicReference<>();

    private final StudyStreakInteractor interactor =
            new StudyStreakInteractor(
                    streakDao,
                    goalDao,
                    new StudyGoalMinutesCalculator(sessionDao),
                    new StudyStreakCalculator(),
                    received::set);

    private void saveDailyGoal(int targetMinutes) {
        goalDao.save(new StudyGoal(GoalType.DAILY, targetMinutes));
    }

    private void addStudySession(LocalDate date, int minutes) {
        sessionDao.addSession(new StudyHistoryEntry(
                date.atTime(9, 0),
                minutes,
                "Coffee"));
    }

    private void saveHistoricalResult(LocalDate date,
                                      int targetMinutes,
                                      int completedMinutes) {
        streakDao.saveFinalizedResult(
                new DailyStudyGoalResult(
                        date, targetMinutes, completedMinutes));
    }

    @Test
    void noGoalAndNoHistoryReturnsZeroStreak() {
        interactor.execute(today);

        assertNotNull(received.get());
        assertEquals(0, received.get().getCurrentStreak());
        assertEquals(0, received.get().getLongestStreak());
    }

    @Test
    void meetingDailyGoalTodayStartsStreak() {
        saveDailyGoal(60);
        addStudySession(today, 75);

        interactor.execute(today);

        assertEquals(1, received.get().getCurrentStreak());
        assertEquals(1, received.get().getLongestStreak());
    }

    @Test
    void multipleSessionsAccumulateTowardDailyGoal() {
        saveDailyGoal(60);
        addStudySession(today, 25);
        addStudySession(today, 40);

        interactor.execute(today);

        assertEquals(1, received.get().getCurrentStreak());
        assertEquals(1, received.get().getLongestStreak());
    }

    @Test
    void todayExtendsHistoricalStreak() {
        saveDailyGoal(60);

        saveHistoricalResult(today.minusDays(2), 60, 75);
        saveHistoricalResult(today.minusDays(1), 60, 80);

        addStudySession(today, 70);

        interactor.execute(today);

        assertEquals(3, received.get().getCurrentStreak());
        assertEquals(3, received.get().getLongestStreak());
    }

    @Test
    void unfinishedTodayRetainsYesterdayStreak() {
        saveDailyGoal(60);

        saveHistoricalResult(today.minusDays(2), 60, 75);
        saveHistoricalResult(today.minusDays(1), 60, 80);

        addStudySession(today, 20);

        interactor.execute(today);

        assertEquals(2, received.get().getCurrentStreak());
        assertEquals(2, received.get().getLongestStreak());
    }

    @Test
    void rejectsNullReferenceDate() {
        assertThrows(IllegalArgumentException.class,
                () -> interactor.execute(null));
    }

    @Test
    void automaticallyFinalizesPastDays() {
        InMemoryDailyGoalTargetHistoryDataAccessObject targetHistoryDao =
                new InMemoryDailyGoalTargetHistoryDataAccessObject();

        // November 27: target 60 minutes.
        targetHistoryDao.recordTargetChange(
                today.minusDays(2), 60);

        // November 28: target changes to 90 minutes.
        targetHistoryDao.recordTargetChange(
                today.minusDays(1), 90);

        // November 29: current target is 100 minutes.
        targetHistoryDao.recordTargetChange(today, 100);
        saveDailyGoal(100);

        // Record the actual study minutes for each day.
        addStudySession(today.minusDays(2), 75);
        addStudySession(today.minusDays(1), 100);
        addStudySession(today, 30);

        // Use the new constructor with historical target tracking.
        StudyStreakInteractor historyInteractor =
                new StudyStreakInteractor(
                        streakDao,
                        goalDao,
                        new StudyGoalMinutesCalculator(sessionDao),
                        new StudyStreakCalculator(),
                        received::set,
                        targetHistoryDao);

        historyInteractor.execute(today);

        // Both completed days should be finalized.
        assertEquals(2, streakDao.getFinalizedResults().size());

        // Today's result must not be finalized yet.
        assertTrue(streakDao.getFinalizedResults().stream()
                .noneMatch(result ->
                        result.getDate().equals(today)));

        // Yesterday's streak continues even though
        // today's daily goal has not been reached.
        assertEquals(2, received.get().getCurrentStreak());
        assertEquals(2, received.get().getLongestStreak());

        // Running again must not duplicate finalized results.
        historyInteractor.execute(today);

        assertEquals(2, streakDao.getFinalizedResults().size());
    }

    @Test
    void missedDayBreaksStreakAndPreservesFinalizedResult() {
        InMemoryDailyGoalTargetHistoryDataAccessObject targetHistoryDao =
                new InMemoryDailyGoalTargetHistoryDataAccessObject();

        // Daily goal targets for the three days.
        targetHistoryDao.recordTargetChange(
                today.minusDays(2), 60);
        targetHistoryDao.recordTargetChange(
                today.minusDays(1), 90);
        targetHistoryDao.recordTargetChange(today, 100);

        saveDailyGoal(100);

        // November 27: met goal.
        addStudySession(today.minusDays(2), 75);

        // November 28: did not meet goal.
        addStudySession(today.minusDays(1), 50);

        // November 29: met today's goal.
        addStudySession(today, 110);

        StudyStreakInteractor historyInteractor =
                new StudyStreakInteractor(
                        streakDao,
                        goalDao,
                        new StudyGoalMinutesCalculator(sessionDao),
                        new StudyStreakCalculator(),
                        received::set,
                        targetHistoryDao);

        historyInteractor.execute(today);

        // Yesterday's failure breaks the previous streak.
        assertEquals(1, received.get().getCurrentStreak());
        assertEquals(1, received.get().getLongestStreak());

        // Retrieve the finalized result for November 28.
        DailyStudyGoalResult yesterdayResult =
                streakDao.getFinalizedResults().stream()
                        .filter(result ->
                                result.getDate().equals(today.minusDays(1)))
                        .findFirst()
                        .orElseThrow();

        assertEquals(90, yesterdayResult.getTargetMinutes());
        assertEquals(50, yesterdayResult.getCompletedMinutes());
        assertFalse(yesterdayResult.isGoalMet());

        // Simulate a later correction to historical target data.
        targetHistoryDao.recordTargetChange(
                today.minusDays(1), 40);

        historyInteractor.execute(today);

        // The already finalized result must remain unchanged.
        DailyStudyGoalResult savedResult =
                streakDao.getFinalizedResults().stream()
                        .filter(result ->
                                result.getDate().equals(today.minusDays(1)))
                        .findFirst()
                        .orElseThrow();

        assertEquals(90, savedResult.getTargetMinutes());
        assertEquals(50, savedResult.getCompletedMinutes());
        assertFalse(savedResult.isGoalMet());

        assertEquals(2, streakDao.getFinalizedResults().size());
    }
}
