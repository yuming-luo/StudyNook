package entity;

import entity.FriendRequest.Status;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FriendRequestTest {
    @Test
    void rejectsInvalidParticipantsAndResponses() {
        assertThrows(IllegalArgumentException.class, () -> new FriendRequest("alice", "alice", Status.PENDING));
        assertThrows(IllegalArgumentException.class, () -> new FriendRequest(" ", "alice", Status.PENDING));
        FriendRequest request = new FriendRequest("alice", "bob", Status.PENDING);
        assertThrows(IllegalArgumentException.class, () -> request.otherParticipant("eve"));
        assertThrows(IllegalArgumentException.class, () -> request.respond("alice", Status.ACCEPTED));
        assertThrows(IllegalArgumentException.class, () -> request.respond("bob", Status.PENDING));
        FriendRequest accepted = request.respond("bob", Status.ACCEPTED);
        assertEquals("bob", accepted.otherParticipant("alice"));
        assertEquals("alice", accepted.otherParticipant("bob"));
        assertThrows(IllegalArgumentException.class, () -> accepted.respond("bob", Status.DECLINED));
        assertEquals(Status.PENDING, request.getStatus());
    }
}
