# Issue #85 deployment and verification

Deploy during a short handoff to the updated Launcher. The migration replaces direct authenticated inserts with the save RPC. Older builds will be unable to save new sessions after deployment. Apply #85 only after the #77 authentication/security and both #65 study migrations are present. No changes are needed to the separately named FocusSessions table.

## Read-only preflight

Run in Supabase SQL Editor. Save the aggregate row count and inspect the returned definitions. Expect a legacy study_sessions schema with bigint id, UUID user_id, timestamp without time zone start_time, integer duration_minutes, and nullable drink. If the table is absent, #85 creates it. If new #85 columns or RPCs already exist, stop and verify the deployment instead of rerunning the migration.

```sql
SELECT to_regclass('public.study_sessions') AS sessions,
       to_regclass('public.study_daily_target_history') AS targets,
       to_regclass('public.study_daily_results') AS results,
       to_regclass('public.study_achievements') AS achievements,
       to_regprocedure('public.studynook_refresh_focus_streak(text)') AS issue_85_rpc;

SELECT column_name, data_type, is_nullable
FROM information_schema.columns
WHERE table_schema = 'public' AND table_name = 'study_sessions'
ORDER BY ordinal_position;

SELECT conname, pg_get_constraintdef(oid)
FROM pg_constraint WHERE conrelid = to_regclass('public.study_sessions');

SELECT policyname, roles, cmd, qual, with_check
FROM pg_policies WHERE schemaname = 'public' AND tablename = 'study_sessions';

-- Run only if the legacy table exists.
SELECT count(*) AS legacy_rows, count(*) FILTER (WHERE duration_minutes < 0) AS invalid_rows
FROM public.study_sessions;
```

Confirm every authenticated or public SELECT policy on the pre-existing table limits rows to the authenticated owner. PostgreSQL combines permissive policies with OR. Investigate any broader policy before deploying.

## Apply and verify

Run the entire `085_focus_session_integration.sql` file once as a single script. It contains its own transaction. Start the updated Launcher after the migration is committed. If REST reports that the new functions are missing after successful DDL, check the PostgREST schema cache before retrying saves.

```sql
SELECT count(*) FILTER (WHERE session_uuid IS NULL) AS legacy_rows,
       count(*) FILTER (WHERE session_uuid IS NOT NULL) AS new_rows
FROM public.study_sessions;

SELECT c.relrowsecurity AS rls_enabled
FROM pg_class c WHERE c.oid = 'public.study_sessions'::regclass;

SELECT grantee, privilege_type FROM information_schema.role_table_grants
WHERE table_schema = 'public' AND table_name = 'study_sessions'
  AND grantee IN ('anon', 'authenticated', 'PUBLIC');

SELECT role,
       has_function_privilege(role, 'public.studynook_save_focus_session(uuid,timestamptz,timestamptz,integer,text,text,text)', 'EXECUTE') AS save_session,
       has_function_privilege(role, 'public.studynook_refresh_focus_streak(text)', 'EXECUTE') AS refresh_streak,
       has_function_privilege(role, 'public.studynook_save_study_result(date,integer,integer)', 'EXECUTE') AS raw_result,
       has_function_privilege(role, 'public.studynook_unlock_study_achievements(integer[])', 'EXECUTE') AS raw_awards
FROM (VALUES ('anon'), ('authenticated')) r(role);
```

The legacy count should match preflight if no one wrote concurrently. Expect RLS enabled, authenticated SELECT only, and new RPC execution for authenticated only. Both old raw writes should remain denied to both roles. SQL Editor has elevated privileges. Use actual signed-in Launcher sessions for the user isolation checks.

The record keeps its local start date and zone plus the start and end instants. Weekly totals start on Monday, and legacy dates and minutes remain as recorded. Refresh closes historical target days earlier than the earlier of local today and the previous UTC calendar day. Requests within that window can arrive late. New older submissions are rejected while identical retries of recorded sessions still succeed. Keep the same study time zone during verification. The server validates the time window, duration, overlaps, ownership and duplicate payloads, then derives streaks and awards from stored data. The desktop timer supplies the underlying study activity.

## Manual Launcher checklist

1. Sign in to a dedicated test account. Create a small daily goal and a weekly goal. Note existing History and progress.
2. Finish a short countdown. End another short count-up after pausing and resuming twice. Two sessions with 35 and 30 active seconds should increase aggregate study time by one minute. Confirm that the pause time is excluded.
3. Check that History and Goal Progress update after the success message. Filter History to today's date and verify automatic refresh respects that filter. Check both goal periods and manual History refresh.
4. Pause a positive-time session for the existing 15-minute timeout. Verify it is recorded once. Start and immediately end a fresh session before the first tick. Verify no new row.
5. Disconnect the network before finishing a test session. Verify the failure is visible, the timer and navigation respond, and totals do not change until the save succeeds. Reconnect and click Retry save. Verify the same completion produces one History row. While a save is still pending, check that logout and closing offer a chance to stay and retry.
6. Verify today's streak updates when the daily target is reached. Edit or delete today's goal and verify it recalculates without changing previously finalized results. Confirm any already unlocked milestone remains. The disposable fixture checks a three-day award, a missed day, days without a goal and retention. Use disposable fixtures for longer milestones.
7. Log out, sign in as the other dedicated account, and verify the first account's records do not appear. Repeat with a slow read in flight during logout. Restart Launcher and sign in again as the first account to verify persisted History, progress, streak and awards.
8. Smoke-test Focus Session timer controls and animations, Weather, Friends and Google Calendar.

Pending failed saves are held in memory for the signed-in session. Closing or logging out after confirming the warning discards unconfirmed work. If there is a server response loss, the saved row may already be present. Verify through History after reconnecting.

## Disposable test order

Apply `077_fixture.sql`, `066_friends_relationship_constraints.sql`, `077_01_auth_profiles.sql`, `077_02_feature_access.sql`, `065_study_persistence.sql`, `065_02_study_rest_access.sql`, `085_legacy_sessions_fixture.sql`, `085_focus_session_integration.sql` and `085_focus_session_assertions.sql`, in that order. For the concurrency test, run `085ConcurrentSessions.java` in Java 11 source-file mode with the PostgreSQL JDBC driver on the classpath and the disposable JDBC URL as its only argument. It uses the fixture role `study_test` and expects no password.
