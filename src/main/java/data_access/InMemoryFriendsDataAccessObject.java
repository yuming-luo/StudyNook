package data_access;

import entity.FriendRequest;
import use_case.friends.FriendsDataAccessInterface;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/** Shares a single relationship per user pair across local sign-ins. */
public final class InMemoryFriendsDataAccessObject implements FriendsDataAccessInterface {
    private final Supplier<List<String>> directory;
    private final Map<List<String>, FriendRequest> requests = new HashMap<>();

    public InMemoryFriendsDataAccessObject(Supplier<List<String>> directory) {
        this.directory = Objects.requireNonNull(directory);
    }

    @Override
    public List<String> findUsernames(String query) {
        String normalized = query.toLowerCase(Locale.ROOT);
        return directory.get().stream()
                .filter(username -> username.toLowerCase(Locale.ROOT).contains(normalized))
                .sorted()
                .collect(Collectors.toList());
    }

    @Override
    public synchronized List<FriendRequest> findRequests(String participant) {
        return requests.values().stream()
                .filter(request -> request.getSender().equals(participant)
                        || request.getReceiver().equals(participant))
                .collect(Collectors.toList());
    }

    @Override
    public synchronized FriendRequest findBetween(String first, String second) {
        return requests.get(pair(first, second));
    }

    @Override
    public synchronized boolean replace(String first, String second, FriendRequest expected,
                                        FriendRequest replacement) {
        List<String> key = pair(first, second);
        if (replacement != null && !key.equals(pair(replacement.getSender(), replacement.getReceiver()))) {
            throw new IllegalArgumentException("Request participants must match the relationship.");
        }
        if (replacement != null && replacement.getStatus() == FriendRequest.Status.PENDING
                && !directory.get().contains(second)) {
            throw new IllegalArgumentException("Select a registered user.");
        }
        if (replacement != null && expected == null) {
            return requests.putIfAbsent(key, replacement) == null;
        }
        if (replacement == null) {
            return requests.remove(key, expected);
        }
        return requests.replace(key, expected, replacement);
    }

    private List<String> pair(String first, String second) {
        return first.compareTo(second) <= 0 ? List.of(first, second) : List.of(second, first);
    }
}
