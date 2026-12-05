
package authentication_app;

import data_access.SupabaseUserDataAccessObject;
import entity.UserFactory;

import interface_adapter.login.LoginController;
import interface_adapter.login.LoginPresenter;
import interface_adapter.login.LoginViewModel;

import interface_adapter.signup.SignupController;
import interface_adapter.signup.SignupPresenter;
import interface_adapter.signup.SignupViewModel;

import interface_adapter.logout.LogoutController;
import interface_adapter.logout.LogoutPresenter;

import interface_adapter.logged_in.LoggedInViewModel;
import interface_adapter.logged_in.ChangePasswordController;
import interface_adapter.logged_in.ChangePasswordPresenter;

import use_case.login.LoginInteractor;
import use_case.signup.SignupInteractor;
import use_case.logout.LogoutInteractor;
import use_case.change_password.ChangePasswordInteractor;
import use_case.session.UserSession;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import view.LoginView;
import view.SignupView;
import view.LoggedInView;

public class AuthenticationApp {

    public static void main(String[] args) {
        Application.launch(AuthApplication.class, args);
    }

    public static class AuthApplication extends Application {

        @Override
        public void start(Stage stage) {

            // Create shared dependencies
            UserSession userSession = new UserSession();
            SupabaseUserDataAccessObject userDAO =
                    new SupabaseUserDataAccessObject(userSession);
            UserFactory userFactory = new UserFactory();

            // Initialize signup components
            SignupViewModel signupViewModel =
                    new SignupViewModel();

            SignupPresenter signupPresenter =
                    new SignupPresenter(signupViewModel);

            SignupInteractor signupInteractor =
                    new SignupInteractor(
                            userDAO,
                            signupPresenter,
                            userFactory);

            SignupController signupController =
                    new SignupController(signupInteractor);

            SignupView signupView =
                    new SignupView(signupViewModel);

            signupView.setSignupController(signupController);

            // Initialize login components
            LoginViewModel loginViewModel =
                    new LoginViewModel();

            LoginPresenter loginPresenter =
                    new LoginPresenter(loginViewModel);

            LoginInteractor loginInteractor =
                    new LoginInteractor(
                            userDAO,
                            loginPresenter,
                            userSession);

            LoginController loginController =
                    new LoginController(loginInteractor);

            LoginView loginView =
                    new LoginView(loginViewModel);

            loginView.setLoginController(loginController);

            // Initialize logout components
            LogoutPresenter logoutPresenter =
                    new LogoutPresenter(loginViewModel);

            LogoutInteractor logoutInteractor =
                    new LogoutInteractor(
                            logoutPresenter,
                            userSession,
                            userDAO::signOut);

            LogoutController logoutController =
                    new LogoutController(logoutInteractor);

            // Initialize change password components
            LoggedInViewModel loggedInViewModel =
                    new LoggedInViewModel();

            ChangePasswordPresenter changePasswordPresenter =
                    new ChangePasswordPresenter(loggedInViewModel);

            ChangePasswordInteractor changePasswordInteractor =
                    new ChangePasswordInteractor(
                            userDAO,
                            changePasswordPresenter,
                            userSession);

            ChangePasswordController changePasswordController =
                    new ChangePasswordController(
                            changePasswordInteractor);

            LoggedInView loggedInView =
                    new LoggedInView(
                            loginViewModel,
                            logoutController,
                            loggedInViewModel,
                            changePasswordController);

            // Initialize navigation
            StackPane root = new StackPane(loginView);

            loginView.addNavigationListener(event -> {

                if (LoginView.SIGN_UP_CLICKED.equals(
                        event.getPropertyName())) {

                    root.getChildren().setAll(signupView);
                }
            });

            signupView.addNavigationListener(event -> {

                if (SignupView.LOGIN_CLICKED.equals(
                        event.getPropertyName())) {

                    root.getChildren().setAll(loginView);
                }
            });

            // Navigate after successful signup
            signupViewModel.addPropertyChangeListener(event -> {

                if ("state".equals(event.getPropertyName())
                        && "".equals(
                        signupViewModel.getState().getError())) {

                    root.getChildren().setAll(loginView);
                }
            });

            // Navigate after login and logout
            loginViewModel.addPropertyChangeListener(event -> {

                if (!"state".equals(event.getPropertyName())) {
                    return;
                }

                if (loginViewModel.getState().isLoggedIn()) {

                    root.getChildren().setAll(loggedInView);

                } else {

                    root.getChildren().setAll(loginView);
                }
            });

            // Display application
            Scene scene = new Scene(root, 600, 650);

            if (getClass().getResource("/style.css") != null) {

                scene.getStylesheets().add(
                        getClass().getResource("/style.css")
                                .toExternalForm());
            }

            stage.setTitle("Study Nook");
            stage.setScene(scene);
            stage.show();
        }
    }
}
