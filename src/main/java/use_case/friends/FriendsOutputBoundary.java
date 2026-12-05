package use_case.friends;

public interface FriendsOutputBoundary {
    void present(FriendsOutputData output);

    void presentError(String message);
}
