package use_case.friends;

import java.util.List;

public final class FriendsOutputData {
    private final List<String> incoming;
    private final List<String> outgoing;
    private final List<String> friends;
    private final List<String> searchResults;
    private final String message;

    public FriendsOutputData(List<String> incoming, List<String> outgoing, List<String> friends,
                             List<String> searchResults, String message) {
        this.incoming = List.copyOf(incoming);
        this.outgoing = List.copyOf(outgoing);
        this.friends = List.copyOf(friends);
        this.searchResults = searchResults == null ? null : List.copyOf(searchResults);
        this.message = message;
    }

    public List<String> getIncoming() { return incoming; }
    public List<String> getOutgoing() { return outgoing; }
    public List<String> getFriends() { return friends; }

    /** Null when the action should leave the current search results alone. */
    public List<String> getSearchResults() { return searchResults; }

    public String getMessage() { return message; }
}
