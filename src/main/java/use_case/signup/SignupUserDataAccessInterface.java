package use_case.signup;

import entity.User;

public interface SignupUserDataAccessInterface {

    boolean register(User user);
}