package use_case.study_streak;

/**
 * Output boundary for presenting study streak information.
 */
public interface StudyStreakOutputBoundary {

    /**
     * Presents the calculated streak information.
     *
     * @param outputData the calculated streak results
     */
    void presentStreak(StudyStreakOutputData outputData);
}
