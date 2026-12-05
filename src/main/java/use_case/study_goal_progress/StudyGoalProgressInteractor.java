package use_case.study_goal_progress;

import entity.GoalType;
import entity.StudyGoal;
import entity.StudyGoalProgress;
import java.time.LocalDate;
import use_case.set_study_goal.SetStudyGoalDataAccessInterface;

/**
 * Interactor for retrieving and calculating study goal progress.
 */
public class StudyGoalProgressInteractor
        implements StudyGoalProgressInputBoundary {

    private final SetStudyGoalDataAccessInterface goalDataAccess;
    private final StudyGoalMinutesCalculator minutesCalculator;
    private final StudyGoalProgressOutputBoundary presenter;

    /**
     * Constructs the study goal progress interactor.
     *
     * @param goalDataAccess data access for saved study goals
     * @param minutesCalculator calculator for completed study minutes
     * @param presenter output boundary for displaying progress
     */
    public StudyGoalProgressInteractor(
            SetStudyGoalDataAccessInterface goalDataAccess,
            StudyGoalMinutesCalculator minutesCalculator,
            StudyGoalProgressOutputBoundary presenter) {

        if (goalDataAccess == null
                || minutesCalculator == null
                || presenter == null) {
            throw new IllegalArgumentException(
                    "Dependencies cannot be null");
        }

        this.goalDataAccess = goalDataAccess;
        this.minutesCalculator = minutesCalculator;
        this.presenter = presenter;
    }

    /**
     * Retrieves and calculates progress for a study goal.
     *
     * @param goalType DAILY or WEEKLY
     * @param referenceDate date within the goal period
     */
    @Override
    public void execute(GoalType goalType, LocalDate referenceDate) {

        if (goalType == null || referenceDate == null) {
            throw new IllegalArgumentException(
                    "Goal type and reference date cannot be null");
        }

        StudyGoal goal = goalDataAccess.getGoal(goalType);

        // Handle the case where no goal has been saved.
        if (goal == null) {
            StudyGoalProgressOutputData outputData =
                    new StudyGoalProgressOutputData(
                            goalType, false, 0, 0, 0.0, false);

            presenter.presentProgress(outputData);
            return;
        }

        // Retrieve completed study minutes for the selected period.
        int completedMinutes = minutesCalculator.getCompletedMinutes(
                goalType, referenceDate);

        // Reuse the existing entity to calculate progress.
        StudyGoalProgress progress =
                new StudyGoalProgress(goal, completedMinutes);

        // Prepare the results for the presenter.
        StudyGoalProgressOutputData outputData =
                new StudyGoalProgressOutputData(
                        goalType,
                        true,
                        goal.getTargetMinutes(),
                        completedMinutes,
                        progress.getProgressPercentage(),
                        progress.isGoalMet());

        presenter.presentProgress(outputData);
    }
}
