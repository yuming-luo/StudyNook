
package view;

import entity.FocusSession.FocusSession;
import interface_adapter.focus_session.FocusSessionController;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.control.ComboBox;
import entity.FocusSession.TimerMode;
import javafx.animation.Timeline;
import javafx.animation.KeyFrame;
import javafx.util.Duration;
import interface_adapter.focus_session.FocusSessionViewModel;
import interface_adapter.focus_session.FocusSessionViewModel;
import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeEvent;
import entity.FocusSession.SessionState;
import interface_adapter.focus_session.FocusSessionState;
import javafx.scene.control.TextField;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.Priority;

import java.util.List;
import java.util.function.Consumer;

public class FocusSessionView extends VBox implements PropertyChangeListener{

    private final Label timerLabel;
    private final Label pauseTimerLabel;
    private final Button startButton;
    private final Button pauseButton;
    private final Button endButton;
    private final Button resumeButton;
    private FocusSessionController focusSessionController;
    private final TextField durationSelector;
    private final ComboBox<TimerMode> modeSelector;
    private final ComboBox<String> drinkSelector;
    private final Timeline timeline;
    private FocusSessionViewModel focusSessionViewModel;
    private final DrinkIllustration drinkIllustration = new DrinkIllustration();
    private final Label currentArtistLabel = new Label();
    private final Label sessionTimeLabel = new Label("This session · 00:00");
    private final Label progressLabel = new Label("Progress · 0%");
    private final ProgressBar sessionProgressBar = new ProgressBar(0);

    private final Label todayLabel = new Label("Focused today · Unavailable");
    private final Label friendsLabel = new Label("Friend activity unavailable");
    private final Label topArtistsLabel = new Label("Spotify rankings unavailable");
    private final CheckBox shareSongBox = new CheckBox("Share my current song");

    private Integer nextBreakSeconds;
    private Consumer<String> playbackSharing;
    private SessionState sharingState;
    private final Label sharingStatus = new Label();

