package api;

public final class DatabaseSession {
    private static String accessToken;
    private static String refreshToken;
    private static String userId;
    private static long expiresAtEpochSec;

    private DatabaseSession() {
    }

    public static synchronized void set(String access, String refresh, String uid, long expiresInSec) {
        accessToken = access;
        refreshToken = refresh;
        userId = uid;
        expiresAtEpochSec = System.currentTimeMillis() / 1000 + expiresInSec;
    }

    public static synchronized void clear() {
        accessToken = null;
        refreshToken = null;
        userId = null;
        expiresAtEpochSec = 0;
    }

    public static synchronized String accessToken() {
        return accessToken;
    }

    public static synchronized String refreshToken() {
        return refreshToken;
    }

    public static synchronized String userId() {
        return userId;
    }

    public static synchronized boolean isExpiringSoon() {
        return accessToken != null && System.currentTimeMillis() / 1000 >= expiresAtEpochSec - 60;
    }
}
