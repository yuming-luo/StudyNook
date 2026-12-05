package interface_adapter.study_goal_progress;

import entity.GoalType;
import org.junit.jupiter.api.Test;
import use_case.study_goal_progress.StudyGoalProgressOutputData;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the Study Goal Progress Presenter.
 */
class StudyGoalProgressPresenterTest {

    @Test
    void missingGoalUpdatesViewModelAndNotifiesListener() {
        // Create the ViewModel and Presenter.
        StudyGoalProgressViewModel viewModel =
                new StudyGoalProgressViewModel();

        StudyGoalProgressPresenter presenter =
                new StudyGoalProgressPresenter(viewModel);

        // Count how many times listeners are notified.
        int[] notificationCount = {0};

        viewModel.addPropertyChangeListener(event -> {
            if ("state".equals(event.getPropertyName())) {
                notificationCount[0]++;
            }
        });

        // Simulate the interactor's output for a missing goal.
        StudyGoalProgressOutputData outputData =
                new StudyGoalProgressOutputData(
                        GoalType.DAILY,
                        false,
                        0,
                        0,
                        0.0,
                        false
                );

        // Execute the presenter.
        presenter.presentProgress(outputData);

        // Retrieve the resulting state.
        StudyGoalProgressState state = viewModel.getState();

        // Verify the state and notification.
        assertNotNull(state);
        assertEquals(GoalType.DAILY, state.getGoalType());
        assertFalse(state.isGoalExists());
        assertEquals(0, state.getTargetMinutes());
        assertEquals(0, state.getCompletedMinutes());
        assertEquals(0.0, state.getProgressPercentage(), 0.001);
        assertFalse(state.isGoalMet());
        assertEquals("No DAILY study goal set.", state.getMessage());
        assertEquals(1, notificationCount[0]);
    }

    @Test
    void inProgressGoalDisplaysRemainingMinutes() {
        StudyGoalProgressViewModel viewModel =
                new StudyGoalProgressViewModel();

        StudyGoalProgressPresenter presenter =
                new StudyGoalProgressPresenter(viewModel);

        // Simulate the interactor's calculated output.
        StudyGoalProgressOutputData outputData =
                new StudyGoalProgressOutputData(
                        GoalType.DAILY,
                        true,
                        120,
                        90,
                        75.0,
                        false
                );

        presenter.presentProgress(outputData);

        StudyGoalProgressState state = viewModel.getState();

        assertNotNull(state);
        assertEquals(GoalType.DAILY, state.getGoalType());
        assertTrue(state.isGoalExists());
        assertEquals(120, state.getTargetMinutes());
        assertEquals(90, state.getCompletedMinutes());
        assertEquals(75.0, state.getProgressPercentage(), 0.001);
        assertFalse(state.isGoalMet());
        assertEquals("30 minutes remaining.", state.getMessage());
    }

    @Test
    void oneRemainingMinuteUsesSingular() {
        StudyGoalProgressViewModel viewModel = new StudyGoalProgressViewModel();
        new StudyGoalProgressPresenter(viewModel).presentProgress(
                new StudyGoalProgressOutputData(GoalType.WEEKLY, true, 2, 1, 50.0, false));

        assertEquals("1 minute remaining.", viewModel.getState().getMessage());
    }

    @Test
    void completedGoalDisplaysGoalMetMessage() {
        StudyGoalProgressViewModel viewModel =
                new StudyGoalProgressViewModel();

        StudyGoalProgressPresenter presenter =
                new StudyGoalProgressPresenter(viewModel);

        // Simulate an exceeded daily goal.
        StudyGoalProgressOutputData outputData =
                new StudyGoalProgressOutputData(
                        GoalType.DAILY,
                        true,
                        120,
                        150,
                        125.0,
                        true
                );

        presenter.presentProgress(outputData);

        StudyGoalProgressState state = viewModel.getState();

        assertNotNull(state);
        assertEquals(GoalType.DAILY, state.getGoalType());
        assertTrue(state.isGoalExists());
        assertEquals(120, state.getTargetMinutes());
        assertEquals(150, state.getCompletedMinutes());
        assertEquals(125.0, state.getProgressPercentage(), 0.001);
        assertTrue(state.isGoalMet());
        assertEquals("Goal met!", state.getMessage());
    }
}
