package data_access;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import okhttp3.OkHttpClient;
import org.junit.jupiter.api.Test;
import use_case.session.UserSession;
import use_case.view_study_history.StudyHistoryEntry;

import java.io.IOException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SupabaseFocusSessionPersistenceTest {
    private final UUID account = UUID.randomUUID();
    private final List<JsonObject> saves = new ArrayList<>();
    private final List<String> queries = new ArrayList<>();
    private final SupabaseRestClient rest = new SupabaseRestClient(new OkHttpClient(), new UserSession()) {
        @Override
        public JsonElement rpc(String function, JsonObject args) throws IOException {
            assertEquals("studynook_save_focus_session", function);
            saves.add(args.deepCopy());
            if (saves.size() == 1) {
                throw new IOException("simulated response loss");
            }
            return new JsonPrimitive("saved");
        }

        @Override
        public JsonArray select(String table, String query) {
            assertEquals("study_sessions", table);
            queries.add(query);
            JsonArray rows = new JsonArray();
            if (queries.size() <= 2) {
                JsonObject row = new JsonObject();
                row.addProperty("id", queries.size());
                row.addProperty("start_time", "2026-12-0" + queries.size() + "T12:00:00");
                row.addProperty("duration_minutes", 6);
                if (queries.size() == 2) {
                    row.addProperty("active_seconds", 40);
                }
                rows.add(row);
            }
            return rows;
        }
    };
    private final SupabaseStudySessionDataAccessObject dao = new SupabaseStudySessionDataAccessObject(rest, account);

    @Test
    void retriesSendIdenticalIdentityAndPayloadAfterResponseLoss() {
        Instant started = Instant.parse("2026-12-01T12:00:00Z");
        UUID session = UUID.randomUUID();
        StudyHistoryEntry record = StudyHistoryEntry.completed(session, started, started.plusSeconds(40),
                ZoneOffset.UTC, 40, null, "MANUAL");
        assertThrows(IllegalStateException.class, () -> dao.addSession(record));
        assertDoesNotThrow(() -> dao.addSession(record));
        assertEquals(saves.get(0), saves.get(1));
        assertEquals(session.toString(), saves.get(1).get("session_key").getAsString());
    }

    @Test
    void readsPastShortPagesAndCombinesExactAndLegacyRecords() {
        List<StudyHistoryEntry> history = dao.getCompletedSessions();
        assertEquals(2, history.size());
        assertEquals(40, history.get(0).getActiveSeconds());
        assertEquals(360, history.get(1).getActiveSeconds());
        assertEquals(3, queries.size());
        assertTrue(queries.get(1).contains("id=gt.1"));
        assertTrue(queries.get(2).contains("id=gt.2"));
        assertTrue(queries.stream().allMatch(query -> query.contains("user_id=eq." + account)));
    }
}
