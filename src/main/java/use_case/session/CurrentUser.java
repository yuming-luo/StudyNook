package use_case.session;

import java.util.UUID;

public interface CurrentUser {

    UUID getCurrentUserId();

    boolean isLoggedIn();
}