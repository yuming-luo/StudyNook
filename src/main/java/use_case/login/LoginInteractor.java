package use_case.login;

import use_case.session.UserSession;
import java.util.UUID;

public class LoginInteractor implements LoginInputBoundary {

    private final LoginUserDataAccessInterface userDataAccessObject;
    private final LoginOutputBoundary loginPresenter;
    private final UserSession userSession;

    public LoginInteractor(
            LoginUserDataAccessInterface userDataAccessObject,
            LoginOutputBoundary loginPresenter,
            UserSession userSession) {

        this.userDataAccessObject = userDataAccessObject;
        this.loginPresenter = loginPresenter;
        this.userSession = userSession;
    }

    public LoginInteractor(
            LoginUserDataAccessInterface userDataAccessObject,
            LoginOutputBoundary loginPresenter) {

        this(userDataAccessObject, loginPresenter, new UserSession());
    }

    @Override
    public void execute(LoginInputData inputData) {

        UUID userId;

        try {
            synchronized (userSession) {
                userId = userDataAccessObject.authenticate(
                        inputData.getUsername(),
                        inputData.getPassword()
                );
                if (userId != null) {
                    userSession.setCurrentUserId(userId);
                }
            }
        } catch (IllegalStateException e) {
            loginPresenter.prepareFailView(
                    "Unable to connect to the database."
            );
            return;
        }

        if (userId == null) {
            loginPresenter.prepareFailView(
                    "Invalid username or password."
            );
            return;
        }

        LoginOutputData outputData =
                new LoginOutputData(inputData.getUsername());

        loginPresenter.prepareSuccessView(outputData);
    }
}