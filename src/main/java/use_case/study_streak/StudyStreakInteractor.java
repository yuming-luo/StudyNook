package use_case.study_streak;

import entity.DailyStudyGoalResult;
import entity.GoalType;
import entity.StudyGoal;
import entity.StudyStreak;

import use_case.set_study_goal.SetStudyGoalDataAccessInterface;
import use_case.study_goal_progress.StudyGoalMinutesCalculator;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

/**
 * Interactor for retrieving daily study streak information.
 */
public class StudyStreakInteractor implements StudyStreakInputBoundary {

    private final StudyStreakDataAccessInterface streakDataAccess;
    private final SetStudyGoalDataAccessInterface goalDataAccess;
    private final StudyGoalMinutesCalculator minutesCalculator;
    private final StudyStreakCalculator streakCalculator;
    private final StudyStreakOutputBoundary outputBoundary;

    private static final Set<Integer> MILESTONES = Set.of(3, 7, 30, 180, 365);

    private final StudyTargetHistoryReader targetHistoryDao;
    private final boolean sessionDataTrustworthy;
    private final StudyAchievementDataAccessInterface achievementDao;

    /**
     * Existing constructor retained for compatibility with tests.
     */
    public StudyStreakInteractor(
            StudyStreakDataAccessInterface streakDataAccess,
            SetStudyGoalDataAccessInterface goalDataAccess,
            StudyGoalMinutesCalculator minutesCalculator,
            StudyStreakCalculator streakCalculator,
            StudyStreakOutputBoundary outputBoundary) {

        this(streakDataAccess, goalDataAccess, minutesCalculator,
                streakCalculator, outputBoundary, null);
    }

    /**
     * Constructor with historical daily goal tracking.
     */
    public StudyStreakInteractor(
            StudyStreakDataAccessInterface streakDataAccess,
            SetStudyGoalDataAccessInterface goalDataAccess,
            StudyGoalMinutesCalculator minutesCalculator,
            StudyStreakCalculator streakCalculator,
            StudyStreakOutputBoundary outputBoundary,
            StudyTargetHistoryReader targetHistoryDao) {
        this(streakDataAccess, goalDataAccess, minutesCalculator, streakCalculator,
                outputBoundary, targetHistoryDao, null);
    }

    public StudyStreakInteractor(
            StudyStreakDataAccessInterface streakDataAccess,
            SetStudyGoalDataAccessInterface goalDataAccess,
            StudyGoalMinutesCalculator minutesCalculator,
            StudyStreakCalculator streakCalculator,
            StudyStreakOutputBoundary outputBoundary,
            StudyTargetHistoryReader targetHistoryDao,
            StudyAchievementDataAccessInterface achievementDao) {
        this(streakDataAccess, goalDataAccess, minutesCalculator, streakCalculator,
                outputBoundary, targetHistoryDao, achievementDao, true);
    }

    /** Disables accrual when the session store cannot provide authoritative study minutes. */
    public StudyStreakInteractor(
            StudyStreakDataAccessInterface streakDataAccess,
            SetStudyGoalDataAccessInterface goalDataAccess,
            StudyGoalMinutesCalculator minutesCalculator,
            StudyStreakCalculator streakCalculator,
            StudyStreakOutputBoundary outputBoundary,
            StudyTargetHistoryReader targetHistoryDao,
            StudyAchievementDataAccessInterface achievementDao,
            boolean sessionDataTrustworthy) {

        if (streakDataAccess == null || goalDataAccess == null
                || minutesCalculator == null || streakCalculator == null
                || outputBoundary == null) {
            throw new IllegalArgumentException(
                    "Interactor dependencies cannot be null");
        }

        this.streakDataAccess = streakDataAccess;
        this.goalDataAccess = goalDataAccess;
        this.minutesCalculator = minutesCalculator;
        this.streakCalculator = streakCalculator;
        this.outputBoundary = outputBoundary;
        this.targetHistoryDao = targetHistoryDao;
        this.achievementDao = achievementDao;
        this.sessionDataTrustworthy = sessionDataTrustworthy;
    }

    @Override
    public void execute(LocalDate referenceDate) {
        if (referenceDate == null) {
            throw new IllegalArgumentException(
                    "Reference date cannot be null");
        }

        // Finalize completed days before calculating streaks.
        if (sessionDataTrustworthy) {
            finalizePastDays(referenceDate);
        }

        // Retrieve the currently saved daily goal.
        StudyGoal dailyGoal = sessionDataTrustworthy ? goalDataAccess.getGoal(GoalType.DAILY) : null;

        boolean todayGoalMet = false;

        if (dailyGoal != null) {
            int completedMinutes = minutesCalculator.getCompletedMinutes(
                    GoalType.DAILY, referenceDate);

            todayGoalMet =
                    completedMinutes >= dailyGoal.getTargetMinutes();
        }

        // Calculate streaks using finalized historical results.
        StudyStreak streak = streakCalculator.calculate(
                streakDataAccess.getFinalizedResults(),
                referenceDate,
                todayGoalMet);

        Set<Integer> unlocked = new HashSet<>();
        for (int milestone : MILESTONES) {
            if (streak.getLongestStreak() >= milestone) {
                unlocked.add(milestone);
            }
        }
        if (achievementDao != null) {
            if (sessionDataTrustworthy && !unlocked.isEmpty()) {
                achievementDao.recordAchievements(unlocked);
            }
            unlocked.addAll(achievementDao.getUnlockedAchievements());
        }

        // Send the calculated values to the Presenter.
        StudyStreakOutputData outputData = new StudyStreakOutputData(
                streak.getCurrentStreak(),
                streak.getLongestStreak(), unlocked);

        outputBoundary.presentStreak(outputData);
    }

    /**
     * Records results for completed days that have not been finalized.
     *
     * @param referenceDate the current date
     */
    private void finalizePastDays(LocalDate referenceDate) {
        // Historical tracking is optional for older tests.
        if (targetHistoryDao == null) {
            return;
        }

        LocalDate firstDate = targetHistoryDao.getFirstRecordedDate();

        if (firstDate == null) {
            return;
        }

        Set<LocalDate> finalizedDates = new HashSet<>();

        for (DailyStudyGoalResult result :
                streakDataAccess.getFinalizedResults()) {
            finalizedDates.add(result.getDate());
        }

        // Finalize past days only, never the current day.
        for (LocalDate date = firstDate;
             date.isBefore(referenceDate);
             date = date.plusDays(1)) {

            if (finalizedDates.contains(date)) {
                continue;
            }

            Integer target = targetHistoryDao.getTargetForDate(date);

            // Skip days without an active DAILY goal.
            if (target == null) {
                continue;
            }

            int completedMinutes = minutesCalculator.getCompletedMinutes(
                    GoalType.DAILY, date);

            DailyStudyGoalResult result = new DailyStudyGoalResult(
                    date, target, completedMinutes);

            streakDataAccess.saveFinalizedResult(result);
            finalizedDates.add(date);
        }
    }
}
