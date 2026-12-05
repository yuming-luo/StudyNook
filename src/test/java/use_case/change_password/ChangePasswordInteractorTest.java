package use_case.change_password;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import data_access.InMemoryUserDataAccessObject;
import entity.UserFactory;

import use_case.session.UserSession;
import java.util.UUID;

public class ChangePasswordInteractorTest {

    @Test
    void testSuccessfulPasswordChange() {

        InMemoryUserDataAccessObject userDAO =
                new InMemoryUserDataAccessObject();

        UserFactory userFactory = new UserFactory();
        userDAO.save(userFactory.create("testuser", "old123"));

        final boolean[] success = {false};

        ChangePasswordOutputBoundary presenter =
                new ChangePasswordOutputBoundary() {

                    @Override
                    public void prepareSuccessView(
                            ChangePasswordOutputData outputData) {

                        success[0] = true;
                    }

                    @Override
                    public void prepareFailView(String errorMessage) {
                        fail("Password change should succeed.");
                    }
                };

        UserSession userSession = new UserSession();

        userSession.setCurrentUserId(
                userDAO.authenticate("testuser", "old123")
        );

        ChangePasswordInteractor interactor =
                new ChangePasswordInteractor(
                        userDAO, presenter, userSession);

        interactor.execute(
                new ChangePasswordInputData("new456"));

        assertTrue(success[0]);
        assertEquals("new456",
                userDAO.get("testuser").getPassword());
    }

    @Test
    void testEmptyPassword() {

        InMemoryUserDataAccessObject userDAO =
                new InMemoryUserDataAccessObject();

        UserFactory userFactory = new UserFactory();
        userDAO.save(userFactory.create("testuser", "old123"));

        final String[] error = {null};

        ChangePasswordOutputBoundary presenter =
                new ChangePasswordOutputBoundary() {

                    @Override
                    public void prepareSuccessView(
                            ChangePasswordOutputData outputData) {

                        fail("Empty password should be rejected.");
                    }

                    @Override
                    public void prepareFailView(String errorMessage) {
                        error[0] = errorMessage;
                    }
                };

        UserSession userSession = new UserSession();

        userSession.setCurrentUserId(
                userDAO.authenticate("testuser", "old123")
        );

        ChangePasswordInteractor interactor =
                new ChangePasswordInteractor(
                        userDAO, presenter, userSession);

        interactor.execute(
                new ChangePasswordInputData(""));

        assertEquals("New password cannot be empty", error[0]);

        assertEquals("old123",
                userDAO.get("testuser").getPassword());
    }

    @Test
    void testNonexistentUser() {

        InMemoryUserDataAccessObject userDAO =
                new InMemoryUserDataAccessObject();

        final String[] error = {null};

        ChangePasswordOutputBoundary presenter =
                new ChangePasswordOutputBoundary() {

                    @Override
                    public void prepareSuccessView(
                            ChangePasswordOutputData outputData) {

                        fail("Nonexistent user should be rejected.");
                    }

                    @Override
                    public void prepareFailView(String errorMessage) {
                        error[0] = errorMessage;
                    }
                };

        UserSession userSession = new UserSession();
        userSession.setCurrentUserId(UUID.randomUUID());

        ChangePasswordInteractor interactor =
                new ChangePasswordInteractor(
                        userDAO, presenter, userSession);

        interactor.execute(
                new ChangePasswordInputData("new456"));

        assertEquals("User does not exist", error[0]);

        assertFalse(userDAO.existsByName("unknownuser"));
    }

    @Test
    void testSamePassword() {

        InMemoryUserDataAccessObject userDAO =
                new InMemoryUserDataAccessObject();

        UserFactory userFactory = new UserFactory();
        userDAO.save(userFactory.create("testuser", "old123"));

        final String[] error = {null};

        ChangePasswordOutputBoundary presenter =
                new ChangePasswordOutputBoundary() {

                    @Override
                    public void prepareSuccessView(
                            ChangePasswordOutputData outputData) {

                        fail("Same password should be rejected.");
                    }

                    @Override
                    public void prepareFailView(String errorMessage) {
                        error[0] = errorMessage;
                    }
                };

        UserSession userSession = new UserSession();

        userSession.setCurrentUserId(
                userDAO.authenticate("testuser", "old123")
        );

        ChangePasswordInteractor interactor =
                new ChangePasswordInteractor(
                        userDAO, presenter, userSession);

        interactor.execute(
                new ChangePasswordInputData("old123"));

        assertEquals(
                "New password cannot be the same as the old password",
                error[0]);

        assertEquals("old123",
                userDAO.get("testuser").getPassword());
    }

    @Test
    void testNullPassword() {

        InMemoryUserDataAccessObject userDAO =
                new InMemoryUserDataAccessObject();

        UserFactory userFactory = new UserFactory();
        userDAO.save(userFactory.create("testuser", "old123"));

        final String[] error = {null};

        ChangePasswordOutputBoundary presenter =
                new ChangePasswordOutputBoundary() {

                    @Override
                    public void prepareSuccessView(
                            ChangePasswordOutputData outputData) {

                        fail("Null password should be rejected.");
                    }

                    @Override
                    public void prepareFailView(String errorMessage) {
                        error[0] = errorMessage;
                    }
                };

        UserSession userSession = new UserSession();

        userSession.setCurrentUserId(
                userDAO.authenticate("testuser", "old123")
        );

        ChangePasswordInteractor interactor =
                new ChangePasswordInteractor(
                        userDAO, presenter, userSession);

        interactor.execute(
                new ChangePasswordInputData(null));

        assertEquals("New password cannot be empty", error[0]);

        assertEquals("old123",
                userDAO.get("testuser").getPassword());
    }

    @Test
    void testChangesOnlyTheCurrentUsersPassword() {
        InMemoryUserDataAccessObject userDAO = new InMemoryUserDataAccessObject();
        UserFactory userFactory = new UserFactory();
        userDAO.save(userFactory.create("alice", "alice123"));
        userDAO.save(userFactory.create("bob", "bob123"));

        UserSession userSession = new UserSession();
        userSession.setCurrentUserId(userDAO.authenticate("alice", "alice123"));

        ChangePasswordOutputBoundary presenter = new ChangePasswordOutputBoundary() {
            @Override
            public void prepareSuccessView(ChangePasswordOutputData outputData) {
            }

            @Override
            public void prepareFailView(String errorMessage) {
                fail(errorMessage);
            }
        };

        ChangePasswordInteractor interactor =
                new ChangePasswordInteractor(userDAO, presenter, userSession);
        interactor.execute(new ChangePasswordInputData("new123"));

        assertEquals("new123", userDAO.get("alice").getPassword());
        assertEquals("bob123", userDAO.get("bob").getPassword());
    }
}
