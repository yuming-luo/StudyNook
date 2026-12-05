package use_case.study_streak;

import data_access.InMemoryDailyGoalTargetHistoryDataAccessObject;
import data_access.InMemoryStudyGoalDataAccessObject;
import data_access.InMemoryStudySessionDataAccessObject;
import data_access.InMemoryStudyStreakDataAccessObject;

import entity.GoalType;

import interface_adapter.delete_study_goal.DeleteStudyGoalController;
import interface_adapter.delete_study_goal.DeleteStudyGoalPresenter;
import interface_adapter.set_study_goal.SetStudyGoalController;
import interface_adapter.set_study_goal.SetStudyGoalPresenter;
import interface_adapter.set_study_goal.SetStudyGoalViewModel;
import interface_adapter.study_streak.StudyStreakController;
import interface_adapter.study_streak.StudyStreakPresenter;
import interface_adapter.study_streak.StudyStreakViewModel;

import org.junit.jupiter.api.Test;

import use_case.delete_study_goal.DeleteStudyGoalInteractor;
import use_case.set_study_goal.SetStudyGoalInteractor;
import use_case.study_goal_progress.StudyGoalMinutesCalculator;
import use_case.view_study_history.StudyHistoryEntry;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class StudyStreakWorkflowIntegrationTest {

    @Test
    void savingEditingAndDeletingDailyGoalUpdatesStreak() {
        LocalDate today = LocalDate.now();

        // Shared in-memory data access objects.
        InMemoryStudyGoalDataAccessObject goalDao =
                new InMemoryStudyGoalDataAccessObject();

        InMemoryStudySessionDataAccessObject sessionDao =
                new InMemoryStudySessionDataAccessObject();

        InMemoryStudyStreakDataAccessObject streakDao =
                new InMemoryStudyStreakDataAccessObject();

        InMemoryDailyGoalTargetHistoryDataAccessObject targetHistoryDao =
                new InMemoryDailyGoalTargetHistoryDataAccessObject();

        // Save Goal components.
        SetStudyGoalViewModel goalViewModel =
                new SetStudyGoalViewModel();

        SetStudyGoalController saveController =
                new SetStudyGoalController(
                        new SetStudyGoalInteractor(
                                goalDao,
                                new SetStudyGoalPresenter(goalViewModel),
                                targetHistoryDao));

        // Delete Goal components.
        DeleteStudyGoalController deleteController =
                new DeleteStudyGoalController(
                        new DeleteStudyGoalInteractor(
                                goalDao,
                                new DeleteStudyGoalPresenter(goalViewModel),
                                targetHistoryDao));

        // Study Streak components.
        StudyStreakViewModel streakViewModel =
                new StudyStreakViewModel();

        StudyStreakController streakController =
                new StudyStreakController(
                        new StudyStreakInteractor(
                                streakDao,
                                goalDao,
                                new StudyGoalMinutesCalculator(sessionDao),
                                new StudyStreakCalculator(),
                                new StudyStreakPresenter(streakViewModel),
                                targetHistoryDao));

        // The student has studied 75 minutes today.
        sessionDao.addSession(new StudyHistoryEntry(
                today.atTime(9, 0), 75, "Coffee"));

        // Save a goal of 100 minutes.
        saveController.execute(GoalType.DAILY, 100);
        streakController.execute(today);

        assertEquals(0,
                streakViewModel.getState().getCurrentStreak());

        assertEquals(100,
                targetHistoryDao.getTargetForDate(today));

        // Edit today's goal to 60 minutes.
        saveController.execute(GoalType.DAILY, 60);
        streakController.execute(today);

        assertEquals(1,
                streakViewModel.getState().getCurrentStreak());

        assertEquals(60,
                targetHistoryDao.getTargetForDate(today));

        // Delete the daily goal.
        deleteController.execute(GoalType.DAILY);
        streakController.execute(today);

        assertNull(targetHistoryDao.getTargetForDate(today));

        assertEquals(0,
                streakViewModel.getState().getCurrentStreak());

        // Today must never be finalized before it ends.
        assertTrue(streakDao.getFinalizedResults().isEmpty());
    }
}
