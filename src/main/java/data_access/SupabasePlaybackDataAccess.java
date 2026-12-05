package data_access;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import use_case.playback.PlaybackDataAccess;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Uses the account-bound client. Ownership and friendship are checked by Supabase. */
public final class SupabasePlaybackDataAccess implements PlaybackDataAccess {
    private final SupabaseRestClient rest;

    public SupabasePlaybackDataAccess(SupabaseRestClient rest) {
        this.rest = rest;
    }

    @Override
    public void setPlayback(UUID device, String track) throws IOException {
        JsonObject args = new JsonObject();
        args.addProperty("device_id", device.toString());
        if (track == null) {
            args.add("song", JsonNull.INSTANCE);
        }
        else {
            args.addProperty("song", track);
        }
        rest.rpc("studynook_set_playback", args);
    }

    @Override
    public List<FriendPlayback> getFriendPlayback() throws IOException {
        List<FriendPlayback> friends = new ArrayList<>();
        try {
            for (JsonElement item : rest.rpc("studynook_friend_playback", new JsonObject()).getAsJsonArray()) {
                JsonObject row = item.getAsJsonObject();
                friends.add(new FriendPlayback(row.get("username").getAsString(), row.get("track").getAsString()));
            }
        }
        catch (RuntimeException exception) {
            throw new IOException("Invalid friend playback response.", exception);
        }
        return List.copyOf(friends);
    }
}
