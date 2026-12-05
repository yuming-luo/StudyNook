package view;

import api.SpotifyNowPlaying;
import javafx.animation.PauseTransition;
import javafx.concurrent.Task;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.json.JSONObject;

import java.awt.Desktop;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

final class SpotifyControls extends VBox {
    private final Button button = new Button("Connect Spotify");
    private final Label status = new Label();
    private final PauseTransition refresh = new PauseTransition(Duration.seconds(30));
    private final String clientId = System.getenv("SPOTIFY_CLIENT_ID");

    private final BiConsumer<String, String> showPlayback;
    private final Consumer<List<String>> showTopArtists;

    private SpotifyNowPlaying session;
    private Task<Void> activeTask;

    SpotifyControls(Node screen, BiConsumer<String, String> showPlayback,
                    Consumer<List<String>> showTopArtists) {
        super(6);
        this.showPlayback = showPlayback;
        this.showTopArtists = showTopArtists;

        status.setWrapText(true);
        getChildren().addAll(button, status);

        if (clientId == null || clientId.isBlank()) {
            button.setDisable(true);
            status.setText("Set SPOTIFY_CLIENT_ID in Launcher.");
            return;
        }

        button.setOnAction(event -> update(true));
        refresh.setOnFinished(event -> update(false));

        screen.sceneProperty().addListener((observable, oldScene, newScene) -> {
            refresh.stop();

            if (newScene == null) {
                if (activeTask != null) {
                    activeTask.cancel(true);
                    activeTask = null;
                }
                showPlayback.accept("", "");
            } else {
                button.setDisable(false);
                if (session != null) {
                    update(false);
                }
            }
        });
    }

    private void update(boolean loadRankings) {
        if (activeTask != null) {
            return;
        }

        refresh.stop();
        boolean signIn = session == null;
        SpotifyNowPlaying client = signIn ? new SpotifyNowPlaying(clientId) : session;
        button.setDisable(true);

        if (signIn) {
            status.setText("Finish signing in through your browser.");
        }

        class PlaybackTask extends Task<Void> {
            private String artist = "";
            private String song = "";
            private List<String> topArtists;

            @Override
            protected Void call() throws Exception {
                if (signIn) {
                    client.connect(url -> {
                        try {
                            Desktop.getDesktop().browse(URI.create(url));
                        } catch (IOException error) {
                            throw new UncheckedIOException(error);
                        }
                    });
                }

                JSONObject item = client.getPlayingItem();
                if (item != null) {
                    artist = String.join(", ",
                            SpotifyNowPlaying.readNames(item.optJSONArray("artists")));
                    String title = item.optString("name", "");
                    if (!title.isBlank()) {
                        song = artist.isBlank() ? title : title + " — " + artist;
                    }
                }

                if (loadRankings) {
                    topArtists = client.getTopArtists();
                }
                return null;
            }
        }

        PlaybackTask task = new PlaybackTask();
        activeTask = task;

        task.setOnSucceeded(event -> {
            if (activeTask != task) {
                return;
            }
            activeTask = null;
            session = client;
            showPlayback.accept(task.artist, task.song);
            if (task.topArtists != null) {
                showTopArtists.accept(task.topArtists);
            }
            button.setText("Refresh Spotify");
            button.setDisable(false);
            status.setText(task.song.isEmpty() ? "Nothing playing" : "Connected to Spotify");
            refresh.playFromStart();
        });

        task.setOnFailed(event -> {
            if (activeTask != task) {
                return;
            }
            activeTask = null;
            session = null;
            showPlayback.accept("", "");
            button.setText("Reconnect Spotify");
            button.setDisable(false);
            status.setText(task.getException().getMessage());
        });

        Thread worker = new Thread(task, "spotify-focus-session");
        worker.setDaemon(true);
        worker.start();
    }
}