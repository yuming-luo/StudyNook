package app;

import data_access.SupabaseRestClient;
import data_access.SupabasePlaybackDataAccess;
import data_access.SupabaseStudyDataAccessObject;
import okhttp3.OkHttpClient;
import java.time.Clock;
import java.util.UUID;
import data_access.SupabaseStudySessionDataAccessObject;
import java.util.Locale;
import data_access.SupabaseFriendsDataAccessObject;
import data_access.SupabaseUserDataAccessObject;
import interface_adapter.ViewManagerModel;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Font;
import javafx.stage.Stage;
import use_case.logout.LogoutInteractor;
import use_case.view_study_history.StudySessionDataAccessInterface;
import use_case.session.UserSession;
import view.ViewManager;
import api.GoogleCalendarData;
import java.util.concurrent.atomic.AtomicBoolean;

public class Main extends Application {

    private final UserSession userSession = new UserSession();
    private final SupabaseUserDataAccessObject userDao =
            new SupabaseUserDataAccessObject(userSession);
    private final GoogleCalendarData calendarDao = new GoogleCalendarData();
    private StackPane root;
    private ContentBuilder signedInContent;

    @Override
    public void start(Stage stage) {
        Font.loadFont(getClass().getResourceAsStream("/fonts/KronaOne-Regular.ttf"), 12);

        root = new StackPane();
        Scene scene = new Scene(root, 800, 500);
        scene.getStylesheets().add(getClass().getResource("/style.css").toExternalForm());

        stage.setTitle("Study Nook");
        stage.setScene(scene);
        showAuth();

        stage.setOnCloseRequest(event -> {
            if (!confirmLeavingWithPendingStudy()) {
                event.consume();
                return;
            }
            Platform.exit();
            System.exit(0);
        });
        stage.show();
    }

    private void showAuth() {
        signedInContent = null;
        AuthBuilder auth = new AuthBuilder(userDao, userDao, userSession);
        root.getChildren().setAll(auth.build());

        auth.getLoginViewModel().addPropertyChangeListener(event -> {
            if ("state".equals(event.getPropertyName())
                    && auth.getLoginViewModel().getState().isLoggedIn()) {
                String username = auth.getLoginViewModel().getState().getUsername().trim().toLowerCase(Locale.ROOT);
                UUID userId = userSession.getCurrentUserId();
                Platform.runLater(() -> showApp(userId, username));
            }
        });
    }

    private void showApp(UUID userId, String username) {
        if (userId == null || !userId.equals(userSession.getCurrentUserId())) {
            return;
        }
        ContentPane content = new ContentPane();
        ViewManagerModel model = new ViewManagerModel();
        new ViewManager(content, model);

        SupabaseRestClient studyClient = new SupabaseRestClient(new OkHttpClient.Builder()
                .callTimeout(15, java.util.concurrent.TimeUnit.SECONDS).build(),
                userSession, userId);
        SupabaseStudyDataAccessObject goalDao = new SupabaseStudyDataAccessObject(studyClient, Clock.systemDefaultZone());
        StudySessionDataAccessInterface sessionDao = new SupabaseStudySessionDataAccessObject(studyClient, userId);
        AtomicBoolean calendarSessionActive = new AtomicBoolean(true);

        SupabaseFriendsDataAccessObject friendsDao = new SupabaseFriendsDataAccessObject(studyClient, username);
        AtomicBoolean sessionActive = new AtomicBoolean(true);
        ContentBuilder builder = new ContentBuilder(content, goalDao, sessionDao,
                () -> sessionActive.get() && userId.equals(userSession.getCurrentUserId()))
                .addFocusSessionView(new SupabasePlaybackDataAccess(studyClient))
                .addStudyGoalView()
                .addStudyHistoryView()
                .addCalendarView(userId.toString(), calendarDao, calendarDao,
                        () -> sessionActive.get() && userId.equals(userSession.getCurrentUserId()))
                .addFriendsView(username, friendsDao,
                        () -> sessionActive.get() && userId.equals(userSession.getCurrentUserId()));

        signedInContent = builder;
        model.setState(builder.getNavItems().get(0).viewName());
        model.notifyViewChanged();

        AppFrame frame = new AppFrame(content, model, builder.getNavItems());
        frame.addLogoutListener(e -> {
            if (AppFrame.LOGOUT_CLICKED.equals(e.getPropertyName()) && confirmLeavingWithPendingStudy()) {
                builder.closePlayback(() -> {
                    sessionActive.set(false);
                    new LogoutInteractor(this::showAuth, userSession, userDao::signOut).execute();
                });
            }
        });
        root.getChildren().setAll(frame);

    }

    private boolean confirmLeavingWithPendingStudy() {
        if (signedInContent == null || !signedInContent.hasPendingFocusSaves()) {
            return true;
        }
        ButtonType leave = new ButtonType("Leave anyway");
        Alert warning = new Alert(Alert.AlertType.WARNING,
                "Some study sessions are still waiting to be saved. Stay signed in to finish or retry the save.",
                ButtonType.CANCEL, leave);
        warning.initOwner(root.getScene().getWindow());
        return warning.showAndWait().filter(leave::equals).isPresent();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