    public FocusSessionView() {
        setSpacing(20);
        setAlignment(Pos.CENTER);

        Label title = new Label("Focus Session");
        timerLabel = new Label("25:00");

        startButton = new Button("Start");
        pauseButton = new Button("Pause");
        endButton = new Button("End");
        resumeButton = new Button("Resume");
        // Duration in minutes
        durationSelector = new TextField("25");
        durationSelector.setPromptText("Minutes or mm:ss");
        durationSelector.setPrefColumnCount(9);
        // Timer mode
        modeSelector = new ComboBox<>();
        modeSelector.getItems().addAll(TimerMode.values());
        modeSelector.setValue(TimerMode.COUNT_DOWN);

        // Drink selection
        drinkSelector = new ComboBox<>();
        drinkSelector.getItems().addAll(
                "Matcha", "Coffee", "Tea", "Water");
        drinkSelector.setValue("Matcha");
        timeline = new Timeline(
                new KeyFrame(Duration.seconds(1), event -> {
                    focusSessionController.updateElapsedTime(1);
                    focusSessionController.checkPauseTimeout();
                })
        );

        pauseTimerLabel = new Label("Pause remaining: 15:00");

        pauseTimerLabel.setStyle(
                "-fx-text-fill: #B87575;"
                        + "-fx-font-size: 18px;"
        );

        pauseTimerLabel.setVisible(false);
        pauseTimerLabel.setManaged(false);

        timeline.setCycleCount(Timeline.INDEFINITE);

        getStyleClass().add("focus-session");
        title.getStyleClass().add("focus-title");
        timerLabel.getStyleClass().add("focus-timer");
        startButton.getStyleClass().add("focus-primary");

        HBox buttons = new HBox(
                10, startButton, pauseButton, resumeButton, endButton);
        buttons.setAlignment(Pos.CENTER);

        HBox selectors = new HBox(
                10, durationSelector, modeSelector, drinkSelector
        );
        selectors.setAlignment(Pos.CENTER);

        drinkIllustration.setScaleX(1.4);
        drinkIllustration.setScaleY(1.4);

        javafx.scene.Group enlargedIllustration = new javafx.scene.Group(drinkIllustration);

        // Only show this line when Spotify supplies a currently playing artist.
        currentArtistLabel.setVisible(false);
        currentArtistLabel.managedProperty().bind(currentArtistLabel.visibleProperty());
        currentArtistLabel.setStyle("-fx-text-fill: #516047; -fx-font-style: italic;");

        VBox focusArea = new VBox(
                12, title, timerLabel, enlargedIllustration, currentArtistLabel,
                pauseTimerLabel, selectors, buttons
        );
        focusArea.setAlignment(Pos.CENTER);

        ScrollPane focusScroll = new ScrollPane(focusArea);
        focusScroll.setFitToWidth(true);
        focusScroll.setFitToHeight(true);
        focusScroll.setMinWidth(0);
        focusScroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");

// The sidebar starts closed.
        Button openStatsButton = new Button("Stats");
        Button closeStatsButton = new Button("Close stats");
        ScrollPane sidebar = createStatsSidebar(closeStatsButton);
        sidebar.setVisible(false);
        sidebar.managedProperty().bind(sidebar.visibleProperty());

        HBox toolbar = new HBox(openStatsButton);
        toolbar.setAlignment(Pos.CENTER_RIGHT);
        toolbar.visibleProperty().bind(sidebar.visibleProperty().not());
        toolbar.managedProperty().bind(toolbar.visibleProperty());

        openStatsButton.setOnAction(event -> {
            sidebar.setVisible(true);
            closeStatsButton.requestFocus();
        });

        closeStatsButton.setOnAction(event -> {
            sidebar.setVisible(false);
            openStatsButton.requestFocus();
        });

        HBox body = new HBox(12, focusScroll, sidebar);
        HBox.setHgrow(focusScroll, Priority.ALWAYS);
        VBox.setVgrow(body, Priority.ALWAYS);
        getChildren().addAll(toolbar, body);

// Update the sidebar preview when switching between countdown and stopwatch.
        modeSelector.valueProperty().addListener((observable, oldMode, newMode) ->
                updateSessionStats(newMode, 0, 0));
        pauseButton.setDisable(true);
        resumeButton.setDisable(true);
        endButton.setDisable(true);
        // These buttons must be temporarily unclickable until the view model determines when each button should be enabled
        // Start is not set to disable; when the application first opens, users can only press start
        // The other buttons will become available based on session states

        pauseButton.setOnAction(event -> {
            if (focusSessionController != null) {
                focusSessionController.pause();
            }
        });

        resumeButton.setOnAction(event -> {
            if (focusSessionController != null) {
                focusSessionController.resume();
            }
        });

        endButton.setOnAction(event -> {
            if (focusSessionController != null) {
                focusSessionController.end();
                timeline.stop();
            }
        });
        startButton.setOnAction(event -> {
            if (focusSessionController != null) {
                TimerMode mode = modeSelector.getValue();

                int duration = 0;
                if (mode == TimerMode.COUNT_DOWN) {
                    duration = readCountdownSeconds();
                    if (duration == 0) {
                        timerLabel.setText("Enter minutes or mm:ss");
                        durationSelector.requestFocus();
                        return;
                    }
                }
                focusSessionController.start(
                        duration,
                        mode,
                        drinkSelector.getValue()
                );
                timeline.playFromStart();
            }
        });

        modeSelector.setOnAction(event -> {
            durationSelector.setDisable(modeSelector.getValue() == TimerMode.COUNT_UP);
            updateTimerPreview();
        });

        durationSelector.textProperty().addListener((observable, oldText, newText) -> {
            updateTimerPreview();
        });
        durationSelector.setOnAction(event -> {
            timerLabel.setText(
                    formatTime(readCountdownSeconds())
            );
        });

    }
    private ScrollPane createStatsSidebar(Button closeButton) {
        Label statsHeading = sidebarHeading("Session stats");
        Label friendsHeading = sidebarHeading("Friends sharing playback");
        Label artistsHeading = sidebarHeading("Your top Spotify artists");


        friendsLabel.setWrapText(true);
        sharingStatus.setWrapText(true);
        topArtistsLabel.setWrapText(true);

        sessionProgressBar.setMaxWidth(Double.MAX_VALUE);
        sessionProgressBar.setStyle("-fx-accent: #8B9F75;");
        sessionProgressBar.managedProperty().bind(sessionProgressBar.visibleProperty());

        // Sharing becomes available once a handler is connected.
        shareSongBox.setDisable(true);

        VBox sidebarContent = new VBox(
                10,
                closeButton,
                statsHeading, sessionTimeLabel, progressLabel, sessionProgressBar, todayLabel,
                friendsHeading, friendsLabel,
                artistsHeading, new Label("Past 4 weeks"), topArtistsLabel, new SpotifyControls(this, this::onSpotifyPlayback, this::setTopArtists),
                shareSongBox, sharingStatus
        );
        sidebarContent.setStyle("-fx-padding: 16; -fx-background-color: #FAF8F0;");

        ScrollPane sidebar = new ScrollPane(sidebarContent);
        sidebar.setFitToWidth(true);
        sidebar.setPrefWidth(240);
        sidebar.setMaxWidth(240);
        return sidebar;
    }

