package data_access;

import api.SupabaseAuthClient;
import entity.User;
import okhttp3.OkHttpClient;
import use_case.change_password.ChangePasswordUserDataAccessInterface;
import use_case.login.LoginUserDataAccessInterface;
import use_case.session.UserSession;
import use_case.signup.SignupUserDataAccessInterface;

import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

public class SupabaseUserDataAccessObject implements LoginUserDataAccessInterface,
        SignupUserDataAccessInterface, ChangePasswordUserDataAccessInterface {
    private final UserSession userSession;
    private final SupabaseAuthClient auth;

    public SupabaseUserDataAccessObject(UserSession userSession) {
        this.userSession = userSession;
        this.auth = new SupabaseAuthClient(
                new OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).build(),
                userSession);
    }

    @Override
    public UUID authenticate(String username, String password) {
        try {
            return auth.logIn(username, password);
        } catch (SupabaseAuthClient.AuthFailure e) {
            if (e.is("invalid_credentials") || e.is("invalid_username")) {
                return null;
            }
            throw new IllegalStateException("Authentication failed", e);
        } catch (IOException e) {
            throw new IllegalStateException("Authentication failed", e);
        }
    }

    @Override
    public boolean register(User user) {
        try {
            return auth.signUp(user.getUsername(), user.getPassword());
        } catch (IOException e) {
            throw new IllegalStateException("Registration failed", e);
        }
    }

    @Override
    public Result changePassword(UUID userId, String newPassword) {
        synchronized (userSession) {
            if (userId == null || userSession.getAuthenticatedSession() == null
                    || !userId.equals(userSession.getCurrentUserId())) {
                return Result.USER_NOT_FOUND;
            }
            try {
                auth.changePassword(newPassword);
                return Result.SUCCESS;
            } catch (SupabaseAuthClient.AuthFailure e) {
                if (e.is("same_password")) {
                    return Result.SAME_PASSWORD;
                }
                if (e.is("user_not_found")) {
                    return Result.USER_NOT_FOUND;
                }
                throw new IllegalStateException("Password update failed", e);
            } catch (IOException e) {
                throw new IllegalStateException("Password update failed", e);
            }
        }
    }

    public void signOut() {
        try {
            auth.signOut();
        } catch (IOException e) {
            System.getLogger(getClass().getName()).log(System.Logger.Level.WARNING,
                    "Signed out locally, but Supabase did not confirm sign-out.");
        }
    }
}
