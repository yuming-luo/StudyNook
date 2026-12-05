package data_access;

import entity.FriendRequest;
import entity.FriendRequest.Status;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InMemoryFriendsDataAccessObjectTest {
    @Test
    void keepsOneRelationshipPerPairAndRejectsStaleChanges() {
        InMemoryFriendsDataAccessObject store = new InMemoryFriendsDataAccessObject(() -> List.of("a", "b", "c"));
        FriendRequest pending = new FriendRequest("a", "b", Status.PENDING);
        FriendRequest reverse = new FriendRequest("b", "a", Status.PENDING);
        assertTrue(store.replace("a", "b", null, pending));
        assertFalse(store.replace("b", "a", null, reverse));
        assertEquals(pending, store.findBetween("b", "a"));
        assertEquals(List.of(), store.findRequests("c"));

        FriendRequest accepted = pending.respond("b", Status.ACCEPTED);
        assertTrue(store.replace("b", "a", pending, accepted));
        assertFalse(store.replace("b", "a", pending, null));
        assertThrows(IllegalArgumentException.class, () -> store.replace("a", "c", null, pending));
        assertEquals(accepted, store.findBetween("a", "b"));
    }
}