    private Label sidebarHeading(String text) {
        Label heading = new Label(text);
        heading.setStyle(
                "-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #43583A;"
        );
        return heading;
    }

    private void updateSessionStats(TimerMode mode, int elapsedSeconds, int remainingSeconds) {
        sessionTimeLabel.setText("This session · " + formatTime(elapsedSeconds));

        boolean countdown = mode == TimerMode.COUNT_DOWN;
        sessionProgressBar.setVisible(countdown);

        if (countdown) {
            double total = (double) elapsedSeconds + remainingSeconds;
            double fraction = total > 0 ? elapsedSeconds / total : 0;

            sessionProgressBar.setProgress(fraction);
            progressLabel.setText("Progress · " + Math.round(fraction * 100) + "%");
        } else {
            updateNextBreakLabel();
        }
    }

    private void updateNextBreakLabel() {
        if (nextBreakSeconds == null) {
            progressLabel.setText("Next break · Unscheduled");
        } else {
            progressLabel.setText("Next break in · " + formatTime(nextBreakSeconds));
        }
    }

    private String currentSpotifySong = "";

    private void onSpotifyPlayback(String artist, String song) {
        setCurrentArtist(artist);
        currentSpotifySong = song;
        publishPlayback();
    }

    // Call these methods on the JavaFX application thread when data is available.
    public void setCurrentArtist(String artistName) {
        boolean playing = artistName != null && !artistName.isBlank();
        currentArtistLabel.setText(playing ? "♫ Listening to " + artistName : "");
        currentArtistLabel.setVisible(playing);
    }

    public void setFocusedTodaySeconds(int seconds) {
        todayLabel.setText("Focused today · " + formatTime(seconds));
    }

    public void setFriendActivity(List<String> rows) {
        friendsLabel.setText(rows.isEmpty()
                ? "No friends sharing playback"
                : String.join("\n", rows));
    }

    public void setTopArtists(List<String> names) {
        List<String> firstThree = names.subList(0, Math.min(3, names.size()));
        topArtistsLabel.setText(firstThree.isEmpty()
                ? "No top artists yet"
                : String.join("\n", firstThree));
    }

    public void setNextBreakSeconds(Integer seconds) {
        nextBreakSeconds = seconds;
        if (!sessionProgressBar.isVisible()) {
            updateNextBreakLabel();
        }
    }

    public void setSongSharingHandler(Consumer<String> handler) {
        playbackSharing = handler;
        shareSongBox.setOnAction(event -> {
            updateSharingControl();
            publishPlayback();
        });
        sceneProperty().addListener((observable, previous, scene) -> {
            if (scene == null) {
                shareSongBox.setSelected(false);
                currentSpotifySong = "";
                sharingStatus.setText("");
            }
            updateSharingControl();
        });
        updateSharingControl();
    }

