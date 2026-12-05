package use_case.logout;

import use_case.session.UserSession;

public class LogoutInteractor implements LogoutInputBoundary {

    private final LogoutOutputBoundary logoutPresenter;
    private final UserSession userSession;
    private final Runnable signOut;

    public LogoutInteractor(
            LogoutOutputBoundary logoutPresenter,
            UserSession userSession) {
        this(logoutPresenter, userSession, () -> { });
    }

    public LogoutInteractor(LogoutOutputBoundary logoutPresenter, UserSession userSession, Runnable signOut) {
        this.logoutPresenter = logoutPresenter;
        this.userSession = userSession;
        this.signOut = signOut;
    }

    @Override
    public void execute() {
        try {
            synchronized (userSession) {
                try {
                    signOut.run();
                } finally {
                    userSession.clear();
                }
            }
        } finally {
            logoutPresenter.prepareSuccessView();
        }
    }
}