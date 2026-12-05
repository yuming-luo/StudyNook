package entity;

import java.time.LocalDate;

/**
 * Represents a finalized daily study goal result.
 * Preserves the goal target and completed minutes for a specific day.
 */
public class DailyStudyGoalResult {

    private final LocalDate date;
    private final int targetMinutes;
    private final int completedMinutes;

    /**
     * Creates a historical daily study goal result.
     *
     * @param date the study date
     * @param targetMinutes the goal target for that day
     * @param completedMinutes the study minutes completed that day
     */
    public DailyStudyGoalResult(LocalDate date,
                                int targetMinutes,
                                int completedMinutes) {

        if (date == null) {
            throw new IllegalArgumentException(
                    "Date cannot be null");
        }

        if (targetMinutes <= 0) {
            throw new IllegalArgumentException(
                    "Target minutes must be positive");
        }

        if (completedMinutes < 0) {
            throw new IllegalArgumentException(
                    "Completed minutes cannot be negative");
        }

        this.date = date;
        this.targetMinutes = targetMinutes;
        this.completedMinutes = completedMinutes;
    }

    /**
     * Returns the date of this daily result.
     */
    public LocalDate getDate() {
        return date;
    }

    /**
     * Returns the daily goal target in minutes.
     */
    public int getTargetMinutes() {
        return targetMinutes;
    }

    /**
     * Returns the completed study minutes for this day.
     */
    public int getCompletedMinutes() {
        return completedMinutes;
    }

    /**
     * Determines whether the daily goal was met.
     *
     * @return true if completed minutes meet or exceed the target
     */
    public boolean isGoalMet() {
        return completedMinutes >= targetMinutes;
    }
}
