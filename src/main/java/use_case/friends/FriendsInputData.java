package use_case.friends;

import java.util.Objects;

public final class FriendsInputData {
    public enum Action { REFRESH, SEARCH, SEND, ACCEPT, DECLINE, REMOVE }

    private final Action action;
    private final String value;

    public FriendsInputData(Action action, String value) {
        this.action = Objects.requireNonNull(action);
        this.value = value == null ? "" : value;
    }

    public Action getAction() { return action; }

    public String getValue() { return value; }
}
