package data_access;

import entity.DailyStudyGoalResult;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the in-memory Study Streak DAO.
 */
class InMemoryStudyStreakDataAccessObjectTest {

    private final InMemoryStudyStreakDataAccessObject dao =
            new InMemoryStudyStreakDataAccessObject();

    @Test
    void initiallyContainsNoResults() {
        assertTrue(dao.getFinalizedResults().isEmpty());
    }

    @Test
    void savesAndRetrievesDailyResult() {
        DailyStudyGoalResult result = new DailyStudyGoalResult(
                LocalDate.of(2026, 11, 26), 60, 75);

        dao.saveFinalizedResult(result);

        List<DailyStudyGoalResult> saved =
                dao.getFinalizedResults();

        assertEquals(1, saved.size());
        assertEquals(result, saved.get(0));
    }

    @Test
    void savesResultsForDifferentDates() {
        DailyStudyGoalResult monday = new DailyStudyGoalResult(
                LocalDate.of(2026, 11, 23), 60, 75);

        DailyStudyGoalResult tuesday = new DailyStudyGoalResult(
                LocalDate.of(2026, 11, 24), 60, 80);

        dao.saveFinalizedResult(monday);
        dao.saveFinalizedResult(tuesday);

        List<DailyStudyGoalResult> saved =
                dao.getFinalizedResults();

        assertEquals(2, saved.size());
        assertTrue(saved.contains(monday));
        assertTrue(saved.contains(tuesday));
    }

    @Test
    void rejectsDuplicateDate() {
        LocalDate date = LocalDate.of(2026, 11, 23);

        DailyStudyGoalResult original =
                new DailyStudyGoalResult(date, 60, 75);

        DailyStudyGoalResult replacement =
                new DailyStudyGoalResult(date, 120, 75);

        dao.saveFinalizedResult(original);

        assertThrows(IllegalArgumentException.class,
                () -> dao.saveFinalizedResult(replacement));

        // The historical result must remain unchanged.
        List<DailyStudyGoalResult> saved =
                dao.getFinalizedResults();

        assertEquals(1, saved.size());
        assertEquals(60, saved.get(0).getTargetMinutes());
    }

    @Test
    void rejectsNullResult() {
        assertThrows(IllegalArgumentException.class,
                () -> dao.saveFinalizedResult(null));
    }

    @Test
    void returnedListCannotModifyStoredResults() {
        DailyStudyGoalResult result = new DailyStudyGoalResult(
                LocalDate.of(2026, 11, 23), 60, 75);

        dao.saveFinalizedResult(result);

        List<DailyStudyGoalResult> saved =
                dao.getFinalizedResults();

        saved.clear();

        // Clearing the returned list must not erase DAO data.
        assertEquals(1, dao.getFinalizedResults().size());
    }
}
