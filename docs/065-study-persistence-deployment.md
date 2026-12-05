# Issue 65 study persistence deployment

Keep the app closed while deploying. Use the project database owner in Supabase SQL Editor. Issue 77 is a prerequisite and already deployed. Leave migrations 066 and 077 in place.

## Read-only preflight

```sql
SELECT to_regclass('public."StudyGoal"') AS study_goal,
       to_regclass('public.study_daily_target_history') AS target_history,
       to_regclass('public.study_daily_results') AS daily_results,
       to_regclass('public.study_achievements') AS achievements;

SELECT policyname, roles, cmd
FROM pg_policies WHERE schemaname = 'public' AND tablename = 'StudyGoal';

SELECT count(*) AS conflicting_or_invalid_goals FROM (
    SELECT user_id, goal_type
    FROM public."StudyGoal" GROUP BY user_id, goal_type
    HAVING count(*) > 1 OR user_id IS NULL OR goal_type IS NULL
        OR count(*) FILTER (WHERE "targetMinutes" IS NULL OR "targetMinutes" < 1
                            OR "targetMinutes" > 2147483647) > 0
) AS conflicts;

SELECT count(*) AS auth_users_without_profiles
FROM auth.users a
WHERE NOT EXISTS (SELECT 1 FROM public."UserAccount" p WHERE p.user_id = a.id);
```

Expect the StudyGoal table and its Issue 77 owner policy, zero conflicts, zero missing profiles, and the three new tables absent for a fresh deployment. Also check whether the owner/type constraint or RPCs already exist if deployment has been attempted. Stop and review unexpected existing objects or rows. Existing legitimate goals are left intact. If goals already exist, review the correct history start date for those rows before deployment because the migration cannot reconstruct earlier targets.

## Order

Execute each entire file in the following order. Both contain their own transactions.

1. `src/main/resources/db/migration/065_study_persistence.sql` adds the StudyGoal owner/type uniqueness constraint and the history, result, and achievement tables with RLS enabled.
2. `src/main/resources/db/migration/065_02_study_rest_access.sql` adds owner-only SELECT policies, authenticated goal RPCs, and the accrual RPC definitions. The same transaction revokes direct goal mutations. Deploy this with the #65 app because direct REST goal writes will be denied.

The narrow RPCs use a fixed empty search path, qualified table references, and the verified Auth subject. The UI supplies the device-local effective date. The server bounds that date to one day on either side of UTC so local dates near midnight are supported. Daily changes update one history row per date and weekly changes leave history alone. Goal deletion preserves existing results and achievements.

The current app has no trustworthy durable Focus Session source. Both the application start-up wiring and production RPC grants gate new streak results and achievements. Review the terminal-session contract and complete durable activity integration before enabling either writer. The local PostgreSQL test uses controlled historical data and a grant that applies only to the disposable database. Existing results and unlocked achievements remain readable. Current and longest streaks are derived from stored results and the reference date. A client still needs a session before reading any feature table.

## Post-deployment catalog checks

Run these as read-only queries. SQL Editor's privileged role cannot establish authenticated isolation.

```sql
SELECT tablename, policyname, roles, cmd
FROM pg_policies WHERE schemaname='public'
  AND tablename IN ('StudyGoal','study_daily_target_history','study_daily_results','study_achievements')
ORDER BY tablename, policyname;

SELECT has_column_privilege('authenticated', 'public."StudyGoal"', 'targetMinutes', 'UPDATE')
           AS direct_goal_update,
       has_table_privilege('authenticated', 'public."StudyGoal"', 'DELETE') AS direct_goal_delete,
       has_function_privilege('authenticated', 'public.studynook_save_goal(public.goaltype,integer,date)', 'EXECUTE')
           AS authenticated_goal_save,
       has_function_privilege('anon', 'public.studynook_save_goal(public.goaltype,integer,date)', 'EXECUTE')
           AS anonymous_goal_save,
       has_function_privilege('authenticated', 'public.studynook_save_study_result(date,integer,integer)', 'EXECUTE')
           AS live_result_writer_enabled,
       has_function_privilege('authenticated', 'public.studynook_unlock_study_achievements(integer[])', 'EXECUTE')
           AS live_badge_writer_enabled;
```

Expect one owner SELECT policy per new table and the Issue 77 StudyGoal owner policy. Only `authenticated_goal_save` should be true in the second query.

## Manual checks with existing accounts

1. Run `app.Launcher` and sign in as `tingtest`. Set daily 45 and weekly 150. Switch goal types and confirm each saved target. Change the daily goal to 60. Try zero and a nonnumeric input.
2. Log out, sign in again, quit the app entirely, and relaunch. Confirm both targets are retained. The Study History sample is gone. An empty history should create no permanent results or achievements.
3. Sign in as `tingtest2`. Confirm the first account's goals are hidden. Create a different daily goal, edit it, and delete it. Confirm the first account's goals remain. If using Evaluate Expression with the signed-in REST client, select a known peer's StudyGoal by its owner ID and expect an empty list. Direct PATCH/DELETE requests must fail even for an owned goal.
4. As `tingtest`, delete the daily goal and try deleting it again. Confirm weekly is unaffected. Delete weekly separately. Restart and confirm both deletions persisted. In SQL Editor, inspect only aggregate or test-account history to confirm a same-day daily deletion leaves one null-target history row.
5. After logout, attempt a read using the earlier study client and confirm it refuses the request. Use isolated data to verify streak/achievement retention until real Focus Session integration enables awards.

## Emergency containment

A failed transaction rolls back its own file. If the files have committed and you need to stop goal mutations, revoke execution of the two goal RPCs in one transaction:

```sql
BEGIN;
REVOKE EXECUTE ON FUNCTION public.studynook_save_goal(public.goaltype, integer, date),
    public.studynook_delete_goal(public.goaltype, date) FROM authenticated;
COMMIT;
```

This contains writes and preserves data. It does not restore the previous configuration. Keep RLS and direct write revocations in place. If read access also needs to stop, explicitly revoke SELECT on StudyGoal and the three new tables for authenticated users. Fix and retest before restoring only the grants the app requires. Keep #77 and teammate features in place.
