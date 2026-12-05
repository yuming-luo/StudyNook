package interface_adapter.view_study_history;

import java.util.ArrayList;
import java.util.List;

public class ViewStudyHistoryViewModel {

    private final List<ViewStudyHistoryViewModelListener> listeners = new ArrayList<>();

    public static final String VIEW_NAME = "study history";

    private ViewStudyHistoryState state = new ViewStudyHistoryState();

    public ViewStudyHistoryState getState() {
        return state;
    }

    public void setState(ViewStudyHistoryState state) {
        this.state = state;
    }

    public void addListener(ViewStudyHistoryViewModelListener listener) {
        listeners.add(listener);
    }

    public void notifyStateChanged() {
        for (ViewStudyHistoryViewModelListener listener : listeners) {
            listener.stateChanged();
        }
    }
}