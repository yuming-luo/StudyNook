package use_case.change_password;

import use_case.session.CurrentUser;

import java.util.UUID;

public class ChangePasswordInteractor
        implements ChangePasswordInputBoundary {

    private final ChangePasswordUserDataAccessInterface userDataAccessObject;
    private final ChangePasswordOutputBoundary userPresenter;
    private final CurrentUser currentUser;

    public ChangePasswordInteractor(
            ChangePasswordUserDataAccessInterface userDataAccessObject,
            ChangePasswordOutputBoundary userPresenter,
            CurrentUser currentUser) {

        this.userDataAccessObject = userDataAccessObject;
        this.userPresenter = userPresenter;
        this.currentUser = currentUser;
    }

    @Override
    public void execute(ChangePasswordInputData inputData) {

        if (inputData.getPassword() == null
                || inputData.getPassword().isEmpty()) {

            userPresenter.prepareFailView(
                    "New password cannot be empty");
            return;
        }

        UUID userId = currentUser.getCurrentUserId();

        if (userId == null) {
            userPresenter.prepareFailView(
                    "Please log in first");
            return;
        }

        try {
            ChangePasswordUserDataAccessInterface.Result result =
                    userDataAccessObject.changePassword(userId, inputData.getPassword());

            switch (result) {
                case SUCCESS:
                    userPresenter.prepareSuccessView(
                            new ChangePasswordOutputData());
                    break;

                case SAME_PASSWORD:
                    userPresenter.prepareFailView(
                            "New password cannot be the same as the old password");
                    break;

                case USER_NOT_FOUND:
                    userPresenter.prepareFailView(
                            "User does not exist");
                    break;
            }

        } catch (IllegalStateException e) {
            userPresenter.prepareFailView(
                    "Unable to change password");
        }
    }
}