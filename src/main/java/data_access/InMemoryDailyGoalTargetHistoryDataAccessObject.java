package data_access;

import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;

import use_case.study_streak.DailyGoalTargetHistoryDataAccessInterface;

/**
 * In-memory storage for historical daily study goal targets.
 */
public class InMemoryDailyGoalTargetHistoryDataAccessObject
        implements DailyGoalTargetHistoryDataAccessInterface {

    private final TreeMap<LocalDate, Integer> targetChanges =
            new TreeMap<>();

    /**
     * Records a new target effective on the specified date.
     * A null target represents deletion of the daily goal.
     *
     * @param effectiveDate the date the change takes effect
     * @param targetMinutes the target, or null if deleted
     */
    @Override
    public void recordTargetChange(
            LocalDate effectiveDate,
            Integer targetMinutes) {

        if (effectiveDate == null) {
            throw new IllegalArgumentException(
                    "Effective date cannot be null");
        }

        if (targetMinutes != null && targetMinutes <= 0) {
            throw new IllegalArgumentException(
                    "Target minutes must be positive");
        }

        targetChanges.put(effectiveDate, targetMinutes);
    }

    /**
     * Retrieves the target active on the given date.
     *
     * @param date the date to look up
     * @return the active target, or null if no goal existed
     */
    @Override
    public Integer getTargetForDate(LocalDate date) {
        if (date == null) {
            throw new IllegalArgumentException(
                    "Date cannot be null");
        }

        Map.Entry<LocalDate, Integer> entry =
                targetChanges.floorEntry(date);

        if (entry == null) {
            return null;
        }

        return entry.getValue();
    }

    /**
     * Returns the earliest recorded target-change date.
     *
     * @return the first date, or null if empty
     */
    @Override
    public LocalDate getFirstRecordedDate() {
        if (targetChanges.isEmpty()) {
            return null;
        }

        return targetChanges.firstKey();
    }
}
