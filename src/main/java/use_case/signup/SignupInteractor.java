package use_case.signup;

import entity.User;
import entity.UserFactory;

public class SignupInteractor implements SignupInputBoundary {

    private final SignupUserDataAccessInterface userDataAccessObject;
    private final SignupOutputBoundary signupPresenter;
    private final UserFactory userFactory;

    public SignupInteractor(
            SignupUserDataAccessInterface userDataAccessObject,
            SignupOutputBoundary signupPresenter,
            UserFactory userFactory) {

        this.userDataAccessObject = userDataAccessObject;
        this.signupPresenter = signupPresenter;
        this.userFactory = userFactory;
    }

    @Override
    public void execute(SignupInputData inputData) {

        // Validate required signup fields
        if (inputData.getUsername() == null
                || inputData.getUsername().trim().isEmpty()
                || inputData.getPassword() == null
                || inputData.getPassword().isEmpty()
                || inputData.getRepeatPassword() == null
                || inputData.getRepeatPassword().isEmpty()) {

            signupPresenter.prepareFailView(
                    "Username and password cannot be empty."
            );
            return;
        }

        try {

            if (!inputData.getPassword().equals(
                    inputData.getRepeatPassword())) {

                signupPresenter.prepareFailView(
                        "Passwords do not match.");
                return;
            }

            User user = userFactory.create(
                    inputData.getUsername(),
                    inputData.getPassword()
            );

            if (!userDataAccessObject.register(user)) {
                signupPresenter.prepareFailView("Username already exists.");
                return;
            }

            SignupOutputData outputData =
                    new SignupOutputData(user.getUsername());

            signupPresenter.prepareSuccessView(outputData);

        } catch (IllegalStateException e) {

            signupPresenter.prepareFailView(
                    "Unable to register user. Please try again.");
        }
    }
}