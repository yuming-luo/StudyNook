package use_case.study_streak;

import data_access.InMemoryStudyGoalDataAccessObject;
import data_access.InMemoryStudySessionDataAccessObject;
import data_access.InMemoryStudyStreakDataAccessObject;
import entity.DailyStudyGoalResult;
import entity.GoalType;
import entity.StudyGoal;
import interface_adapter.study_streak.StudyStreakPresenter;
import interface_adapter.study_streak.StudyStreakViewModel;
import org.junit.jupiter.api.Test;
import use_case.study_goal_progress.StudyGoalMinutesCalculator;
import use_case.view_study_history.StudyHistoryEntry;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class StudyAchievementPersistenceTest {
    @Test
    void milestoneEarnedTodayIsStillShownAfterDeletingGoal() {
        LocalDate today = LocalDate.of(2026, 11, 29);
        InMemoryStudyGoalDataAccessObject goals = new InMemoryStudyGoalDataAccessObject();
        InMemoryStudyStreakDataAccessObject streaks = new InMemoryStudyStreakDataAccessObject();
        InMemoryStudySessionDataAccessObject sessions = new InMemoryStudySessionDataAccessObject();
        goals.save(new StudyGoal(GoalType.DAILY, 20));
        streaks.saveFinalizedResult(new DailyStudyGoalResult(today.minusDays(2), 20, 20));
        streaks.saveFinalizedResult(new DailyStudyGoalResult(today.minusDays(1), 20, 20));
        sessions.addSession(new StudyHistoryEntry(today.atTime(9, 0), 20, "Coffee"));

        Set<Integer> persisted = new HashSet<>();
        StudyAchievementDataAccessInterface achievements = new StudyAchievementDataAccessInterface() {
            @Override
            public void recordAchievements(Set<Integer> milestones) {
                persisted.addAll(milestones);
            }

            @Override
            public Set<Integer> getUnlockedAchievements() {
                return Set.copyOf(persisted);
            }
        };
        StudyGoalMinutesCalculator minutes = new StudyGoalMinutesCalculator(sessions);
        StudyStreakViewModel viewModel = new StudyStreakViewModel();
        new StudyStreakInteractor(streaks, goals, minutes, new StudyStreakCalculator(),
                new StudyStreakPresenter(viewModel), null, achievements).execute(today);

        assertEquals(Set.of(3), persisted);
        assertTrue(viewModel.getState().isAchievementUnlocked(3));

        goals.deleteGoal(GoalType.DAILY);
        StudyStreakViewModel reopened = new StudyStreakViewModel();
        new StudyStreakInteractor(streaks, goals, minutes, new StudyStreakCalculator(),
                new StudyStreakPresenter(reopened), null, achievements).execute(today);

        assertEquals(2, reopened.getState().getLongestStreak());
        assertTrue(reopened.getState().isAchievementUnlocked(3));
        assertFalse(reopened.getState().isAchievementUnlocked(7));
    }

    @Test
    void untrustedMinutesCannotFinalizeOrUnlockButExistingStreaksAndBadgesLoad() {
        LocalDate today = LocalDate.of(2026, 11, 29);
        InMemoryStudyGoalDataAccessObject goals = new InMemoryStudyGoalDataAccessObject();
        InMemoryStudySessionDataAccessObject sessions = new InMemoryStudySessionDataAccessObject();
        InMemoryStudyStreakDataAccessObject streaks = new InMemoryStudyStreakDataAccessObject();
        var history = new data_access.InMemoryDailyGoalTargetHistoryDataAccessObject();
        history.recordTargetChange(today.minusDays(4), 20);
        goals.save(new StudyGoal(GoalType.DAILY, 20));
        sessions.addSession(new StudyHistoryEntry(today.atTime(9, 0), 50, "Coffee"));
        streaks.saveFinalizedResult(new DailyStudyGoalResult(today.minusDays(2), 20, 20));
        streaks.saveFinalizedResult(new DailyStudyGoalResult(today.minusDays(1), 20, 20));
        StudyStreakViewModel view = new StudyStreakViewModel();
        StudyAchievementDataAccessInterface achievements = new StudyAchievementDataAccessInterface() {
            @Override
            public void recordAchievements(Set<Integer> milestones) {
                fail("Untrusted sessions must never award achievements");
            }

            @Override
            public Set<Integer> getUnlockedAchievements() {
                return Set.of(7);
            }
        };

        new StudyStreakInteractor(streaks, goals, new StudyGoalMinutesCalculator(sessions),
                new StudyStreakCalculator(), new StudyStreakPresenter(view), history, achievements, false)
                .execute(today);
        assertEquals(2, streaks.getFinalizedResults().size());
        assertEquals(2, view.getState().getCurrentStreak());
        assertEquals(2, view.getState().getLongestStreak());
        assertFalse(view.getState().isAchievementUnlocked(3));
        assertTrue(view.getState().isAchievementUnlocked(7));
    }
}
