package data_access;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class InMemoryDailyGoalTargetHistoryDataAccessObjectTest {

    private InMemoryDailyGoalTargetHistoryDataAccessObject dao;

    @BeforeEach
    void setUp() {
        dao = new InMemoryDailyGoalTargetHistoryDataAccessObject();
    }

    @Test
    void emptyHistoryReturnsNull() {
        assertNull(dao.getFirstRecordedDate());
        assertNull(dao.getTargetForDate(
                LocalDate.of(2026, 11, 29)));
    }

    @Test
    void retrievesTargetOnEffectiveDate() {
        LocalDate date = LocalDate.of(2026, 11, 25);

        dao.recordTargetChange(date, 60);

        assertEquals(60, dao.getTargetForDate(date));
    }

    @Test
    void targetRemainsActiveUntilChanged() {
        dao.recordTargetChange(
                LocalDate.of(2026, 11, 25), 60);

        assertEquals(60, dao.getTargetForDate(
                LocalDate.of(2026, 11, 26)));

        assertEquals(60, dao.getTargetForDate(
                LocalDate.of(2026, 11, 28)));
    }

    @Test
    void changingTargetPreservesEarlierDates() {
        dao.recordTargetChange(
                LocalDate.of(2026, 11, 25), 60);

        dao.recordTargetChange(
                LocalDate.of(2026, 11, 27), 90);

        assertEquals(60, dao.getTargetForDate(
                LocalDate.of(2026, 11, 26)));

        assertEquals(90, dao.getTargetForDate(
                LocalDate.of(2026, 11, 28)));
    }

    @Test
    void deletingGoalReturnsNullFromDeletionDate() {
        dao.recordTargetChange(
                LocalDate.of(2026, 11, 25), 60);

        dao.recordTargetChange(
                LocalDate.of(2026, 11, 27), null);

        assertEquals(60, dao.getTargetForDate(
                LocalDate.of(2026, 11, 26)));

        assertNull(dao.getTargetForDate(
                LocalDate.of(2026, 11, 27)));

        assertNull(dao.getTargetForDate(
                LocalDate.of(2026, 11, 29)));
    }

    @Test
    void latestChangeOnSameDayWins() {
        LocalDate date = LocalDate.of(2026, 11, 25);

        dao.recordTargetChange(date, 60);
        dao.recordTargetChange(date, 100);

        assertEquals(100, dao.getTargetForDate(date));
    }

    @Test
    void returnsEarliestRecordedDate() {
        dao.recordTargetChange(
                LocalDate.of(2026, 11, 29), 100);

        dao.recordTargetChange(
                LocalDate.of(2026, 11, 25), 60);

        assertEquals(
                LocalDate.of(2026, 11, 25),
                dao.getFirstRecordedDate());
    }

    @Test
    void rejectsInvalidInputs() {
        LocalDate date = LocalDate.of(2026, 11, 29);

        assertThrows(IllegalArgumentException.class,
                () -> dao.recordTargetChange(null, 60));

        assertThrows(IllegalArgumentException.class,
                () -> dao.recordTargetChange(date, 0));

        assertThrows(IllegalArgumentException.class,
                () -> dao.recordTargetChange(date, -10));

        assertThrows(IllegalArgumentException.class,
                () -> dao.getTargetForDate(null));
    }
}
