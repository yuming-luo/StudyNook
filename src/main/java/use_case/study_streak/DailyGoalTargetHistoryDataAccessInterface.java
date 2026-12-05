package use_case.study_streak;

import java.time.LocalDate;

/**
 * Stores changes to daily study goal targets over time.
 */
public interface DailyGoalTargetHistoryDataAccessInterface extends StudyTargetHistoryReader {

    /**
     * Records a daily goal change effective on a given date.
     *
     * A null target means the daily goal was deleted.
     *
     * @param effectiveDate the date the change takes effect
     * @param targetMinutes the new target, or null if deleted
     */
    void recordTargetChange(
            LocalDate effectiveDate,
            Integer targetMinutes);

}
