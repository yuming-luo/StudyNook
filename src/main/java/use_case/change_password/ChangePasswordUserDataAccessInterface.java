package use_case.change_password;

import java.util.UUID;

public interface ChangePasswordUserDataAccessInterface {

    enum Result {
        SUCCESS,
        SAME_PASSWORD,
        USER_NOT_FOUND
    }

    /**
     * Changes the password for the supplied user ID.
     * Returns USER_NOT_FOUND if the DAO cannot update an account for that ID.
     */
    Result changePassword(UUID userId, String newPassword);
}