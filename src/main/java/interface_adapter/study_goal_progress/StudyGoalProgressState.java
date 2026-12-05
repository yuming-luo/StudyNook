package interface_adapter.study_goal_progress;

import entity.GoalType;

/**
 * Represents the information displayed in the study goal progress GUI.
 */
public class StudyGoalProgressState {

    private final GoalType goalType;
    private final boolean goalExists;
    private final int targetMinutes;
    private final int completedMinutes;
    private final double progressPercentage;
    private final boolean goalMet;
    private final String message;

    /**
     * Creates the state displayed on the Study Goal screen.
     *
     * @param goalType the daily or weekly goal type
     * @param goalExists whether a goal is saved for that type
     * @param targetMinutes the saved target in minutes
     * @param completedMinutes the study minutes counted for the goal period
     * @param progressPercentage the percentage of the target completed
     * @param goalMet whether the completed minutes meet the target
     * @param message the status message to display
     */
    public StudyGoalProgressState(
            GoalType goalType,
            boolean goalExists,
            int targetMinutes,
            int completedMinutes,
            double progressPercentage,
            boolean goalMet,
            String message) {

        this.goalType = goalType;
        this.goalExists = goalExists;
        this.targetMinutes = targetMinutes;
        this.completedMinutes = completedMinutes;
        this.progressPercentage = progressPercentage;
        this.goalMet = goalMet;
        this.message = message;
    }

    public GoalType getGoalType() {
        return goalType;
    }

    public boolean isGoalExists() {
        return goalExists;
    }

    public int getTargetMinutes() {
        return targetMinutes;
    }

    public int getCompletedMinutes() {
        return completedMinutes;
    }

    public double getProgressPercentage() {
        return progressPercentage;
    }

    public boolean isGoalMet() {
        return goalMet;
    }

    public String getMessage() {
        return message;
    }
}
