package interface_adapter.study_streak;

import org.junit.jupiter.api.Test;
import use_case.study_streak.StudyStreakOutputData;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the Study Streak Presenter and ViewModel.
 */
class StudyStreakPresenterTest {

    @Test
    void presenterUpdatesViewModelState() {
        StudyStreakViewModel viewModel =
                new StudyStreakViewModel();

        StudyStreakPresenter presenter =
                new StudyStreakPresenter(viewModel);

        presenter.presentStreak(
                new StudyStreakOutputData(3, 10));

        StudyStreakState state = viewModel.getState();

        assertNotNull(state);
        assertEquals(3, state.getCurrentStreak());
        assertEquals(10, state.getLongestStreak());
    }

    @Test
    void viewModelNotifiesListenersWhenStateChanges() {
        StudyStreakViewModel viewModel =
                new StudyStreakViewModel();

        StudyStreakPresenter presenter =
                new StudyStreakPresenter(viewModel);

        AtomicInteger notifications = new AtomicInteger();

        viewModel.addPropertyChangeListener(event -> {
            if ("state".equals(event.getPropertyName())) {
                notifications.incrementAndGet();
            }
        });

        presenter.presentStreak(
                new StudyStreakOutputData(2, 7));

        assertEquals(1, notifications.get());
    }

    @Test
    void achievementsRemainUnlockedAfterStreakBreaks() {
        StudyStreakState state = new StudyStreakState(0, 190);

        assertTrue(state.isAchievementUnlocked(3));
        assertTrue(state.isAchievementUnlocked(7));
        assertTrue(state.isAchievementUnlocked(30));
        assertTrue(state.isAchievementUnlocked(180));

        assertFalse(state.isAchievementUnlocked(365));
    }

    @Test
    void rejectsInvalidAchievementThreshold() {
        StudyStreakState state = new StudyStreakState(3, 10);

        assertThrows(IllegalArgumentException.class,
                () -> state.isAchievementUnlocked(0));

        assertThrows(IllegalArgumentException.class,
                () -> state.isAchievementUnlocked(-5));
    }

    @Test
    void rejectsNullDependenciesAndData() {
        assertThrows(IllegalArgumentException.class,
                () -> new StudyStreakPresenter(null));

        StudyStreakViewModel viewModel =
                new StudyStreakViewModel();

        StudyStreakPresenter presenter =
                new StudyStreakPresenter(viewModel);

        assertThrows(IllegalArgumentException.class,
                () -> presenter.presentStreak(null));

        assertThrows(IllegalArgumentException.class,
                () -> viewModel.setState(null));
    }
}
