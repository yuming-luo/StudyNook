package use_case.study_goal_progress;

/**
 * Output boundary for displaying study goal progress.
 */
public interface StudyGoalProgressOutputBoundary {

    /**
     * Presents the calculated study goal progress.
     *
     * @param outputData the progress information to display
     */
    void presentProgress(StudyGoalProgressOutputData outputData);
}