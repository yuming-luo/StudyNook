package interface_adapter.friends;

import use_case.friends.FriendsInputBoundary;
import use_case.friends.FriendsInputData;

public final class FriendsController {
    private final FriendsInputBoundary input;

    public FriendsController(FriendsInputBoundary input) {
        this.input = input;
    }

    public void execute(FriendsInputData.Action action, String value) {
        input.execute(new FriendsInputData(action, value));
    }
}
