package use_case.study_goal_progress;

import data_access.InMemoryStudyGoalDataAccessObject;
import entity.GoalType;
import entity.StudyGoal;
import org.junit.jupiter.api.Test;
import use_case.view_study_history.StudyHistoryEntry;
import use_case.view_study_history.StudySessionDataAccessInterface;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StudyGoalProgressInteractorTest {

    @Test
    void dailyGoalCalculatesProgressCorrectly() {
        LocalDate today = LocalDate.of(2026, 11, 28);

        // Set up a daily study goal of 120 minutes.
        InMemoryStudyGoalDataAccessObject goalDao =
                new InMemoryStudyGoalDataAccessObject();

        goalDao.save(new StudyGoal(GoalType.DAILY, 120));

        // Fake study history for testing.
        StudySessionDataAccessInterface sessionDao =
                new StudySessionDataAccessInterface() {

                    @Override
                    public List<StudyHistoryEntry> getCompletedSessions() {
                        return List.of(
                                new StudyHistoryEntry(
                                        today.atTime(9, 0), 30, "Coffee"),
                                new StudyHistoryEntry(
                                        today.atTime(11, 0), 60, "Tea"),
                                new StudyHistoryEntry(
                                        today.minusDays(1).atTime(10, 0),
                                        40, "Water")
                        );
                    }

                    @Override
                    public void addSession(StudyHistoryEntry session) {
                        throw new UnsupportedOperationException();
                    }
                };

        StudyGoalMinutesCalculator calculator =
                new StudyGoalMinutesCalculator(sessionDao);

        // Capture the output sent to the presenter.
        StudyGoalProgressOutputData[] captured =
                new StudyGoalProgressOutputData[1];

        StudyGoalProgressOutputBoundary presenter =
                data -> captured[0] = data;

        StudyGoalProgressInteractor interactor =
                new StudyGoalProgressInteractor(
                        goalDao, calculator, presenter);

        // Execute the use case.
        interactor.execute(GoalType.DAILY, today);

        // Verify the calculated results.
        assertNotNull(captured[0]);
        assertEquals(GoalType.DAILY, captured[0].getGoalType());
        assertTrue(captured[0].isGoalExists());
        assertEquals(120, captured[0].getTargetMinutes());
        assertEquals(90, captured[0].getCompletedMinutes());
        assertEquals(75.0, captured[0].getProgressPercentage(), 0.001);
        assertFalse(captured[0].isGoalMet());
    }

    @Test
    void weeklyGoalCalculatesProgressCorrectly() {
        LocalDate referenceDate = LocalDate.of(2026, 11, 28);

        InMemoryStudyGoalDataAccessObject goalDao =
                new InMemoryStudyGoalDataAccessObject();

        goalDao.save(new StudyGoal(GoalType.WEEKLY, 600));

        StudySessionDataAccessInterface sessionDao =
                new StudySessionDataAccessInterface() {

                    @Override
                    public List<StudyHistoryEntry> getCompletedSessions() {
                        return List.of(
                                // Previous week: should not count.
                                new StudyHistoryEntry(
                                        LocalDate.of(2026, 11, 22)
                                                .atTime(10, 0),
                                        50, "Coffee"),

                                // Current week: should count.
                                new StudyHistoryEntry(
                                        LocalDate.of(2026, 11, 23)
                                                .atTime(9, 0),
                                        180, "Tea"),

                                new StudyHistoryEntry(
                                        LocalDate.of(2026, 11, 28)
                                                .atTime(14, 0),
                                        120, "Water"),

                                // Next week: should not count.
                                new StudyHistoryEntry(
                                        LocalDate.of(2026, 11, 30)
                                                .atTime(9, 0),
                                        90, "Coffee")
                        );
                    }

                    @Override
                    public void addSession(StudyHistoryEntry session) {
                        throw new UnsupportedOperationException();
                    }
                };

        StudyGoalMinutesCalculator calculator =
                new StudyGoalMinutesCalculator(sessionDao);

        StudyGoalProgressOutputData[] captured =
                new StudyGoalProgressOutputData[1];

        StudyGoalProgressOutputBoundary presenter =
                data -> captured[0] = data;

        StudyGoalProgressInteractor interactor =
                new StudyGoalProgressInteractor(
                        goalDao, calculator, presenter);

        interactor.execute(GoalType.WEEKLY, referenceDate);

        assertNotNull(captured[0]);
        assertEquals(GoalType.WEEKLY, captured[0].getGoalType());
        assertTrue(captured[0].isGoalExists());
        assertEquals(600, captured[0].getTargetMinutes());
        assertEquals(300, captured[0].getCompletedMinutes());
        assertEquals(50.0, captured[0].getProgressPercentage(), 0.001);
        assertFalse(captured[0].isGoalMet());
    }

    @Test
    void missingGoalReturnsNoProgress() {
        LocalDate date = LocalDate.of(2026, 11, 28);

        // Create the DAO without saving any goal.
        InMemoryStudyGoalDataAccessObject goalDao =
                new InMemoryStudyGoalDataAccessObject();

        StudySessionDataAccessInterface sessionDao =
                new StudySessionDataAccessInterface() {

                    @Override
                    public List<StudyHistoryEntry> getCompletedSessions() {
                        // This should never be called when no goal exists.
                        throw new AssertionError(
                                "Should not retrieve sessions without a goal");
                    }

                    @Override
                    public void addSession(StudyHistoryEntry session) {
                        throw new UnsupportedOperationException();
                    }
                };

        StudyGoalMinutesCalculator calculator =
                new StudyGoalMinutesCalculator(sessionDao);

        StudyGoalProgressOutputData[] captured =
                new StudyGoalProgressOutputData[1];

        StudyGoalProgressOutputBoundary presenter =
                data -> captured[0] = data;

        StudyGoalProgressInteractor interactor =
                new StudyGoalProgressInteractor(
                        goalDao, calculator, presenter);

        interactor.execute(GoalType.DAILY, date);

        assertNotNull(captured[0]);
        assertEquals(GoalType.DAILY, captured[0].getGoalType());
        assertFalse(captured[0].isGoalExists());
        assertEquals(0, captured[0].getTargetMinutes());
        assertEquals(0, captured[0].getCompletedMinutes());
        assertEquals(0.0, captured[0].getProgressPercentage(), 0.001);
        assertFalse(captured[0].isGoalMet());
    }

    @Test
    void exceededGoalReturnsCorrectProgress() {
        LocalDate date = LocalDate.of(2026, 11, 28);

        InMemoryStudyGoalDataAccessObject goalDao =
                new InMemoryStudyGoalDataAccessObject();

        goalDao.save(new StudyGoal(GoalType.DAILY, 120));

        StudySessionDataAccessInterface sessionDao =
                new StudySessionDataAccessInterface() {

                    @Override
                    public List<StudyHistoryEntry> getCompletedSessions() {
                        return List.of(
                                new StudyHistoryEntry(
                                        date.atTime(9, 0),
                                        90,
                                        "Coffee"),
                                new StudyHistoryEntry(
                                        date.atTime(13, 0),
                                        60,
                                        "Tea")
                        );
                    }

                    @Override
                    public void addSession(StudyHistoryEntry session) {
                        throw new UnsupportedOperationException();
                    }
                };

        StudyGoalMinutesCalculator calculator =
                new StudyGoalMinutesCalculator(sessionDao);

        StudyGoalProgressOutputData[] captured =
                new StudyGoalProgressOutputData[1];

        StudyGoalProgressOutputBoundary presenter =
                data -> captured[0] = data;

        StudyGoalProgressInteractor interactor =
                new StudyGoalProgressInteractor(
                        goalDao, calculator, presenter);

        interactor.execute(GoalType.DAILY, date);

        assertNotNull(captured[0]);
        assertEquals(GoalType.DAILY, captured[0].getGoalType());
        assertTrue(captured[0].isGoalExists());
        assertEquals(120, captured[0].getTargetMinutes());
        assertEquals(150, captured[0].getCompletedMinutes());
        assertEquals(125.0, captured[0].getProgressPercentage(), 0.001);
        assertTrue(captured[0].isGoalMet());
    }

    @Test
    void exactTargetCountsAsGoalMet() {
        LocalDate date = LocalDate.of(2026, 11, 28);

        InMemoryStudyGoalDataAccessObject goalDao =
                new InMemoryStudyGoalDataAccessObject();

        goalDao.save(new StudyGoal(GoalType.DAILY, 120));

        StudySessionDataAccessInterface sessionDao =
                new StudySessionDataAccessInterface() {

                    @Override
                    public List<StudyHistoryEntry> getCompletedSessions() {
                        return List.of(
                                new StudyHistoryEntry(
                                        date.atTime(9, 0), 70, "Coffee"),
                                new StudyHistoryEntry(
                                        date.atTime(13, 0), 50, "Tea")
                        );
                    }

                    @Override
                    public void addSession(StudyHistoryEntry session) {
                        throw new UnsupportedOperationException();
                    }
                };

        StudyGoalMinutesCalculator calculator =
                new StudyGoalMinutesCalculator(sessionDao);

        StudyGoalProgressOutputData[] captured =
                new StudyGoalProgressOutputData[1];

        StudyGoalProgressOutputBoundary presenter =
                data -> captured[0] = data;

        StudyGoalProgressInteractor interactor =
                new StudyGoalProgressInteractor(
                        goalDao, calculator, presenter);

        interactor.execute(GoalType.DAILY, date);

        assertNotNull(captured[0]);
        assertTrue(captured[0].isGoalExists());
        assertEquals(120, captured[0].getTargetMinutes());
        assertEquals(120, captured[0].getCompletedMinutes());
        assertEquals(100.0, captured[0].getProgressPercentage(), 0.001);
        assertTrue(captured[0].isGoalMet());
    }
}
