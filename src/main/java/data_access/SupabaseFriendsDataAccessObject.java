package data_access;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import entity.FriendRequest;
import entity.FriendRequest.Status;
import use_case.friends.FriendsDataAccessInterface;
import use_case.friends.FriendsStorageException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Authenticated Friends storage. The database decides ownership from the bearer token. */
public final class SupabaseFriendsDataAccessObject implements FriendsDataAccessInterface {
    private final SupabaseRestClient rest;
    private final String username;

    public SupabaseFriendsDataAccessObject(SupabaseRestClient rest, String username) {
        this.rest = rest;
        this.username = username;
    }

    @Override
    public List<String> findUsernames(String query) {
        JsonObject args = new JsonObject();
        args.addProperty("search_term", query);
        List<String> results = new ArrayList<>();
        try {
            for (var value : rest.rpc("studynook_find_usernames", args).getAsJsonArray()) {
                String name = value.getAsJsonObject().get("username").getAsString();
                if (!username.equals(name)) {
                    results.add(name);
                }
            }
            return results;
        }
        catch (IOException | RuntimeException failure) {
            throw new FriendsStorageException(failure);
        }
    }

    @Override
    public List<FriendRequest> findRequests(String participant) {
        requireActor(participant);
        JsonObject args = new JsonObject();
        List<FriendRequest> results = new ArrayList<>();
        while (true) {
            List<FriendRequest> page = relationships(args);
            if (page.isEmpty()) {
                return results;
            }
            results.addAll(page);
            args.addProperty("after_id", page.get(page.size() - 1).getRequestId().toString());
        }
    }

    @Override
    public FriendRequest findBetween(String first, String second) {
        requireActor(first);
        JsonObject args = new JsonObject();
        args.addProperty("peer_name", second);
        List<FriendRequest> rows = relationships(args);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private List<FriendRequest> relationships(JsonObject args) {
        try {
            JsonArray rows = rest.rpc("studynook_friend_relationships", args).getAsJsonArray();
            List<FriendRequest> results = new ArrayList<>();
            for (var value : rows) {
                JsonObject row = value.getAsJsonObject();
                String state = row.get("status").getAsString();
                results.add(new FriendRequest(UUID.fromString(row.get("request_id").getAsString()),
                        row.get("sender_username").getAsString(), row.get("receiver_username").getAsString(),
                        "REJECTED".equals(state) ? Status.DECLINED : Status.valueOf(state)));
            }
            return results;
        }
        catch (IOException | RuntimeException failure) {
            throw new FriendsStorageException(failure);
        }
    }

    @Override
    public boolean replace(String first, String second, FriendRequest expected, FriendRequest replacement) {
        requireActor(first);
        String operation = replacement == null ? "REMOVE" : operation(replacement.getStatus());
        JsonObject args = new JsonObject();
        args.addProperty("operation", operation);
        args.addProperty("peer_name", second);
        if (expected != null) {
            args.addProperty("expected_request_id", expected.getRequestId().toString());
        }
        String result;
        try {
            result = rest.rpc("studynook_change_friend_request", args).getAsString();
        }
        catch (IOException | RuntimeException failure) {
            throw new FriendsStorageException(failure);
        }
        switch (result) {
            case "ok": return true;
            case "conflict": return false;
            case "invalid_peer": throw new IllegalArgumentException("Select a registered user.");
            default: throw new FriendsStorageException(new IOException("Unexpected Friends response."));
        }
    }

    private void requireActor(String actor) {
        if (!username.equals(actor)) {
            throw new IllegalArgumentException("The Friends account has changed.");
        }
    }

    private static String operation(Status status) {
        switch (status) {
            case PENDING: return "SEND";
            case ACCEPTED: return "ACCEPT";
            case DECLINED: return "DECLINE";
            default: throw new AssertionError(status);
        }
    }
}
