package entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the StudyStreak entity.
 */
class StudyStreakTest {

    @Test
    void storesCurrentAndLongestStreak() {
        StudyStreak streak = new StudyStreak(3, 10);

        assertEquals(3, streak.getCurrentStreak());
        assertEquals(10, streak.getLongestStreak());
    }

    @Test
    void allowsZeroStreaks() {
        StudyStreak streak = new StudyStreak(0, 0);

        assertEquals(0, streak.getCurrentStreak());
        assertEquals(0, streak.getLongestStreak());
    }

    @Test
    void allowsCurrentStreakEqualToLongest() {
        StudyStreak streak = new StudyStreak(7, 7);

        assertEquals(7, streak.getCurrentStreak());
        assertEquals(7, streak.getLongestStreak());
    }

    @Test
    void rejectsNegativeStreakCounts() {
        assertThrows(IllegalArgumentException.class,
                () -> new StudyStreak(-1, 5));

        assertThrows(IllegalArgumentException.class,
                () -> new StudyStreak(2, -1));
    }

    @Test
    void rejectsCurrentStreakGreaterThanLongest() {
        assertThrows(IllegalArgumentException.class,
                () -> new StudyStreak(8, 5));
    }
}
