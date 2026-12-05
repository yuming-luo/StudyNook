
package api;

import com.google.gson.*;
import okhttp3.*;

import use_case.session.AuthenticatedSession;
import use_case.session.UserSession;

import java.io.IOException;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public class SupabaseAuthClient {

    private static final MediaType JSON =
            MediaType.get("application/json");

    private final OkHttpClient client;

    private final UserSession userSession;

    public SupabaseAuthClient(OkHttpClient client, UserSession userSession) {
        this.client = client;
        this.userSession = Objects.requireNonNull(userSession, "userSession");
    }

    // Authentication

    public boolean signUp(String username, String password)
            throws IOException {

        JsonObject body = createSignupBody(username, password);

        try {
            JsonObject result =
                    send("/auth/v1/signup", "POST", body, null);

            if (isExistingUser(result)) {
                return false;
            }

            validateSignupSession(result);

            return true;

        } catch (AuthFailure e) {
            if (e.is("user_already_exists")
                    || e.is("email_exists")) {
                return false;
            }

            throw e;
        }
    }

    public UUID logIn(String username, String password)
            throws IOException {

        JsonObject body = credentials(username, password);

        synchronized (userSession) {
            JsonObject result = send(
                    "/auth/v1/token?grant_type=password",
                    "POST",
                    body,
                    null
            );
            return saveSession(result);
        }
    }

    public void changePassword(String newPassword)
            throws IOException {

        JsonObject body = new JsonObject();
        body.addProperty("password", newPassword);

        send("/auth/v1/user", "PUT",
                body, currentAccessToken());
    }

    public void signOut() throws IOException {

        String accessToken;

        synchronized (userSession) {
            try {
                accessToken = userSession.getAuthenticatedSession() == null
                        ? null
                        : currentAccessToken();
            } finally {
                userSession.clear();
            }
        }

        if (accessToken != null) {
            send("/auth/v1/logout?scope=local",
                    "POST", null, accessToken);
        }
    }

    // Session management

    public void refresh() throws IOException {

        synchronized (userSession) {

            AuthenticatedSession session = userSession.getAuthenticatedSession();

            if (session == null) {
                throw new IOException(
                        "Sign in before refreshing the database session");
            }

            JsonObject body = new JsonObject();
            body.addProperty("refresh_token", session.getRefreshToken());

            JsonObject result = send(
                    "/auth/v1/token?grant_type=refresh_token",
                    "POST",
                    body,
                    null
            );

            saveSession(result);
        }
    }

    public String currentAccessToken() throws IOException {

        synchronized (userSession) {

            AuthenticatedSession session = userSession.getAuthenticatedSession();
            if (session == null) {
                throw new IOException(
                        "Sign in before accessing Supabase");
            }

            if (!Instant.now().isBefore(session.getExpiresAt().minusSeconds(60))) {
                refresh();
            }

            return userSession.getAuthenticatedSession().getAccessToken();
        }
    }

    private UUID saveSession(JsonObject session)
            throws IOException {

        try {
            String accessToken =
                    session.get("access_token").getAsString();

            String refreshToken =
                    session.get("refresh_token").getAsString();

            UUID userId = UUID.fromString(
                    session.getAsJsonObject("user")
                            .get("id").getAsString());

            long expiresIn =
                    session.get("expires_in").getAsLong();

            if (accessToken.isBlank()
                    || refreshToken.isBlank()
                    || expiresIn <= 0) {

                throw new IllegalArgumentException(
                        "Invalid session credentials");
            }

            userSession.setAuthenticatedSession(new AuthenticatedSession(
                    userId, accessToken, refreshToken, Instant.now().plusSeconds(expiresIn)
            ));

            return userId;

        } catch (RuntimeException e) {
            throw new IOException(
                    "Supabase returned an invalid authentication session",
                    e);
        }
    }

    // Signup helpers

    private JsonObject createSignupBody(
            String username, String password)
            throws AuthFailure {

        JsonObject body = credentials(username, password);

        JsonObject metadata = new JsonObject();
        String email = body.get("email").getAsString();
        metadata.addProperty("username", email.substring(0, email.indexOf('@')));

        body.add("data", metadata);

        return body;
    }

    private boolean isExistingUser(JsonObject result) {

        JsonObject user = result.has("user")
                && result.get("user").isJsonObject()
                ? result.getAsJsonObject("user")
                : result;

        return user.has("identities")
                && user.get("identities").isJsonArray()
                && user.getAsJsonArray("identities").size() == 0;
    }

    private void validateSignupSession(JsonObject result)
            throws IOException {

        if (!result.has("access_token")
                || result.get("access_token").isJsonNull()) {

            throw new IOException(
                    "Supabase did not issue a signup session");
        }
    }

    // Credential helpers

    private JsonObject credentials(
            String username, String password)
            throws AuthFailure {

        JsonObject body = new JsonObject();

        body.addProperty("email", toEmail(username));
        body.addProperty("password", password);

        return body;
    }

    private String toEmail(String username)
            throws AuthFailure {

        if (username == null) {
            throw new AuthFailure("invalid_username");
        }

        String normalized =
                username.trim().toLowerCase(Locale.ROOT);

        if (normalized.length() > 64
                || !normalized.matches(
                "[a-z0-9_-]+(?:\\.[a-z0-9_-]+)*")) {

            throw new AuthFailure("invalid_username");
        }

        return normalized + "@studynook.app";
    }

    // HTTP communication

    private JsonObject send(
            String path,
            String method,
            JsonObject body,
            String accessToken) throws IOException {

        Request request = createRequest(
                path, method, body, accessToken);

        try (Response response =
                     client.newCall(request).execute()) {

            ResponseBody responseBody = response.body();

            String text = responseBody == null
                    ? ""
                    : responseBody.string();

            if (!response.isSuccessful()) {
                String code = errorCode(text);
                System.err.printf("Supabase Auth: %s → HTTP %d, code=%s%n",
                        path, response.code(), code);
                throw new AuthFailure(code);
            }

            return text.isBlank()
                    ? new JsonObject()
                    : JsonParser.parseString(text).getAsJsonObject();

        } catch (JsonParseException | IllegalStateException e) {

            throw new IOException(
                    "Supabase returned an invalid Auth response",
                    e);
        }
    }

    private Request createRequest(
            String path,
            String method,
            JsonObject body,
            String accessToken) {

        Request.Builder builder = new Request.Builder()
                .url(SupabaseConfig.URL + path)
                .header("apikey", SupabaseConfig.ANON_KEY);

        if (accessToken != null) {
            builder.header(
                    "Authorization", "Bearer " + accessToken);
        }

        RequestBody requestBody = RequestBody.create(
                body == null ? "" : body.toString(),
                JSON
        );

        return builder.method(method, requestBody).build();
    }

    // Error handling

    private String errorCode(String response) {

        try {
            JsonObject error =
                    JsonParser.parseString(response).getAsJsonObject();

            return error.has("error_code")
                    ? error.get("error_code").getAsString()
                    : "unknown";

        } catch (RuntimeException e) {
            return "unknown";
        }
    }

    public static final class AuthFailure extends IOException {

        private final String code;

        private AuthFailure(String code) {
            super("Supabase rejected the authentication request");
            this.code = code;
        }

        public boolean is(String expected) {
            return expected.equals(code);
        }
    }
}
