package use_case.study_streak;

import entity.DailyStudyGoalResult;
import entity.StudyStreak;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Calculates study streaks from historical daily goal results.
 */
public class StudyStreakCalculator {

    /**
     * Calculates the current and longest study streaks.
     *
     * @param pastResults finalized results from days before today
     * @param today the current date
     * @param todayGoalMet whether today's daily goal has been met
     * @return the calculated study streak
     */
    public StudyStreak calculate(
            List<DailyStudyGoalResult> pastResults,
            LocalDate today,
            boolean todayGoalMet) {

        if (pastResults == null || today == null) {
            throw new IllegalArgumentException(
                    "Results and date cannot be null");
        }

        List<DailyStudyGoalResult> sortedResults =
                new ArrayList<>(pastResults);

        for (DailyStudyGoalResult result : sortedResults) {
            if (result == null
                    || !result.getDate().isBefore(today)) {
                throw new IllegalArgumentException(
                        "Past results must be before today");
            }
        }

        sortedResults.sort(
                Comparator.comparing(DailyStudyGoalResult::getDate));

        int consecutiveDays = 0;
        int longestStreak = 0;
        LocalDate previousDate = null;

        for (DailyStudyGoalResult result : sortedResults) {
            LocalDate date = result.getDate();

            if (previousDate != null) {
                if (date.equals(previousDate)) {
                    throw new IllegalArgumentException(
                            "Duplicate daily result");
                }

                if (!date.equals(previousDate.plusDays(1))) {
                    consecutiveDays = 0;
                }
            }

            if (result.isGoalMet()) {
                consecutiveDays++;
            }
            else {
                consecutiveDays = 0;
            }

            longestStreak = Math.max(
                    longestStreak, consecutiveDays);

            previousDate = date;
        }

        int currentStreak = 0;

        // Yesterday must be successful for its streak to remain active.
        if (previousDate != null
                && previousDate.equals(today.minusDays(1))) {
            currentStreak = consecutiveDays;
        }

        // Today's successful goal extends the active streak.
        if (todayGoalMet) {
            currentStreak++;
        }

        longestStreak = Math.max(
                longestStreak, currentStreak);

        return new StudyStreak(currentStreak, longestStreak);
    }
}
