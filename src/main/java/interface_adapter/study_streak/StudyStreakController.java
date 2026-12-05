package interface_adapter.study_streak;

import java.time.LocalDate;

import use_case.study_streak.StudyStreakInputBoundary;

/**
 * Controller for retrieving study streak information.
 */
public class StudyStreakController {

    private final StudyStreakInputBoundary interactor;

    /**
     * Creates the Study Streak Controller.
     *
     * @param interactor the study streak input boundary
     */
    public StudyStreakController(StudyStreakInputBoundary interactor) {
        if (interactor == null) {
            throw new IllegalArgumentException(
                    "Study streak input boundary cannot be null");
        }

        this.interactor = interactor;
    }

    /**
     * Requests streak information for the specified date.
     *
     * @param referenceDate the date used to calculate streaks
     */
    public void execute(LocalDate referenceDate) {
        interactor.execute(referenceDate);
    }
}
