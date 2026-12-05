package entity;

import java.util.Objects;
import java.util.UUID;

/** A directed request whose acceptance represents a friendship for both participants. */
public final class FriendRequest {
    public enum Status { PENDING, ACCEPTED, DECLINED }

    private final UUID requestId;
    private final String sender;
    private final String receiver;
    private final Status status;

    public FriendRequest(String sender, String receiver, Status status) {
        this(null, sender, receiver, status);
    }

    public FriendRequest(UUID requestId, String sender, String receiver, Status status) {
        this.requestId = requestId;
        this.sender = Objects.requireNonNull(sender);
        this.receiver = Objects.requireNonNull(receiver);
        this.status = Objects.requireNonNull(status);
        if (sender.isBlank() || receiver.isBlank() || sender.equals(receiver)) {
            throw new IllegalArgumentException("A request needs two different users.");
        }
    }

    public UUID getRequestId() { return requestId; }

    public String getSender() { return sender; }

    public String getReceiver() { return receiver; }

    public Status getStatus() { return status; }

    public String otherParticipant(String username) {
        if (sender.equals(username)) {
            return receiver;
        }
        if (receiver.equals(username)) {
            return sender;
        }
        throw new IllegalArgumentException("User is not a participant.");
    }

    public FriendRequest respond(String username, Status response) {
        if (!receiver.equals(username) || status != Status.PENDING
                || (response != Status.ACCEPTED && response != Status.DECLINED)) {
            throw new IllegalArgumentException("Only the recipient can respond to a pending request.");
        }
        return new FriendRequest(requestId, sender, receiver, response);
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof FriendRequest)) {
            return false;
        }
        FriendRequest request = (FriendRequest) other;
        return Objects.equals(requestId, request.requestId) && sender.equals(request.sender) && receiver.equals(request.receiver) && status == request.status;
    }

    @Override
    public int hashCode() {
        return Objects.hash(requestId, sender, receiver, status);
    }
}
