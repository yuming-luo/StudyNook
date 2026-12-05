package data_access;

import entity.DailyStudyGoalResult;
import entity.GoalType;
import entity.StudyGoal;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.Buffer;
import org.junit.jupiter.api.Test;
import use_case.session.AuthenticatedSession;
import use_case.session.UserSession;
import use_case.study_streak.StudyStorageException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SupabaseStudyDataAccessObjectTest {
    private static final Instant NOW = Instant.parse("2026-12-02T12:00:00Z");
    private final UserSession session = new UserSession();
    private final UUID user = UUID.randomUUID();
    private final List<Request> sent = new ArrayList<>();

    @Test
    void goalRpcUsesSessionIdentityAndDistinguishesMissingAndFailedOperations() throws Exception {
        signIn(user);
        SupabaseStudyDataAccessObject dao = dao("null", "[{\"targetMinutes\":45}]", "null", "true", "false", "error");
        dao.save(new StudyGoal(GoalType.DAILY, 45));
        assertEquals(45, dao.getGoal(GoalType.DAILY).getTargetMinutes());
        dao.save(new StudyGoal(GoalType.WEEKLY, 150));
        dao.deleteGoal(GoalType.DAILY);
        assertEquals("This goal no longer exists.",
                assertThrows(StudyStorageException.class, () -> dao.deleteGoal(GoalType.DAILY)).getMessage());
        assertEquals("Could not access saved study data.",
                assertThrows(StudyStorageException.class, () -> dao.save(new StudyGoal(GoalType.DAILY, 50))).getMessage());
        assertEquals("/rest/v1/rpc/studynook_save_goal", sent.get(0).url().encodedPath());
        assertEquals("POST", sent.get(0).method());
        assertEquals("Bearer access", sent.get(0).header("Authorization"));
        Buffer body = new Buffer();
        sent.get(0).body().writeTo(body);
        assertEquals("{\"kind\":\"DAILY\",\"effective_day\":\"2026-12-02\",\"minutes\":45}", body.readUtf8());
    }

    @Test
    void loadsHistoryResultsAndAchievementsAndSendsAccrualWritesAsRpc() {
        signIn(user);
        SupabaseStudyDataAccessObject dao = dao("[{\"target_minutes\":null}]",
                "[{\"effective_date\":\"2026-12-01\"}]", "null",
                "[{\"study_date\":\"2026-12-01\",\"target_minutes\":20,\"completed_minutes\":30}]", "[]",
                "null", "[{\"milestone_days\":3}]");
        LocalDate date = LocalDate.of(2026, 12, 1);
        assertNull(dao.getTargetForDate(date));
        assertEquals(date, dao.getFirstRecordedDate());
        dao.saveFinalizedResult(new DailyStudyGoalResult(date, 20, 30));
        assertEquals(30, dao.getFinalizedResults().get(0).getCompletedMinutes());
        dao.recordAchievements(Set.of(3));
        assertEquals(Set.of(3), dao.getUnlockedAchievements());
        assertEquals("/rest/v1/rpc/studynook_save_study_result", sent.get(2).url().encodedPath());
        assertEquals("/rest/v1/rpc/studynook_unlock_study_achievements", sent.get(5).url().encodedPath());
    }

    @Test
    void staleDaoCannotSendRequestsAfterLogoutOrAccountSwitch() {
        signIn(user);
        SupabaseStudyDataAccessObject dao = dao();
        session.clear();
        assertThrows(StudyStorageException.class, () -> dao.getGoal(GoalType.DAILY));
        signIn(UUID.randomUUID());
        assertThrows(StudyStorageException.class, () -> dao.save(new StudyGoal(GoalType.DAILY, 45)));
        assertTrue(sent.isEmpty());
    }

    private void signIn(UUID id) {
        session.setAuthenticatedSession(new AuthenticatedSession(id, "access", "refresh", Instant.now().plusSeconds(3600)));
    }

    private SupabaseStudyDataAccessObject dao(String... responses) {
        OkHttpClient http = new OkHttpClient.Builder().addInterceptor(chain -> {
            String response = responses[sent.size()];
            sent.add(chain.request());
            return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(response.equals("error") ? 403 : 200).message("Fixture")
                    .body(ResponseBody.create(response, null)).build();
        }).build();
        return new SupabaseStudyDataAccessObject(new SupabaseRestClient(http, session, user), Clock.fixed(NOW, ZoneOffset.UTC));
    }
}
