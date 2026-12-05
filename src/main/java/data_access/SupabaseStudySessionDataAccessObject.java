package data_access;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import use_case.view_study_history.StudyHistoryEntry;
import use_case.view_study_history.StudySessionDataAccessInterface;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public final class SupabaseStudySessionDataAccessObject implements StudySessionDataAccessInterface {
    private final SupabaseRestClient client;
    private final UUID userId;

    public SupabaseStudySessionDataAccessObject(SupabaseRestClient client, UUID userId) {
        this.client = client;
        this.userId = userId;
    }

    @Override
    public void addSession(StudyHistoryEntry session) {
        JsonObject args = new JsonObject();
        args.addProperty("session_key", session.getSessionId().toString());
        args.addProperty("started", session.getStarted().toString());
        args.addProperty("ended", session.getEnded().toString());
        args.addProperty("seconds_active", session.getActiveSeconds());
        args.addProperty("drink_name", session.getDrink());
        args.addProperty("reason", session.getEndReason());
        args.addProperty("zone_name", session.getZone().getId().equals("Z") ? "UTC" : session.getZone().getId());

        String outcome;
        try {
            outcome = client.rpc("studynook_save_focus_session", args).getAsString();
        }
        catch (Exception failure) {
            throw new IllegalStateException("Could not save study session. Retry when connected.", failure);
        }
        if ("finalized".equals(outcome)) {
            throw new IllegalStateException("This study day has already been finalized.");
        }
        if (!"saved".equals(outcome)) {
            throw new IllegalStateException("This session conflicts with an existing study record.");
        }
    }

    @Override
    public List<StudyHistoryEntry> getCompletedSessions() {
        List<StudyHistoryEntry> sessions = new ArrayList<>();
        long lastId = Long.MIN_VALUE;
        try {
            while (true) {
                String query = "select=id,start_time,duration_minutes,active_seconds,drink"
                        + "&user_id=eq." + userId + "&id=gt." + lastId + "&order=id.asc&limit=200";
                var page = client.select("study_sessions", query);
                if (page.isEmpty()) {
                    break;
                }
                for (JsonElement element : page) {
                    JsonObject row = element.getAsJsonObject();
                    JsonElement drink = row.get("drink");
                    JsonElement seconds = row.get("active_seconds");
                    long duration = seconds == null || seconds.isJsonNull()
                            ? row.get("duration_minutes").getAsLong() * 60 : seconds.getAsLong();
                    sessions.add(new StudyHistoryEntry(LocalDateTime.parse(row.get("start_time").getAsString()),
                            duration, drink == null || drink.isJsonNull() ? null : drink.getAsString()));
                    lastId = row.get("id").getAsLong();
                }
            }
            sessions.sort(Comparator.comparing(StudyHistoryEntry::getStartTime).reversed());
            return sessions;
        }
        catch (Exception failure) {
            throw new IllegalStateException("Could not load study history.", failure);
        }
    }
}
