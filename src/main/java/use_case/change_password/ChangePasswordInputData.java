package use_case.change_password;

/** Input for changing the current user's password. */
public class ChangePasswordInputData {
    private final String password;

    public ChangePasswordInputData(String password) {
        this.password = password;
    }

    public String getPassword() {
        return password;
    }
}
