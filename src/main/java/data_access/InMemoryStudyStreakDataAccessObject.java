package data_access;

import entity.DailyStudyGoalResult;
import use_case.study_streak.StudyStreakDataAccessInterface;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * In-memory data access object for finalized daily study goal results.
 */
public class InMemoryStudyStreakDataAccessObject
        implements StudyStreakDataAccessInterface {

    private final Map<LocalDate, DailyStudyGoalResult> results =
            new HashMap<>();

    /**
     * Saves a finalized daily result.
     * Prevents overwriting previously finalized days.
     *
     * @param result the daily result to save
     */
    @Override
    public void saveFinalizedResult(DailyStudyGoalResult result) {
        if (result == null) {
            throw new IllegalArgumentException(
                    "Daily result cannot be null");
        }

        if (results.containsKey(result.getDate())) {
            throw new IllegalArgumentException(
                    "A finalized result already exists for this date");
        }

        results.put(result.getDate(), result);
    }

    /**
     * Returns all finalized daily results.
     *
     * @return a copy of the stored results
     */
    @Override
    public List<DailyStudyGoalResult> getFinalizedResults() {
        return new ArrayList<>(results.values());
    }
}
