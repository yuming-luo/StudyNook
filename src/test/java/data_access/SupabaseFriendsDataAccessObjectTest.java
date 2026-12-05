package data_access;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import entity.FriendRequest;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.Buffer;
import org.junit.jupiter.api.Test;
import use_case.friends.FriendsStorageException;
import use_case.session.AuthenticatedSession;
import use_case.session.UserSession;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SupabaseFriendsDataAccessObjectTest {
    private static final UUID REQUEST = UUID.fromString("00000000-0000-0000-0000-000000000091");
    private final UUID user = UUID.randomUUID();
    private final UserSession session = new UserSession();
    private final List<Request> requests = new ArrayList<>();

    @Test
    void usesAuthenticatedDirectoryAndResolvesNamesFromTheRelationshipRpc() throws Exception {
        signIn(user);
        SupabaseFriendsDataAccessObject dao = dao("[{\"username\":\"alice\"},{\"username\":\"bob\"}]",
                row("REJECTED"), "[]", "[]");
        assertEquals(List.of("bob"), dao.findUsernames("bo"));
        assertEquals("bo", json(0).get("search_term").getAsString());
        List<FriendRequest> list = dao.findRequests("alice");
        assertEquals(1, list.size());
        assertEquals(FriendRequest.Status.DECLINED, list.get(0).getStatus());
        assertEquals("bob", list.get(0).otherParticipant("alice"));
        assertEquals(REQUEST.toString(), json(2).get("after_id").getAsString());
        assertNull(dao.findBetween("alice", "missing"));
        assertEquals("missing", json(3).get("peer_name").getAsString());
        assertTrue(requests.stream().allMatch(r -> "Bearer token".equals(r.header("Authorization"))));
        assertTrue(requests.get(0).url().encodedPath().endsWith("/studynook_find_usernames"));
        assertTrue(requests.get(1).url().encodedPath().endsWith("/studynook_friend_relationships"));
    }

    @Test
    void sendsAtomicTransitionsWithoutSupplyingAnActorId() throws Exception {
        signIn(user);
        SupabaseFriendsDataAccessObject dao = dao("\"ok\"", "\"ok\"", "\"ok\"", "\"conflict\"", "\"invalid_peer\"");
        FriendRequest pending = new FriendRequest(REQUEST, "bob", "alice", FriendRequest.Status.PENDING);
        FriendRequest declined = pending.respond("alice", FriendRequest.Status.DECLINED);
        FriendRequest accepted = pending.respond("alice", FriendRequest.Status.ACCEPTED);
        FriendRequest newRequest = new FriendRequest("alice", "bob", FriendRequest.Status.PENDING);
        assertTrue(dao.replace("alice", "bob", declined, newRequest));
        assertTrue(dao.replace("alice", "bob", pending, accepted));
        assertTrue(dao.replace("alice", "bob", pending, declined));
        assertFalse(dao.replace("alice", "bob", accepted, null));
        assertThrows(IllegalArgumentException.class, () -> dao.replace("alice", "bob", null, newRequest));

        for (int index = 0; index < 4; index++) {
            JsonObject body = json(index);
            assertEquals(List.of("SEND", "ACCEPT", "DECLINE", "REMOVE").get(index),
                    body.get("operation").getAsString());
            assertEquals(REQUEST.toString(), body.get("expected_request_id").getAsString());
            assertEquals(3, body.size());
        }
        assertFalse(json(4).has("expected_request_id"));
    }

    @Test
    void reportsNetworkFailureAndRejectsOldSessionsBeforeSendingRequests() {
        signIn(user);
        SupabaseFriendsDataAccessObject dao = dao("timeout");
        assertThrows(FriendsStorageException.class, () -> dao.findUsernames("bob"));
        session.clear();
        assertThrows(FriendsStorageException.class, () -> dao.findRequests("alice"));
        signIn(UUID.randomUUID());
        assertThrows(FriendsStorageException.class, () -> dao.findRequests("alice"));
        assertEquals(1, requests.size());
    }

    @Test
    void expiredTokenRefreshesThroughExistingSessionBeforeReadingFriends() {
        session.setAuthenticatedSession(new AuthenticatedSession(user, "expired", "refresh",
                Instant.now().minusSeconds(1)));
        SupabaseFriendsDataAccessObject dao = dao("{\"access_token\":\"renewed\",\"refresh_token\":\"refresh\","
                + "\"expires_in\":3600,\"user\":{\"id\":\"" + user + "\"}}", "[]");
        assertTrue(dao.findRequests("alice").isEmpty());
        assertEquals("refresh_token", requests.get(0).url().queryParameter("grant_type"));
        assertEquals("Bearer renewed", requests.get(1).header("Authorization"));
    }

    private JsonObject json(int index) throws IOException {
        Buffer body = new Buffer();
        requests.get(index).body().writeTo(body);
        return JsonParser.parseString(body.readUtf8()).getAsJsonObject();
    }

    private void signIn(UUID id) {
        session.setAuthenticatedSession(new AuthenticatedSession(id, "token", "refresh", Instant.now().plusSeconds(3600)));
    }

    private static String row(String status) {
        return "[{\"request_id\":\"" + REQUEST + "\",\"sender_username\":\"bob\",\"receiver_username\":\"alice\","
                + "\"status\":\"" + status + "\"}]";
    }

    private SupabaseFriendsDataAccessObject dao(String... replies) {
        OkHttpClient http = new OkHttpClient.Builder().addInterceptor(chain -> {
            String result = replies[requests.size()];
            requests.add(chain.request());
            if ("timeout".equals(result)) {
                throw new IOException("Fixture timeout");
            }
            return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(200).message("Fixture").body(ResponseBody.create(result, null)).build();
        }).build();
        return new SupabaseFriendsDataAccessObject(new SupabaseRestClient(http, session, user), "alice");
    }
}
