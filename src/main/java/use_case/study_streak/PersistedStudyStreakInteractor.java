package use_case.study_streak;

import entity.StudyStreak;
import java.time.LocalDate;

/** Presents a streak from the server-derived daily results. */
public final class PersistedStudyStreakInteractor implements StudyStreakInputBoundary {
    private final StudyStreakSnapshotReader reader;
    private final StudyStreakCalculator calculator;
    private final StudyStreakOutputBoundary presenter;

    public PersistedStudyStreakInteractor(StudyStreakSnapshotReader reader, StudyStreakCalculator calculator,
                                          StudyStreakOutputBoundary presenter) {
        this.reader = reader;
        this.calculator = calculator;
        this.presenter = presenter;
    }

    @Override
    public void execute(LocalDate referenceDate) {
        StudyStreakSnapshotReader.Snapshot snapshot = reader.refresh();
        StudyStreak streak = calculator.calculate(snapshot.past, snapshot.today, snapshot.todayMet);
        presenter.presentStreak(new StudyStreakOutputData(streak.getCurrentStreak(),
                streak.getLongestStreak(), snapshot.achievements));
    }
}
