package app;

import org.junit.jupiter.api.Test;
import use_case.playback.PlaybackDataAccess;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Queue;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PlaybackSharingTest {
    private final UUID device = UUID.randomUUID();
    private final Queue<Runnable> writes = new ArrayDeque<>();
    private final Queue<Runnable> reads = new ArrayDeque<>();
    private final Queue<Runnable> ui = new ArrayDeque<>();
    private final List<String> operations = new ArrayList<>();
    private final List<String> statuses = new ArrayList<>();
    private final List<List<PlaybackDataAccess.FriendPlayback>> displayed = new ArrayList<>();
    private boolean accountActive = true;
    private boolean failWrite;
    private boolean failRead;

    private final PlaybackSharing sharing = new PlaybackSharing(new PlaybackDataAccess() {
        @Override
        public void setPlayback(UUID usedDevice, String track) throws IOException {
            assertEquals(device, usedDevice);
            operations.add(track);
            if (failWrite) {
                throw new IOException("Simulated lost response");
            }
        }

        @Override
        public List<FriendPlayback> getFriendPlayback() throws IOException {
            if (failRead) {
                throw new IOException("Simulated read error");
            }
            return List.of(new FriendPlayback("Friend", "Song"));
        }
    }, device, writes::add, reads::add, ui::add, () -> accountActive, displayed::add,
            () -> statuses.add("read failed"), statuses::add);

    @Test
    void invalidatesQueuedPublishAndSerializesClearBeforeNextSong() {
        sharing.show(true);
        sharing.update("Playing");
        drain(writes);
        sharing.update("Stale Spotify response");
        sharing.update(null);
        sharing.update("Resumed");
        drain(writes);
        assertEquals(Arrays.asList("Playing", null, "Resumed"), operations);
    }

    @Test
    void closingClearsAfterTheLastPublishAndBeforeSigningOut() {
        sharing.show(true);
        sharing.update("Playing");
        drain(writes);
        sharing.update("Do not publish");
        sharing.close(() -> {
            assertEquals(Arrays.asList("Playing", null), operations);
            accountActive = false;
        });
        assertTrue(accountActive);
        drain(writes);
        assertTrue(accountActive);
        drain(ui);
        assertFalse(accountActive);
    }

    @Test
    void failedPublishReportsErrorAndCanStillBeCleared() {
        sharing.show(true);
        failWrite = true;
        sharing.update("Maybe sent");
        drain(writes);
        drain(ui);
        assertEquals(List.of("Could not share this song."), statuses);
        failWrite = false;
        sharing.show(false);
        drain(writes);
        assertEquals(Arrays.asList("Maybe sent", null), operations);
    }

    @Test
    void suppressesPreviousAccountResultsAndQueuedOperations() {
        sharing.show(true);
        drain(reads);
        sharing.update("Do not send after account switch");
        accountActive = false;
        drain(writes);
        drain(ui);
        assertTrue(operations.isEmpty());
        assertTrue(displayed.isEmpty());
    }

    @Test
    void loadsFriendsAndReportsFailedRefresh() {
        sharing.show(true);
        drain(reads);
        drain(ui);
        assertEquals("Friend", displayed.get(0).get(0).getUsername());
        assertEquals("Song", displayed.get(0).get(0).getTrack());
        failRead = true;
        sharing.refreshFriends();
        drain(reads);
        drain(ui);
        assertEquals(List.of("read failed"), statuses);
    }

    private static void drain(Queue<Runnable> queue) {
        while (!queue.isEmpty()) {
            queue.remove().run();
        }
    }
}
