package data_access;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.Buffer;
import org.junit.jupiter.api.Test;
import use_case.session.AuthenticatedSession;
import use_case.session.UserSession;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SupabasePlaybackDataAccessTest {
    private final UUID account = UUID.randomUUID();
    private final UUID device = UUID.randomUUID();
    private final UserSession session = new UserSession();
    private final List<Request> requests = new ArrayList<>();

    @Test
    void usesAuthenticatedRpcForPublishingReadingAndExplicitNullClear() throws IOException {
        var dao = dao(200, "[{\"username\":\"Friend\",\"track\":\"Song\"}]");
        dao.setPlayback(device, "Track");
        dao.setPlayback(device, null);
        var friends = dao.getFriendPlayback();

        assertEquals("Friend", friends.get(0).getUsername());
        assertEquals("Song", friends.get(0).getTrack());
        assertEquals("/rest/v1/rpc/studynook_set_playback", requests.get(0).url().encodedPath());
        assertEquals(device.toString(), body(requests.get(0)).get("device_id").getAsString());
        assertEquals("Track", body(requests.get(0)).get("song").getAsString());
        assertTrue(body(requests.get(1)).get("song").isJsonNull());
        assertEquals("/rest/v1/rpc/studynook_friend_playback", requests.get(2).url().encodedPath());
        assertEquals(new JsonObject(), body(requests.get(2)));
        assertTrue(requests.stream().allMatch(request -> "Bearer test".equals(request.header("Authorization"))));
    }

    @Test
    void rejectsPreviousAccountBeforeMakingAnyRequest() {
        var dao = dao(200, "[]");
        signIn(UUID.randomUUID());
        assertThrows(IOException.class, () -> dao.setPlayback(device, "Track"));
        assertThrows(IOException.class, dao::getFriendPlayback);
        assertTrue(requests.isEmpty());
    }

    @Test
    void surfacesHttpAndMalformedResponseErrors() {
        var unavailable = dao(403, "{}");
        assertThrows(IOException.class, () -> unavailable.setPlayback(device, null));
        assertThrows(IOException.class, unavailable::getFriendPlayback);
        var malformed = dao(200, "{}");
        assertThrows(IOException.class, malformed::getFriendPlayback);
    }

    private SupabasePlaybackDataAccess dao(int status, String readerBody) {
        signIn(account);
        var client = new OkHttpClient.Builder().addInterceptor(chain -> {
            Request request = chain.request();
            requests.add(request);
            String response = request.url().encodedPath().endsWith("friend_playback") ? readerBody : "";
            return new Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                    .code(status).message("test").body(ResponseBody.create(response, null)).build();
        }).build();
        return new SupabasePlaybackDataAccess(new SupabaseRestClient(client, session, account));
    }

    private void signIn(UUID user) {
        session.setAuthenticatedSession(new AuthenticatedSession(user, "test", "test", Instant.now().plusSeconds(600)));
    }

    private static JsonObject body(Request request) throws IOException {
        Buffer buffer = new Buffer();
        request.body().writeTo(buffer);
        return JsonParser.parseString(buffer.readUtf8()).getAsJsonObject();
    }
}
