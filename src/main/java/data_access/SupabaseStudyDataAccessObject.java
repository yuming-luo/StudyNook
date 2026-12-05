package data_access;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import entity.DailyStudyGoalResult;
import use_case.study_streak.StudyStreakSnapshotReader;
import entity.GoalType;
import entity.StudyGoal;
import use_case.delete_study_goal.DeleteStudyGoalDataAccessInterface;
import use_case.set_study_goal.SetStudyGoalDataAccessInterface;
import use_case.study_streak.StudyTargetHistoryReader;
import use_case.study_streak.StudyStorageException;
import use_case.study_streak.StudyAchievementDataAccessInterface;
import use_case.study_streak.StudyStreakDataAccessInterface;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Study persistence using the signed-in account's RLS-protected REST connection. */
public final class SupabaseStudyDataAccessObject implements SetStudyGoalDataAccessInterface,
        DeleteStudyGoalDataAccessInterface, StudyTargetHistoryReader,
        StudyStreakDataAccessInterface, StudyAchievementDataAccessInterface, StudyStreakSnapshotReader {
    private final SupabaseRestClient rest;
    private final Clock clock;

    public SupabaseStudyDataAccessObject(SupabaseRestClient rest, Clock clock) {
        this.rest = rest;
        this.clock = clock;
    }

    @Override
    public void save(StudyGoal goal) {
        JsonObject args = goalArgs(goal.getGoalType());
        args.addProperty("minutes", goal.getTargetMinutes());
        request(() -> rest.rpc("studynook_save_goal", args));
    }

    @Override
    public StudyGoal getGoal(GoalType type) {
        JsonArray rows = request(() -> rest.select("StudyGoal",
                "select=targetMinutes&goal_type=eq." + type.name()));
        return rows.isEmpty() ? null : new StudyGoal(type, rows.get(0).getAsJsonObject()
                .get("targetMinutes").getAsBigDecimal().intValueExact());
    }

    @Override
    public void deleteGoal(GoalType type) {
        if (!request(() -> rest.rpc("studynook_delete_goal", goalArgs(type))).getAsBoolean()) {
            throw new StudyStorageException("This goal no longer exists.");
        }
    }

    private JsonObject goalArgs(GoalType type) {
        JsonObject args = new JsonObject();
        args.addProperty("kind", type.name());
        args.addProperty("effective_day", LocalDate.now(clock).toString());
        return args;
    }

    @Override
    public Integer getTargetForDate(LocalDate date) {
        JsonArray rows = request(() -> rest.select("study_daily_target_history",
                "select=target_minutes&effective_date=lte." + date + "&order=effective_date.desc&limit=1"));
        if (rows.isEmpty() || rows.get(0).getAsJsonObject().get("target_minutes").isJsonNull()) {
            return null;
        }
        return rows.get(0).getAsJsonObject().get("target_minutes").getAsInt();
    }

    @Override
    public LocalDate getFirstRecordedDate() {
        JsonArray rows = request(() -> rest.select("study_daily_target_history",
                "select=effective_date&order=effective_date.asc&limit=1"));
        return rows.isEmpty() ? null : LocalDate.parse(rows.get(0).getAsJsonObject().get("effective_date").getAsString());
    }

    @Override
    public void saveFinalizedResult(DailyStudyGoalResult result) {
        JsonObject args = new JsonObject();
        args.addProperty("study_day", result.getDate().toString());
        args.addProperty("target", result.getTargetMinutes());
        args.addProperty("completed", result.getCompletedMinutes());
        request(() -> rest.rpc("studynook_save_study_result", args));
    }

    @Override
    public List<DailyStudyGoalResult> getFinalizedResults() {
        List<DailyStudyGoalResult> results = new ArrayList<>();
        int offset = 0;
        while (true) {
            int pageOffset = offset;
            JsonArray rows = request(() -> rest.select("study_daily_results",
                    "select=study_date,target_minutes,completed_minutes&order=study_date.asc&limit=200&offset=" + pageOffset));
            if (rows.isEmpty()) {
                return results;
            }
            rows.forEach(value -> {
                JsonObject row = value.getAsJsonObject();
                results.add(new DailyStudyGoalResult(LocalDate.parse(row.get("study_date").getAsString()),
                        row.get("target_minutes").getAsInt(), row.get("completed_minutes").getAsInt()));
            });
            offset += rows.size();
        }
    }

    @Override
    public void recordAchievements(Set<Integer> milestones) {
        JsonArray values = new JsonArray();
        milestones.forEach(values::add);
        JsonObject args = new JsonObject();
        args.add("milestones", values);
        request(() -> rest.rpc("studynook_unlock_study_achievements", args));
    }

    @Override
    public Snapshot refresh() {
        JsonObject args = new JsonObject();
        String zone = clock.getZone().getId();
        args.addProperty("zone_name", "Z".equals(zone) ? "UTC" : zone);
        JsonObject snapshot = request(() -> rest.rpc("studynook_refresh_focus_streak", args)).getAsJsonObject();
        List<DailyStudyGoalResult> past = new ArrayList<>();
        snapshot.getAsJsonArray("past").forEach(element -> {
            JsonObject row = element.getAsJsonObject();
            past.add(new DailyStudyGoalResult(LocalDate.parse(row.get("study_date").getAsString()),
                    row.get("target_minutes").getAsInt(), row.get("completed_minutes").getAsInt()));
        });
        return new Snapshot(LocalDate.parse(snapshot.get("today").getAsString()), past,
                snapshot.get("today_met").getAsBoolean(), getUnlockedAchievements());
    }

    @Override
    public Set<Integer> getUnlockedAchievements() {
        Set<Integer> milestones = new HashSet<>();
        request(() -> rest.select("study_achievements", "select=milestone_days"))
                .forEach(row -> milestones.add(row.getAsJsonObject().get("milestone_days").getAsInt()));
        return milestones;
    }

    private <T> T request(RestCall<T> operation) {
        try {
            return operation.execute();
        }
        catch (Exception exception) {
            throw new StudyStorageException("Could not access saved study data.", exception);
        }
    }

    @FunctionalInterface
    private interface RestCall<T> {
        T execute() throws Exception;
    }
}
