package interface_adapter.study_goal_progress;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;

/**
 * View model for displaying study goal progress.
 */
public class StudyGoalProgressViewModel {

    private StudyGoalProgressState state;

    private final PropertyChangeSupport support =
            new PropertyChangeSupport(this);

    /**
     * Returns the current study goal progress state.
     *
     * @return the current state
     */
    public StudyGoalProgressState getState() {
        return state;
    }

    /**
     * Updates the current study goal progress state.
     *
     * @param state the new progress state
     */
    public void setState(StudyGoalProgressState state) {
        this.state = state;
    }

    /**
     * Notifies listeners that the progress state changed.
     */
    public void firePropertyChanged() {
        support.firePropertyChange("state", null, state);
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
}
