package use_case.friends;

import data_access.InMemoryFriendsDataAccessObject;
import data_access.InMemoryUserDataAccessObject;
import entity.User;
import interface_adapter.friends.FriendsController;
import interface_adapter.friends.FriendsPresenter;
import interface_adapter.friends.FriendsViewModel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static use_case.friends.FriendsInputData.Action.*;

class FriendsInteractorTest {
    private final InMemoryUserDataAccessObject users = new InMemoryUserDataAccessObject();
    private final FriendsDataAccessInterface store = new InMemoryFriendsDataAccessObject(users::getUsernames);
    private final Session alice = new Session("alice");
    private final Session bob = new Session("bob");
    private final Session eve = new Session("eve");

    @BeforeEach
    void registerUsers() {
        for (String username : List.of("alice", "bob", "eve")) {
            users.save(new User(username, "test-only"));
        }
    }

    @Test
    void searchesRegisteredUsersAndHandlesEmptyQueriesAndResults() {
        alice.run(SEARCH, " ALI ");
        assertEquals(List.of(), alice.view.getSearchResults());
        assertEquals("No users found.", alice.view.getMessage());

        users.save(new User("Bobby", "test-only"));
        alice.run(SEARCH, "BOB");
        assertEquals(List.of("Bobby", "bob"), alice.view.getSearchResults());
        alice.run(SEARCH, "  ");
        assertTrue(alice.view.isError());
        alice.run(SEARCH, "zoe");
        assertEquals(List.of(), alice.view.getSearchResults());
    }

    @Test
    void rejectsInvalidTargetsDuplicateAndReverseRequests() {
        alice.run(SEND, "alice");
        assertTrue(alice.view.isError());
        alice.run(SEND, "missing");
        assertTrue(alice.view.isError());
        alice.run(SEND, null);
        assertTrue(alice.view.isError());

        alice.run(SEND, "bob");
        assertEquals(List.of("bob"), alice.view.getOutgoing());
        alice.run(SEND, "bob");
        assertEquals("A request is already pending.", alice.view.getMessage());
        bob.run(SEND, "alice");
        assertTrue(bob.view.isError());
        bob.run(REFRESH, "");
        assertEquals(List.of("alice"), bob.view.getIncoming());
        assertEquals(List.of(), bob.view.getOutgoing());
    }

    @Test
    void acceptsBetweenTwoUsersAndRemovesFromBothLists() {
        alice.run(SEND, "bob");
        bob.run(ACCEPT, "alice");
        assertEquals(List.of("alice"), bob.view.getFriends());
        assertTrue(bob.view.getIncoming().isEmpty());

        Session reloggedAlice = new Session("alice");
        reloggedAlice.run(REFRESH, "");
        assertEquals(List.of("bob"), reloggedAlice.view.getFriends());
        assertTrue(reloggedAlice.view.getOutgoing().isEmpty());
        reloggedAlice.run(SEND, "bob");
        assertEquals("You are already friends.", reloggedAlice.view.getMessage());

        bob.run(REMOVE, "alice");
        assertTrue(bob.view.getFriends().isEmpty());
        reloggedAlice.run(REFRESH, "");
        assertTrue(reloggedAlice.view.getFriends().isEmpty());
        bob.run(REMOVE, "alice");
        assertTrue(bob.view.isError());
        alice.run(SEND, "bob");
        assertFalse(alice.view.isError());
    }

    @Test
    void preventsUnauthorizedResponsesAndAllowsNewRequestAfterDecline() {
        alice.run(SEND, "bob");
        eve.run(ACCEPT, "alice");
        assertTrue(eve.view.isError());
        eve.run(DECLINE, "bob");
        assertTrue(eve.view.isError());
        eve.run(REMOVE, "bob");
        assertTrue(eve.view.isError());
        alice.run(DECLINE, "bob");
        assertTrue(alice.view.isError());

        bob.run(DECLINE, "alice");
        assertTrue(bob.view.getIncoming().isEmpty());
        assertTrue(bob.view.getFriends().isEmpty());
        bob.run(ACCEPT, "alice");
        assertTrue(bob.view.isError());
        alice.run(REFRESH, "");
        assertTrue(alice.view.getOutgoing().isEmpty());

        bob.run(SEND, "alice");
        assertEquals(List.of("alice"), bob.view.getOutgoing());
        alice.run(ACCEPT, "bob");
        assertEquals(List.of("bob"), alice.view.getFriends());
    }

    private final class Session {
        private final FriendsViewModel view = new FriendsViewModel();
        private final FriendsController controller;

        Session(String username) {
            controller = new FriendsController(new FriendsInteractor(username, store, new FriendsPresenter(view)));
        }

        void run(FriendsInputData.Action action, String value) {
            controller.execute(action, value);
        }
    }
}
