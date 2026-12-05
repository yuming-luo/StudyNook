package data_access;

import api.SupabaseAuthClient;
import api.SupabaseConfig;
import com.google.gson.*;
import okhttp3.*;
import use_case.session.UserSession;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class SupabaseRestClient {
    private static final MediaType JSON = MediaType.get("application/json");
    private static final Set<String> QUERY_OPTIONS =
            Set.of("select", "order", "limit", "offset", "and", "or", "columns", "on_conflict");
    private final OkHttpClient client;
    private final SupabaseAuthClient auth;
    private final UserSession session;
    private final UUID expectedUser;

    public SupabaseRestClient(OkHttpClient client, UserSession userSession) {
        this(client, userSession, null);
    }

    /** Binds feature requests to the account that opened the screen. */
    public SupabaseRestClient(OkHttpClient client, UserSession userSession, UUID expectedUser) {
        this.client = client;
        this.session = userSession;
        this.expectedUser = expectedUser;
        this.auth = new SupabaseAuthClient(client, userSession);
    }
    public JsonArray select(String table, String query) throws Exception {
        String body = call("GET", "/rest/v1/" + table + "?" + query, null);
        return JsonParser.parseString(body).getAsJsonArray();
    }

    public JsonArray insert(String table, JsonObject row) throws Exception {
        String body = call("POST", "/rest/v1/" + table, row.toString());
        return JsonParser.parseString(body).getAsJsonArray();
    }

    public void delete(String table, String filter) throws Exception {
        call("DELETE", "/rest/v1/" + table + "?" + filter, null);
    }

    /** Updates matching rows. An empty result means no row was updated. */
    public JsonArray patch(String table, Map<String, String> equalityFilters, JsonObject changes) throws IOException {
        if (equalityFilters == null || equalityFilters.isEmpty()) {
            throw new IllegalArgumentException("PATCH requires at least one equality filter.");
        }
        if (changes == null || changes.size() == 0) {
            throw new IllegalArgumentException("PATCH requires at least one changed field.");
        }
        HttpUrl.Builder url = endpoint(identifier(table)).newBuilder();
        equalityFilters.forEach((column, value) -> {
            if (value == null || value.isBlank() || QUERY_OPTIONS.contains(identifier(column))) {
                throw new IllegalArgumentException("PATCH requires a valid equality filter.");
            }
            url.addQueryParameter(column, "eq." + value);
        });
        return JsonParser.parseString(call("PATCH", url.build(), changes.toString())).getAsJsonArray();
    }

    /** Calls a database function. A successful empty response is represented by JSON null. */
    public JsonElement rpc(String function, JsonObject arguments) throws IOException {
        HttpUrl url = endpoint("rpc/" + identifier(function));
        String response = call("POST", url, arguments.toString());
        return response.isBlank() ? JsonNull.INSTANCE : JsonParser.parseString(response);
    }

    private static HttpUrl endpoint(String path) {
        return HttpUrl.get(SupabaseConfig.URL + "/rest/v1/" + path);
    }

    private static String identifier(String value) {
        if (value == null || !value.matches("[A-Za-z_][A-Za-z0-9_]*")) {
            throw new IllegalArgumentException("Invalid database identifier.");
        }
        return value;
    }

    private String call(String method, String path, String json) throws IOException {
        return call(method, HttpUrl.get(SupabaseConfig.URL + path), json);
    }

    private String call(String method, HttpUrl url, String json) throws IOException {
        String accessToken;
        synchronized (session) {
            if (expectedUser != null && !expectedUser.equals(session.getCurrentUserId())) {
                throw new IOException("The original study session has signed out.");
            }
            accessToken = auth.currentAccessToken();
            if (expectedUser != null && !expectedUser.equals(session.getCurrentUserId())) {
                throw new IOException("The original study session has changed.");
            }
        }

        RequestBody body = json == null ? null : RequestBody.create(json, JSON);

        Request request = new Request.Builder()
                .url(url)
                .header("apikey", SupabaseConfig.ANON_KEY)
                .header("Authorization", "Bearer " + accessToken)
                .header("Prefer", "return=representation")
                .method(method, body)
                .build();

        try (Response response = client.newCall(request).execute()) {
            String text = response.body().string();
            if (!response.isSuccessful()) {
                throw new IOException("Database request failed (HTTP " + response.code() + ").");
            }
            return text;
        }
    }
}