    public void showFriendPlaybackError() {
        friendsLabel.setText("Friend activity unavailable");
    }

    public void showSharingStatus(String message) {
        sharingStatus.setText(message);
    }

    private void publishPlayback() {
        if (playbackSharing != null && getScene() != null) {
            boolean canPublish = shareSongBox.isSelected() && sharingState == SessionState.RUNNING;
            playbackSharing.accept(canPublish && !currentSpotifySong.isBlank() ? currentSpotifySong : null);
        }
    }

    private void updateSharingControl() {
        boolean selectable = sharingState == SessionState.RUNNING
                || (sharingState == SessionState.PAUSED && shareSongBox.isSelected());
        shareSongBox.setDisable(playbackSharing == null || getScene() == null || !selectable);
    }

    public void setFocusSessionController(FocusSessionController focusSessionController) {
        this.focusSessionController = focusSessionController;
    }
    public void setFocusSessionViewModel(
            FocusSessionViewModel focusSessionViewModel) {
        this.focusSessionViewModel = focusSessionViewModel;
        focusSessionViewModel.addPropertyChangeListener(this);
    }

    @Override
    public void propertyChange(PropertyChangeEvent evt) {
        FocusSessionState state = focusSessionViewModel.getState();

        updateSessionStats(state.getTimerMode(), state.getElapsedSeconds(), state.getRemainingSeconds());
        if (sharingState != state.getSessionState()) {
            sharingState = state.getSessionState();
            if (sharingState != SessionState.RUNNING && sharingState != SessionState.PAUSED) {
                shareSongBox.setSelected(false);
            }
            updateSharingControl();
            publishPlayback();
        }

        int seconds;

        if (state.getTimerMode() == TimerMode.COUNT_UP) {
            seconds = state.getElapsedSeconds();
        } else {
            seconds = state.getRemainingSeconds();
        }

        timerLabel.setText(formatTime(seconds));
        int totalSeconds = state.getElapsedSeconds() + state.getRemainingSeconds();
        double fill = 1.0;

        if (state.getTimerMode() == TimerMode.COUNT_DOWN && totalSeconds > 0) {
            fill = (double) state.getRemainingSeconds() / totalSeconds;
        }

        drinkIllustration.update(drinkSelector.getValue(), fill);

        updateButtons(state.getSessionState());

        boolean paused = state.getSessionState() == SessionState.PAUSED;

        pauseTimerLabel.setVisible(paused);
        pauseTimerLabel.setManaged(paused);

        if (paused) {
            pauseTimerLabel.setText(
                    "Pause remaining: " +
                            formatTime((int) state.getRemainingPausedSeconds())
            );
        }
    }

    private void updateButtons(SessionState state) {
        boolean running = state == SessionState.RUNNING;
        boolean paused = state == SessionState.PAUSED;

        startButton.setDisable(running || paused);
        pauseButton.setDisable(!running);
        resumeButton.setDisable(!paused);
        endButton.setDisable(!running && !paused);

        durationSelector.setDisable(
                running || paused || modeSelector.getValue() == TimerMode.COUNT_UP
        );
        modeSelector.setDisable(running || paused);
        drinkSelector.setDisable(running || paused);
    }
    private void updateTimerPreview() {
        int seconds = modeSelector.getValue() == TimerMode.COUNT_UP
                ? 0
                : readCountdownSeconds();
        timerLabel.setText(formatTime(seconds));
    }

    private int readCountdownSeconds() {
        String input = durationSelector.getText().trim();
        if (!input.matches("[0-9]+(:[0-5][0-9])?")) {
            return 0;
        }

        String[] parts = input.split(":");
        try {
            int minutes = Integer.parseInt(parts[0]);
            int seconds = parts.length == 2 ? Integer.parseInt(parts[1]) : 0;
            return Math.addExact(Math.multiplyExact(minutes, 60), seconds);
        } catch (NumberFormatException | ArithmeticException exception) {
            return 0;
        }
    }

    private String formatTime(int totalSeconds) {
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;

        return String.format("%02d:%02d", minutes, seconds);
    }
}
