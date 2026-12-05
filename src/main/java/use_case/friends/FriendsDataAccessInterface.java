package use_case.friends;

import entity.FriendRequest;

import java.util.List;

public interface FriendsDataAccessInterface {
    List<String> findUsernames(String query);

    List<FriendRequest> findRequests(String participant);

    FriendRequest findBetween(String first, String second);

    /**
     * Atomically replaces the relationship for the unordered pair if it still equals expected.
     * Null represents an absent relationship.
     */
    boolean replace(String first, String second, FriendRequest expected, FriendRequest replacement);
}
