package use_case.study_goal_progress;

import entity.GoalType;
import java.time.LocalDate;

/**
 * Input boundary for displaying study goal progress.
 */
public interface StudyGoalProgressInputBoundary {

    /**
     * Retrieves and calculates progress for a study goal.
     *
     * @param goalType the DAILY or WEEKLY goal type
     * @param referenceDate the date for calculating progress
     */
    void execute(GoalType goalType, LocalDate referenceDate);
}
