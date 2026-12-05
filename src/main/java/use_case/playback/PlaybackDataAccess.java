package use_case.playback;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

/** Playback for the signed-in account. A null track clears this device. */
public interface PlaybackDataAccess {
    void setPlayback(UUID device, String track) throws IOException;

    List<FriendPlayback> getFriendPlayback() throws IOException;

    final class FriendPlayback {
        private final String username;
        private final String track;

        public FriendPlayback(String username, String track) {
            this.username = username;
            this.track = track;
        }

        public String getUsername() {
            return username;
        }

        public String getTrack() {
            return track;
        }
    }
}
