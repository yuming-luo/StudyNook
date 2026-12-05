package interface_adapter.study_goal_progress;

import use_case.study_goal_progress.StudyGoalProgressOutputBoundary;
import use_case.study_goal_progress.StudyGoalProgressOutputData;

/**
 * Presenter for displaying study goal progress.
 */
public class StudyGoalProgressPresenter
        implements StudyGoalProgressOutputBoundary {

    private final StudyGoalProgressViewModel viewModel;

    /**
     * Constructs the presenter.
     *
     * @param viewModel the study goal progress view model
     */
    public StudyGoalProgressPresenter(
            StudyGoalProgressViewModel viewModel) {

        if (viewModel == null) {
            throw new IllegalArgumentException(
                    "View model cannot be null");
        }

        this.viewModel = viewModel;
    }

    /**
     * Prepares progress information for the GUI.
     *
     * @param outputData the calculated study goal progress
     */
    @Override
    public void presentProgress(
            StudyGoalProgressOutputData outputData) {

        if (outputData == null) {
            throw new IllegalArgumentException(
                    "Output data cannot be null");
        }

        String message;

        if (!outputData.isGoalExists()) {
            message = "No " + outputData.getGoalType()
                    + " study goal set.";
        } else if (outputData.isGoalMet()) {
            message = "Goal met!";
        } else {
            int remainingMinutes = outputData.getTargetMinutes()
                    - outputData.getCompletedMinutes();

            message = remainingMinutes
                    + (remainingMinutes == 1 ? " minute remaining." : " minutes remaining.");
        }

        StudyGoalProgressState newState =
                new StudyGoalProgressState(
                        outputData.getGoalType(),
                        outputData.isGoalExists(),
                        outputData.getTargetMinutes(),
                        outputData.getCompletedMinutes(),
                        outputData.getProgressPercentage(),
                        outputData.isGoalMet(),
                        message);

        viewModel.setState(newState);
        viewModel.firePropertyChanged();
    }
}
