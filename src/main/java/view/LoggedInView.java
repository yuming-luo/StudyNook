
package view;

import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;

import interface_adapter.login.LoginState;
import interface_adapter.login.LoginViewModel;
import interface_adapter.logout.LogoutController;
import interface_adapter.logged_in.ChangePasswordController;
import interface_adapter.logged_in.LoggedInState;
import interface_adapter.logged_in.LoggedInViewModel;
import interface_adapter.logged_in.LoggedInViewModelListener;

import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.layout.VBox;

public class LoggedInView extends VBox
        implements PropertyChangeListener,
        LoggedInViewModelListener {

    public static final String VIEW_NAME = "logged in";

    private final LoginViewModel loginViewModel;
    private final LoggedInViewModel loggedInViewModel;

    private final Label welcomeLabel = new Label();
    private final PasswordField passwordField = new PasswordField();

    public LoggedInView(
            LoginViewModel loginViewModel,
            LogoutController logoutController,
            LoggedInViewModel loggedInViewModel,
            ChangePasswordController changePasswordController) {

        this.loginViewModel = loginViewModel;
        this.loggedInViewModel = loggedInViewModel;

        setSpacing(15);
        setAlignment(Pos.CENTER);

        passwordField.setPromptText("New Password");
        passwordField.setMaxWidth(250);

        Button changePasswordButton =
                new Button("Change Password");

        changePasswordButton.setOnAction(e -> {

            if (!loginViewModel.getState().isLoggedIn()) {
                return;
            }

            changePasswordController.execute(passwordField.getText());
        });

        Button logoutButton = new Button("Log Out");

        logoutButton.setOnAction(e ->
                logoutController.execute());

        getChildren().addAll(
                welcomeLabel,
                passwordField,
                changePasswordButton,
                logoutButton
        );

        loginViewModel.addPropertyChangeListener(this);
        loggedInViewModel.addListener(this);

        updateView();
    }

    private void updateView() {

        LoginState state = loginViewModel.getState();
        LoggedInState loggedInState = new LoggedInState();

        if (state.isLoggedIn()) {
            loggedInState.setUsername(state.getUsername());
        }

        loggedInViewModel.setState(loggedInState);
        loggedInViewModel.notifyStateChanged();
    }

    @Override
    public void propertyChange(PropertyChangeEvent event) {

        if ("state".equals(event.getPropertyName())) {
            updateView();
        }
    }

    @Override
    public void stateChanged() {

        passwordField.clear();

        if (loginViewModel.getState().isLoggedIn()) {
            welcomeLabel.setText(
                    "Welcome, "
                            + loggedInViewModel.getState().getUsername()
                            + "!"
            );
        } else {
            welcomeLabel.setText("");
        }
    }

    @Override
    public void passwordChanged() {

        String error =
                loggedInViewModel.getState().getPasswordError();

        if (error == null) {

            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setContentText("Password changed successfully!");
            alert.show();

            passwordField.clear();

        } else {

            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setContentText(error);
            alert.show();
        }
    }

    public String getViewName() {
        return VIEW_NAME;
    }
}
