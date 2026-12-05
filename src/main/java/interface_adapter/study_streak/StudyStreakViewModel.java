package interface_adapter.study_streak;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;

/**
 * View model for displaying study streak information.
 */
public class StudyStreakViewModel {

    private StudyStreakState state;

    private final PropertyChangeSupport support =
            new PropertyChangeSupport(this);

    /**
     * Returns the current study streak state.
     *
     * @return the current state, or null if not loaded
     */
    public StudyStreakState getState() {
        return state;
    }

    /**
     * Updates the state and notifies listeners.
     *
     * @param newState the new study streak state
     */
    public void setState(StudyStreakState newState) {
        if (newState == null) {
            throw new IllegalArgumentException(
                    "Study streak state cannot be null");
        }

        StudyStreakState oldState = this.state;
        this.state = newState;

        support.firePropertyChange(
                "state", oldState, newState);
    }

    /**
     * Registers a listener for state changes.
     *
     * @param listener the property change listener
     */
    public void addPropertyChangeListener(
            PropertyChangeListener listener) {
        support.addPropertyChangeListener(listener);
    }

    /**
     * Removes a registered listener.
     *
     * @param listener the property change listener
     */
    public void removePropertyChangeListener(
            PropertyChangeListener listener) {
        support.removePropertyChangeListener(listener);
    }
}
