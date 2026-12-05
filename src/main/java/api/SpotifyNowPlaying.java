package api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public class SpotifyNowPlaying {
    public static final String REDIRECT_URI = "http://127.0.0.1:8765/spotify-callback";

    private static final URI TOKEN_URL = URI.create("https://accounts.spotify.com/api/token");
    private static final URI PLAYBACK_URL = URI.create("https://api.spotify.com/v1/me/player/currently-playing");
    private static final Duration TIMEOUT = Duration.ofSeconds(8);

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
    private final SecureRandom random = new SecureRandom();
    private final String clientId;
    private String accessToken;
    private String refreshToken;
    private Instant expiresAt;

    public SpotifyNowPlaying(String clientId) {
        this.clientId = clientId;
    }

    public void connect(Consumer<String> openBrowser) throws IOException, InterruptedException {
        String verifier = randomToken();
        String state = randomToken();
        CompletableFuture<String> callback = new CompletableFuture<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 8765), 0);
        server.createContext("/spotify-callback", exchange -> receiveCode(exchange, state, callback));
        server.start();

        try {
            String authorization = form(Map.of(
                    "client_id", clientId,
                    "response_type", "code",
                    "redirect_uri", REDIRECT_URI,
                    "code_challenge_method", "S256",
                    "code_challenge", challenge(verifier),
                    "scope", "user-read-currently-playing user-top-read",
                    "state", state));
            openBrowser.accept("https://accounts.spotify.com/authorize?" + authorization);
            String code = callback.get(120, TimeUnit.SECONDS);
            requestToken(Map.of("grant_type", "authorization_code", "client_id", clientId,
                    "code", code, "redirect_uri", REDIRECT_URI, "code_verifier", verifier));
        } catch (TimeoutException exception) {
            throw new IOException("Spotify sign-in timed out. Try again.", exception);
        } catch (ExecutionException exception) {
            throw new IOException("Spotify access was not granted. Try again.", exception);
        } finally {
            server.stop(0);
        }
    }

    private static void receiveCode(HttpExchange exchange, String expectedState,
                                    CompletableFuture<String> callback) throws IOException {
        int status = 400;
        String message = "Invalid Spotify callback.";
        String code = null;
        boolean denied = false;

        try {
            URI uri = exchange.getRequestURI();
            if ("GET".equals(exchange.getRequestMethod()) && "/spotify-callback".equals(uri.getPath())) {
                Map<String, String> parameters = queryParameters(uri.getRawQuery());
                if (expectedState.equals(parameters.get("state"))) {
                    code = parameters.get("code");
                    denied = code == null;
                    status = 200;
                    message = denied ? "Spotify authorization was cancelled."
                            : "You can close this tab and return to Study Nook.";
                }
            }

            byte[] body = message.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=UTF-8");
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
        } finally {
            exchange.close();
            if (denied) {
                callback.completeExceptionally(new IOException("Spotify authorization was cancelled."));
            } else if (code != null) {
                callback.complete(code);
            }
        }
    }
    public String getTrack() throws IOException, InterruptedException {
        JSONObject item = getPlayingItem();
        if (item == null) {
            return "Nothing playing";
        }

        String title = item.optString("name", "");
        String artist = String.join(", ", readNames(item.optJSONArray("artists")));
        return artist.isBlank() ? title : title + " — " + artist;
    }

    public JSONObject getPlayingItem() throws IOException, InterruptedException {
        JSONObject playback = readSpotify(PLAYBACK_URL);
        if (!playback.optBoolean("is_playing")) {
            return null;
        }
        return playback.optJSONObject("item");
    }

    public List<String> getTopArtists() throws IOException, InterruptedException {
        URI uri = URI.create(
                "https://api.spotify.com/v1/me/top/artists?time_range=short_term&limit=3"
        );
        return readNames(readSpotify(uri).optJSONArray("items"));
    }

    public static List<String> readNames(JSONArray items) {
        List<String> names = new ArrayList<>();
        if (items != null) {
            for (int i = 0; i < items.length(); i++) {
                names.add(items.getJSONObject(i).getString("name"));
            }
        }
        return names;
    }

    private JSONObject readSpotify(URI uri) throws IOException, InterruptedException {
        if (expiresAt == null || !Instant.now().isBefore(expiresAt)) {
            if (refreshToken == null) {
                throw new IOException("Reconnect to Spotify.");
            }
            requestToken(Map.of(
                    "grant_type", "refresh_token",
                    "client_id", clientId,
                    "refresh_token", refreshToken
            ));
        }

        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(TIMEOUT)
                .header("Authorization", "Bearer " + accessToken)
                .build();

        HttpResponse<String> response =
                http.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() == 204) {
            return new JSONObject();
        }
        if (response.statusCode() == 429) {
            throw new IOException("Spotify is busy. Try again later.");
        }
        if (response.statusCode() != 200) {
            throw new IOException("Spotify returned HTTP " + response.statusCode()
                    + ". Check app access and reconnect.");
        }
        return new JSONObject(response.body());
    }



    private void requestToken(Map<String, String> values) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(TOKEN_URL).timeout(TIMEOUT)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form(values))).build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IOException("Spotify authorization failed. Check the app setup and reconnect.");
        }
        JSONObject token = new JSONObject(response.body());
        accessToken = token.getString("access_token");
        refreshToken = token.optString("refresh_token", refreshToken);
        expiresAt = Instant.now().plusSeconds(Math.max(1, token.getInt("expires_in") - 30));
    }

    private String randomToken() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String challenge(String verifier) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(verifier.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static String form(Map<String, String> parameters) {
        return parameters.entrySet().stream()
                .map(entry -> URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8)
                        + "=" + URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
    }

    private static Map<String, String> queryParameters(String query) {
        Map<String, String> parameters = new HashMap<>();
        if (query != null) {
            for (String pair : query.split("&")) {
                String[] parts = pair.split("=", 2);
                if (parts.length == 2) {
                    parameters.put(URLDecoder.decode(parts[0], StandardCharsets.UTF_8),
                            URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
                }
            }
        }
        return parameters;
    }
}
