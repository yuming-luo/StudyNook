package use_case.study_streak;

import entity.DailyStudyGoalResult;

import java.util.List;

/**
 * Data access interface for finalized daily study goal results.
 */
public interface StudyStreakDataAccessInterface {

    /**
     * Saves a finalized daily study goal result.
     *
     * @param result the finalized daily result
     */
    void saveFinalizedResult(DailyStudyGoalResult result);

    /**
     * Retrieves all finalized daily goal results.
     *
     * @return the historical daily results
     */
    List<DailyStudyGoalResult> getFinalizedResults();
}
