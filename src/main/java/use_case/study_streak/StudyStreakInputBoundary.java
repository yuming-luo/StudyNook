package use_case.study_streak;

import java.time.LocalDate;

/**
 * Input boundary for retrieving study streak information.
 */
public interface StudyStreakInputBoundary {

    /**
     * Calculates study streak information for a reference date.
     *
     * @param referenceDate the date to calculate streaks for
     */
    void execute(LocalDate referenceDate);
}
