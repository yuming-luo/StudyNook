package interface_adapter.friends;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.util.List;

/** The displayed lists and status for a single signed-in Friends screen. */
public final class FriendsViewModel {
    public static final String VIEW_NAME = "friends";
    private final PropertyChangeSupport changes = new PropertyChangeSupport(this);
    private List<String> incoming = List.of();
    private List<String> outgoing = List.of();
    private List<String> friends = List.of();
    private List<String> searchResults = List.of();
    private String message = "";
    private boolean error;

    public List<String> getIncoming() { return incoming; }
    public List<String> getOutgoing() { return outgoing; }
    public List<String> getFriends() { return friends; }
    public List<String> getSearchResults() { return searchResults; }
    public String getMessage() { return message; }
    public boolean isError() { return error; }

    public void addPropertyChangeListener(PropertyChangeListener listener) {
        changes.addPropertyChangeListener(listener);
    }

    void setLists(List<String> incoming, List<String> outgoing, List<String> friends,
                  List<String> searchResults) {
        this.incoming = incoming;
        this.outgoing = outgoing;
        this.friends = friends;
        if (searchResults != null) {
            this.searchResults = searchResults;
        }
    }

    void setMessage(String message, boolean error) {
        this.message = message;
        this.error = error;
        changes.firePropertyChange("state", null, this);
    }
}
