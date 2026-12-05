package use_case.study_streak;

import java.util.Set;

/**
 * Output data containing calculated study streak information.
 */
public class StudyStreakOutputData {

    private final int currentStreak;
    private final int longestStreak;
    private final Set<Integer> unlockedAchievements;

    public StudyStreakOutputData(int currentStreak,
                                 int longestStreak) {
        this(currentStreak, longestStreak, Set.of());
    }

    public StudyStreakOutputData(int currentStreak, int longestStreak, Set<Integer> unlockedAchievements) {
        if (currentStreak < 0 || longestStreak < 0) {
            throw new IllegalArgumentException(
                    "Streak counts cannot be negative");
        }

        if (currentStreak > longestStreak) {
            throw new IllegalArgumentException(
                    "Current streak cannot exceed longest streak");
        }

        this.currentStreak = currentStreak;
        this.longestStreak = longestStreak;
        this.unlockedAchievements = Set.copyOf(unlockedAchievements);
    }

    public int getCurrentStreak() {
        return currentStreak;
    }

    public Set<Integer> getUnlockedAchievements() {
        return unlockedAchievements;
    }

    public int getLongestStreak() {
        return longestStreak;
    }
}
