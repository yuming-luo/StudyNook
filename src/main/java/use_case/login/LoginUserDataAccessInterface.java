package use_case.login;

import java.util.UUID;

public interface LoginUserDataAccessInterface {

    UUID authenticate(String username, String password);
}