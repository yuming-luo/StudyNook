package data_access;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import api.SupabaseAuthClient;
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
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SupabaseRestClientTest {
    private static final UUID USER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private final UserSession session = new UserSession();
    private final List<Request> requests = new ArrayList<>();

    @Test
    void patchSendsEncodedFiltersAndReturnsUpdatedRowsOrAnEmptyResult() throws IOException {
        signIn(3600);
        SupabaseRestClient client = client(200, "[{\"status\":\"ACCEPTED\"}]", "[]");
        JsonObject changes = new JsonObject();
        changes.addProperty("status", "ACCEPTED");

        assertEquals(1, client.patch("FriendRequest", Map.of("request_id", "one&limit=1"), changes).size());
        Request patch = requests.get(0);
        assertEquals("PATCH", patch.method());
        assertEquals("/rest/v1/FriendRequest", patch.url().encodedPath());
        assertEquals("eq.one&limit=1", patch.url().queryParameter("request_id"));
        assertNull(patch.url().queryParameter("limit"));
        assertEquals(changes.toString(), body(patch));
        assertEquals("Bearer access", patch.header("Authorization"));
        assertNotNull(patch.header("apikey"));
        assertEquals("return=representation", patch.header("Prefer"));
        assertTrue(client.patch("FriendRequest", Map.of("request_id", "missing"), changes).isEmpty());

        assertThrows(IllegalArgumentException.class, () -> client.patch("FriendRequest", Map.of(), changes));
        assertThrows(IllegalArgumentException.class, () -> client.patch("FriendRequest", Map.of("limit", "1"), changes));
        assertEquals(2, requests.size());
    }

    @Test
    void rpcUsesTheRefreshedTokenAndSupportsScalarAndEmptyResponses() throws IOException {
        signIn(5);
        SupabaseRestClient client = client(200, "{\"access_token\":\"new-access\",\"refresh_token\":\"new-refresh\","
                + "\"expires_in\":3600,\"user\":{\"id\":\"" + USER + "\"}}", "42", "");
        JsonObject args = new JsonObject();
        args.addProperty("search_term", "alice");
        assertEquals(42, client.rpc("lookup", args).getAsInt());
        Request refresh = requests.get(0);
        assertEquals("/auth/v1/token", refresh.url().encodedPath());
        assertEquals("refresh_token", refresh.url().queryParameter("grant_type"));
        assertEquals("POST", refresh.method());
        assertTrue(body(refresh).contains("\"refresh_token\":\"refresh\""));

        Request rpc = requests.get(1);
        assertEquals("POST", rpc.method());
        assertEquals("/rest/v1/rpc/lookup", rpc.url().encodedPath());
        assertEquals("Bearer new-access", rpc.header("Authorization"));
        assertEquals(args.toString(), body(rpc));
        assertTrue(client.rpc("run_action", new JsonObject()).isJsonNull());
        assertEquals(USER, session.getCurrentUserId());
        assertEquals(3, requests.size());
    }

    @Test
    void rejectsSignedOutRequestsBeforeNetworkAndSurfacesFailedWrites() {
        SupabaseRestClient client = client(403, "{\"details\":\"private diagnostic\"}");
        assertThrows(IOException.class, () -> client.rpc("lookup", new JsonObject()));
        assertTrue(requests.isEmpty());

        signIn(3600);
        JsonObject changes = new JsonObject();
        changes.addProperty("targetMinutes", 10);
        IOException failure = assertThrows(IOException.class,
                () -> client.patch("StudyGoal", Map.of("goal_id", "test"), changes));
        assertTrue(failure.getMessage().contains("403"));
        assertFalse(failure.getMessage().contains("private diagnostic"));
    }

    @Test
    void existingMethodsStillUseTheAuthenticatedRestPath() throws Exception {
        signIn(3600);
        SupabaseRestClient client = client(200, "[]", "[]", "[]");
        client.select("StudyGoal", "select=goal_id");
        client.insert("StudyGoal", new JsonObject());
        client.delete("StudyGoal", "goal_id=eq.test");
        assertEquals(List.of("GET", "POST", "DELETE"),
                requests.stream().map(Request::method).collect(java.util.stream.Collectors.toList()));
        assertTrue(requests.stream().allMatch(request -> "Bearer access".equals(request.header("Authorization"))));
    }

    @Test
    void signupUsesTheSameCanonicalUsernameInMetadataAndEmail() throws IOException {
        SupabaseAuthClient auth = new SupabaseAuthClient(http(200, "{\"access_token\":\"signup\"}"), session);
        assertTrue(auth.signUp("  \u212Aate.Example  ", "test-password"));
        JsonObject request = JsonParser.parseString(body(requests.get(0))).getAsJsonObject();
        assertEquals("kate.example@studynook.app", request.get("email").getAsString());
        assertEquals("kate.example", request.getAsJsonObject("data").get("username").getAsString());
    }

    private SupabaseRestClient client(int status, String... responses) {
        return new SupabaseRestClient(http(status, responses), session);
    }

    private OkHttpClient http(int status, String... responses) {
        return new OkHttpClient.Builder().addInterceptor(chain -> {
            Request request = chain.request();
            int index = requests.size();
            requests.add(request);
            return new Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                    .code(status).message("Test response")
                    .body(ResponseBody.create(responses[index], null)).build();
        }).build();
    }

    private void signIn(long expiresIn) {
        session.setAuthenticatedSession(new AuthenticatedSession(USER, "access", "refresh",
                Instant.now().plusSeconds(expiresIn)));
    }

    private static String body(Request request) throws IOException {
        Buffer buffer = new Buffer();
        request.body().writeTo(buffer);
        return buffer.readUtf8();
    }
}
