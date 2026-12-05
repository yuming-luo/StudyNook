package interface_adapter.study_streak;

import use_case.study_streak.StudyStreakOutputBoundary;
import use_case.study_streak.StudyStreakOutputData;

/**
 * Presenter for displaying study streak information.
 */
public class StudyStreakPresenter
        implements StudyStreakOutputBoundary {

    private final StudyStreakViewModel viewModel;

    /**
     * Creates the Study Streak Presenter.
     *
     * @param viewModel the view model to update
     */
    public StudyStreakPresenter(StudyStreakViewModel viewModel) {
        if (viewModel == null) {
            throw new IllegalArgumentException(
                    "Study streak view model cannot be null");
        }

        this.viewModel = viewModel;
    }

    /**
     * Converts study streak output data into GUI state.
     *
     * @param outputData the calculated streak information
     */
    @Override
    public void presentStreak(StudyStreakOutputData outputData) {
        if (outputData == null) {
            throw new IllegalArgumentException(
                    "Study streak output data cannot be null");
        }

        StudyStreakState state = new StudyStreakState(
                outputData.getCurrentStreak(),
                outputData.getLongestStreak(),
                outputData.getUnlockedAchievements());

        viewModel.setState(state);
    }
}
