package use_case.logout;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import use_case.session.UserSession;

import java.util.UUID;

public class LogoutInteractorTest {

    @Test
    void testSuccessfulLogout() {

        UserSession userSession = new UserSession();
        userSession.setCurrentUserId(UUID.randomUUID());

        final boolean[] success = {false};

        LogoutOutputBoundary presenter =
                new LogoutOutputBoundary() {

                    @Override
                    public void prepareSuccessView() {
                        success[0] = true;
                    }
                };

        assertTrue(userSession.isLoggedIn());

        LogoutInteractor interactor =
                new LogoutInteractor(presenter, userSession);

        interactor.execute();

        assertTrue(success[0]);
        assertFalse(userSession.isLoggedIn());
        assertNull(userSession.getCurrentUserId());
    }
}