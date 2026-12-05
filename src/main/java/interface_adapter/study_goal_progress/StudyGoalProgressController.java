package interface_adapter.study_goal_progress;

import entity.GoalType;
import java.time.LocalDate;
import use_case.study_goal_progress.StudyGoalProgressInputBoundary;

/**
 * Controller for requesting study goal progress.
 */
public class StudyGoalProgressController {

    private final StudyGoalProgressInputBoundary interactor;

    /**
     * Constructs the study goal progress controller.
     *
     * @param interactor input boundary for study goal progress
     */
    public StudyGoalProgressController(
            StudyGoalProgressInputBoundary interactor) {

        if (interactor == null) {
            throw new IllegalArgumentException(
                    "Interactor cannot be null");
        }

        this.interactor = interactor;
    }

    /**
     * Requests progress for a daily or weekly study goal.
     *
     * @param goalType DAILY or WEEKLY
     * @param referenceDate date within the goal period
     */
    public void execute(GoalType goalType, LocalDate referenceDate) {
        interactor.execute(goalType, referenceDate);
    }
}
