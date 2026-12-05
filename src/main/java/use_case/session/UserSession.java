package use_case.session;

import java.util.Objects;
import java.util.UUID;

public class UserSession implements CurrentUser {

    private UUID currentUserId;
    private AuthenticatedSession authenticatedSession;

    public synchronized void setCurrentUserId(UUID userId) {
        if (authenticatedSession != null && authenticatedSession.getUserId().equals(userId)) {
            return;
        }
        currentUserId = userId;
        authenticatedSession = null;
    }

    public synchronized void setAuthenticatedSession(AuthenticatedSession session) {
        authenticatedSession = Objects.requireNonNull(session, "session");
        currentUserId = null;
    }

    public synchronized AuthenticatedSession getAuthenticatedSession() {
        return authenticatedSession;
    }

    @Override
    public synchronized UUID getCurrentUserId() {
        return authenticatedSession == null ? currentUserId : authenticatedSession.getUserId();
    }

    @Override
    public synchronized boolean isLoggedIn() {
        return getCurrentUserId() != null;
    }

    public synchronized void clear() {
        currentUserId = null;
        authenticatedSession = null;
    }
}