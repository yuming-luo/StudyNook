package interface_adapter.friends;

import use_case.friends.FriendsOutputBoundary;
import use_case.friends.FriendsOutputData;

public final class FriendsPresenter implements FriendsOutputBoundary {
    private final FriendsViewModel viewModel;

    public FriendsPresenter(FriendsViewModel viewModel) {
        this.viewModel = viewModel;
    }

    @Override
    public void present(FriendsOutputData output) {
        viewModel.setLists(output.getIncoming(), output.getOutgoing(), output.getFriends(), output.getSearchResults());
        viewModel.setMessage(output.getMessage(), false);
    }

    @Override
    public void presentError(String message) {
        viewModel.setMessage(message, true);
    }
}
