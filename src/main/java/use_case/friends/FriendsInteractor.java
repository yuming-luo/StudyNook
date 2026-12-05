package use_case.friends;

import entity.FriendRequest;
import entity.FriendRequest.Status;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/** Executes Friends actions for the user supplied by the signed-in application. */
public final class FriendsInteractor implements FriendsInputBoundary {
    private final String currentUser;
    private final FriendsDataAccessInterface dataAccess;
    private final FriendsOutputBoundary output;

    public FriendsInteractor(String currentUser, FriendsDataAccessInterface dataAccess, FriendsOutputBoundary output) {
        this.currentUser = Objects.requireNonNull(currentUser);
        this.dataAccess = Objects.requireNonNull(dataAccess);
        this.output = Objects.requireNonNull(output);
    }

    @Override
    public void execute(FriendsInputData input) {
        List<String> results = null;
        String message;
        try {
            switch (input.getAction()) {
                case SEARCH:
                    String query = input.getValue().strip();
                    if (query.isEmpty() || query.length() > 64) {
                        throw new IllegalArgumentException("Enter a username of up to 64 characters to search.");
                    }
                    results = dataAccess.findUsernames(query).stream()
                            .filter(username -> !currentUser.equals(username))
                            .collect(Collectors.toList());
                    message = results.isEmpty() ? "No users found." : "";
                    break;
                case SEND:
                    send(input.getValue());
                    message = "Friend request sent.";
                    break;
                case ACCEPT:
                    respond(input.getValue(), Status.ACCEPTED);
                    message = "Friend request accepted.";
                    break;
                case DECLINE:
                    respond(input.getValue(), Status.DECLINED);
                    message = "Friend request declined.";
                    break;
                case REMOVE:
                    remove(input.getValue());
                    message = "Friend removed.";
                    break;
                case REFRESH:
                    message = "";
                    break;
                default:
                    throw new AssertionError(input.getAction());
            }
        }
        catch (FriendsStorageException exception) {
            output.presentError("Could not complete the Friends request. Refresh to check the latest state.");
            return;
        }
        catch (IllegalArgumentException exception) {
            output.presentError(exception.getMessage());
            return;
        }
        try {
            present(results, message);
        }
        catch (FriendsStorageException exception) {
            output.presentError(message.isEmpty() ? "Could not load Friends. Try Refresh."
                    : message + " Could not refresh the lists. Try Refresh.");
        }
    }

    private void send(String target) {
        if (target.isBlank() || target.length() > 64) {
            throw new IllegalArgumentException("Select a registered user.");
        }
        if (currentUser.equals(target)) {
            throw new IllegalArgumentException("You cannot send a request to yourself.");
        }
        FriendRequest existing = dataAccess.findBetween(currentUser, target);
        if (existing != null && existing.getStatus() == Status.ACCEPTED) {
            throw new IllegalArgumentException("You are already friends.");
        }
        if (existing != null && existing.getStatus() == Status.PENDING) {
            String message = currentUser.equals(existing.getSender()) ? "A request is already pending."
                    : "This user already sent you a request. Check Incoming.";
            throw new IllegalArgumentException(message);
        }
        replace(target, existing, new FriendRequest(currentUser, target, Status.PENDING));
    }

    private void respond(String sender, Status response) {
        FriendRequest request = dataAccess.findBetween(currentUser, sender);
        if (request == null || !request.getSender().equals(sender)
                || !request.getReceiver().equals(currentUser) || request.getStatus() != Status.PENDING) {
            throw new IllegalArgumentException("No incoming request from this user.");
        }
        replace(sender, request, request.respond(currentUser, response));
    }

    private void remove(String friend) {
        FriendRequest request = dataAccess.findBetween(currentUser, friend);
        if (request == null || request.getStatus() != Status.ACCEPTED) {
            throw new IllegalArgumentException("This user is not on your friends list.");
        }
        replace(friend, request, null);
    }

    private void replace(String other, FriendRequest expected, FriendRequest replacement) {
        if (!dataAccess.replace(currentUser, other, expected, replacement)) {
            throw new IllegalArgumentException("This relationship changed. Refresh and try again.");
        }
    }

    private void present(List<String> results, String message) {
        List<String> incoming = new ArrayList<>();
        List<String> outgoing = new ArrayList<>();
        List<String> friends = new ArrayList<>();
        for (FriendRequest request : dataAccess.findRequests(currentUser)) {
            switch (request.getStatus()) {
                case ACCEPTED:
                    friends.add(request.otherParticipant(currentUser));
                    break;
                case PENDING:
                    if (currentUser.equals(request.getSender())) {
                        outgoing.add(request.getReceiver());
                    }
                    else {
                        incoming.add(request.getSender());
                    }
                    break;
                case DECLINED:
                    break;
                default:
                    throw new AssertionError(request.getStatus());
            }
        }
        incoming.sort(String::compareTo);
        outgoing.sort(String::compareTo);
        friends.sort(String::compareTo);
        output.present(new FriendsOutputData(incoming, outgoing, friends, results, message));
    }
}
