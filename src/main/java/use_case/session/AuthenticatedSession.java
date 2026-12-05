package use_case.session;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** The credentials and identity returned by a successful Supabase Auth sign-in. */
public final class AuthenticatedSession {
    private final UUID userId;
    private final String accessToken;
    private final String refreshToken;
    private final Instant expiresAt;

    public AuthenticatedSession(UUID userId, String accessToken, String refreshToken,
                                Instant expiresAt) {
        this.userId = Objects.requireNonNull(userId, "userId");
        this.accessToken = requireToken(accessToken, "accessToken");
        this.refreshToken = requireToken(refreshToken, "refreshToken");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");
    }

    public UUID getUserId() {
        return userId;
    }

    public String getAccessToken() {
        return accessToken;
    }

    public String getRefreshToken() {
        return refreshToken;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    private static String requireToken(String token, String name) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException(name + " is required");
        }
        return token;
    }
}
