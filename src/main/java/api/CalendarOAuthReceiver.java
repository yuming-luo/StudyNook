package api;

import com.google.api.client.extensions.java6.auth.oauth2.VerificationCodeReceiver;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** One authorization attempt on an ephemeral IPv4 loopback port. */
final class CalendarOAuthReceiver implements VerificationCodeReceiver {
    private final String state = UUID.randomUUID().toString();
    private final CompletableFuture<String> code = new CompletableFuture<>();
    private HttpServer server;

    String state() {
        return state;
    }

    @Override
    public String getRedirectUri() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/callback", this::receive);
        server.start();
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/callback";
    }

    private void receive(HttpExchange exchange) throws IOException {
        try {
            String authorization = callbackCode(state, exchange.getRequestMethod(),
                    exchange.getRequestURI().getPath(), exchange.getRequestURI().getRawQuery());
            if (authorization == null) {
                reply(exchange, 400, "This is not the active StudyNook authorization request.");
                return;
            }
            if (authorization.isEmpty()) {
                code.completeExceptionally(new IOException("Google authorization was declined."));
                reply(exchange, 200, "Authorization was declined. Return to StudyNook.");
            }
            else {
                reply(exchange, 200, "Google response received. Return to StudyNook.");
                code.complete(authorization);
            }
        }
        finally {
            exchange.close();
        }
    }

    /** Null means an unrelated request. Empty means Google denied the matching request. */
    static String callbackCode(String expectedState, String method, String path, String query) {
        if (!"GET".equals(method) || !"/callback".equals(path) || query == null) {
            return null;
        }
        Map<String, String> parameters = new HashMap<>();
        try {
            for (String pair : query.split("&")) {
                String[] pieces = pair.split("=", 2);
                if (pieces.length != 2) {
                    return null;
                }
                String key = URLDecoder.decode(pieces[0], StandardCharsets.UTF_8);
                String value = URLDecoder.decode(pieces[1], StandardCharsets.UTF_8);
                if (parameters.putIfAbsent(key, value) != null) {
                    return null;
                }
            }
        }
        catch (IllegalArgumentException failure) {
            return null;
        }
        if (!expectedState.equals(parameters.get("state"))) {
            return null;
        }
        return parameters.containsKey("error") ? "" : parameters.get("code");
    }

    private static void reply(HttpExchange exchange, int status, String message) throws IOException {
        byte[] response = message.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        exchange.sendResponseHeaders(status, response.length);
        exchange.getResponseBody().write(response);
    }

    @Override
    public String waitForCode() throws IOException {
        try {
            return code.get(2, TimeUnit.MINUTES);
        }
        catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IOException("Google authorization interrupted.", failure);
        }
        catch (ExecutionException | TimeoutException failure) {
            throw new IOException("Google authorization did not complete.", failure);
        }
    }

    @Override
    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }
}
