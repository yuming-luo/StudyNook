package app;

import use_case.playback.PlaybackDataAccess;
import use_case.playback.PlaybackDataAccess.FriendPlayback;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Bridges the screen lifecycle and two background workers for one signed-in account. */
final class PlaybackSharing {
    private final PlaybackDataAccess data;
    private final UUID device;
    private final Executor writes;
    private final Executor reads;
    private final Executor ui;
    private final BooleanSupplier accountActive;
    private final Consumer<List<FriendPlayback>> showFriends;
    private final Runnable showReadError;
    private final Consumer<String> showWriteStatus;

    // UI owns the lifecycle. A single writer owns mayBePublished.
    private volatile int revision;
    private volatile boolean closed;
    private boolean mayBePublished;
    private boolean visible;
    private int visibilityRevision;
    private boolean reading;

    PlaybackSharing(PlaybackDataAccess data, UUID device, Executor writes, Executor reads, Executor ui,
                    BooleanSupplier accountActive, Consumer<List<FriendPlayback>> showFriends,
                    Runnable showReadError, Consumer<String> showWriteStatus) {
        this.data = data;
        this.device = device;
        this.writes = writes;
        this.reads = reads;
        this.ui = ui;
        this.accountActive = accountActive;
        this.showFriends = showFriends;
        this.showReadError = showReadError;
        this.showWriteStatus = showWriteStatus;
    }

    void show(boolean showing) {
        visible = showing;
        visibilityRevision++;
        if (showing) {
            refreshFriends();
        }
        else {
            update(null);
            showFriends.accept(List.of());
        }
    }

    void update(String track) {
        if (closed) {
            return;
        }
        String newTrack = visible ? track : null;
        int request = ++revision;
        writes.execute(() -> {
            if (!accountActive.getAsBoolean() || closed || (newTrack != null && request != revision)) {
                return;
            }
            try {
                if (newTrack == null) {
                    clear();
                }
                else {
                    // The server may accept the write even if we never receive its response.
                    mayBePublished = true;
                    data.setPlayback(device, newTrack);
                }
                writeStatus(request, "");
            }
            catch (IOException failure) {
                writeStatus(request, newTrack == null
                        ? "Could not clear sharing. The last song expires automatically."
                        : "Could not share this song.");
            }
        });
    }

    private void clear() throws IOException {
        if (mayBePublished) {
            data.setPlayback(device, null);
            mayBePublished = false;
        }
    }

    private void writeStatus(int request, String message) {
        ui.execute(() -> {
            if (!closed && visible && request == revision && accountActive.getAsBoolean()) {
                showWriteStatus.accept(message);
            }
        });
    }

    void refreshFriends() {
        if (!visible || closed || reading || !accountActive.getAsBoolean()) {
            return;
        }
        reading = true;
        int request = visibilityRevision;
        reads.execute(() -> {
            List<FriendPlayback> friends;
            try {
                friends = !closed && accountActive.getAsBoolean() ? data.getFriendPlayback() : null;
            }
            catch (IOException failure) {
                friends = null;
            }
            List<FriendPlayback> result = friends;
            ui.execute(() -> {
                reading = false;
                if (visible && !closed && accountActive.getAsBoolean()) {
                    if (request != visibilityRevision) {
                        refreshFriends();
                    }
                    else if (result == null) {
                        showReadError.run();
                    }
                    else {
                        showFriends.accept(result);
                    }
                }
            });
        });
    }

    /** Drain the writer before the caller invalidates the signed-in REST client. */
    void close(Runnable afterClear) {
        if (closed) {
            return;
        }
        closed = true;
        writes.execute(() -> {
            try {
                if (accountActive.getAsBoolean()) {
                    clear();
                }
            }
            catch (IOException failure) {
                // Failed clears stop refreshing and expire in Supabase after 90 seconds.
            }
            finally {
                ui.execute(afterClear);
            }
        });
    }
}
