package entity;

/**
 * Represents a student's current and longest study streak.
 */
public class StudyStreak {

    private final int currentStreak;
    private final int longestStreak;

    public StudyStreak(int currentStreak, int longestStreak) {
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
    }

    public int getCurrentStreak() {
        return currentStreak;
    }

    public int getLongestStreak() {
        return longestStreak;
    }
}
