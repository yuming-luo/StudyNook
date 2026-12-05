package use_case.study_streak;

import entity.DailyStudyGoalResult;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public interface StudyStreakSnapshotReader {
    Snapshot refresh();

    final class Snapshot {
        final LocalDate today;
        final List<DailyStudyGoalResult> past;
        final boolean todayMet;
        final Set<Integer> achievements;

        public Snapshot(LocalDate today, List<DailyStudyGoalResult> past, boolean todayMet, Set<Integer> achievements) {
            this.today = today;
            this.past = List.copyOf(past);
            this.todayMet = todayMet;
            this.achievements = Set.copyOf(achievements);
        }
    }
}
