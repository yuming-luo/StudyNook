-- Disposable PostgreSQL only, after the #77 fixture/migrations and both #65 files.
INSERT INTO auth.users (id, email, raw_user_meta_data) VALUES
    ('00000000-0000-0000-0000-000000000002', 'bob@studynook.app', '{"username":"bob"}');
INSERT INTO public.study_daily_target_history VALUES
    ('00000000-0000-0000-0000-000000000001', (now() AT TIME ZONE 'UTC')::date - 2, 20);

CREATE FUNCTION pg_temp.expect_denied(operation text) RETURNS void LANGUAGE plpgsql AS $$
BEGIN
    EXECUTE operation;
    RAISE EXCEPTION 'Expected permission denial';
EXCEPTION WHEN insufficient_privilege THEN NULL;
END;
$$;

SET ROLE anon;
SELECT pg_temp.expect_denied('SELECT public.studynook_save_goal(''DAILY'', 30, current_date)');
RESET ROLE;

SET ROLE authenticated;
SELECT set_config('request.jwt.claim.sub', '00000000-0000-0000-0000-000000000001', false);
DO $$
DECLARE day date := (now() AT TIME ZONE 'UTC')::date;
BEGIN
    PERFORM public.studynook_save_goal('DAILY', 30, day);
    PERFORM public.studynook_save_goal('DAILY', 40, day);
    PERFORM public.studynook_save_goal('WEEKLY', 120, day);
    PERFORM public.studynook_save_goal('WEEKLY', 150, day);
    IF (SELECT count(*) FROM public."StudyGoal") <> 2
        OR (SELECT "targetMinutes" FROM public."StudyGoal" WHERE goal_type = 'DAILY') <> 40
        OR (SELECT "targetMinutes" FROM public."StudyGoal" WHERE goal_type = 'WEEKLY') <> 150
        OR (SELECT count(*) FROM public.study_daily_target_history) <> 2
        OR (SELECT target_minutes FROM public.study_daily_target_history WHERE effective_date = day - 2) <> 20
        OR (SELECT target_minutes FROM public.study_daily_target_history WHERE effective_date = day) <> 40 THEN
        RAISE EXCEPTION 'Goal upserts or history preservation failed';
    END IF;
    BEGIN
        PERFORM public.studynook_save_goal('DAILY', 0, day);
        RAISE EXCEPTION 'Invalid target accepted';
    EXCEPTION WHEN invalid_parameter_value THEN NULL;
    END;
END;
$$;

SELECT pg_temp.expect_denied('INSERT INTO public."StudyGoal" (user_id,goal_type,"targetMinutes")
    VALUES (''00000000-0000-0000-0000-000000000002'',''DAILY'',60)');
SELECT pg_temp.expect_denied('UPDATE public."StudyGoal" SET "targetMinutes" = 1');
SELECT pg_temp.expect_denied('DELETE FROM public."StudyGoal"');
SELECT pg_temp.expect_denied('INSERT INTO public.study_daily_target_history VALUES (auth.uid(),current_date,60)');
SELECT pg_temp.expect_denied('SELECT public.studynook_save_study_result(current_date - 2,20,20)');
SELECT pg_temp.expect_denied('SELECT public.studynook_unlock_study_achievements(ARRAY[3])');
RESET ROLE;

CREATE FUNCTION pg_temp.fail_history_write() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Test-induced history failure' USING ERRCODE = '23514';
END;
$$;
CREATE TRIGGER test_fail_history BEFORE INSERT OR UPDATE ON public.study_daily_target_history
    FOR EACH ROW EXECUTE FUNCTION pg_temp.fail_history_write();

SET ROLE authenticated;
DO $$
DECLARE day date := (now() AT TIME ZONE 'UTC')::date;
BEGIN
    BEGIN
        PERFORM public.studynook_save_goal('DAILY', 70, day);
        RAISE EXCEPTION 'History failure failed to abort save';
    EXCEPTION WHEN check_violation THEN NULL;
    END;
    BEGIN
        PERFORM public.studynook_delete_goal('DAILY', day);
        RAISE EXCEPTION 'History failure failed to abort delete';
    EXCEPTION WHEN check_violation THEN NULL;
    END;
    IF (SELECT count(*) FROM public."StudyGoal" WHERE goal_type = 'DAILY') <> 1
        OR (SELECT "targetMinutes" FROM public."StudyGoal" WHERE goal_type = 'DAILY') <> 40
        OR (SELECT target_minutes FROM public.study_daily_target_history WHERE effective_date = day) <> 40 THEN
        RAISE EXCEPTION 'Atomic rollback failed';
    END IF;
END;
$$;
RESET ROLE;
DROP TRIGGER test_fail_history ON public.study_daily_target_history;

-- Exercise future accrual with controlled data. Live clients have no such grant.
GRANT EXECUTE ON FUNCTION public.studynook_save_study_result(date,integer,integer),
    public.studynook_unlock_study_achievements(integer[]) TO authenticated;
SET ROLE authenticated;
DO $$
DECLARE day date := (now() AT TIME ZONE 'UTC')::date;
BEGIN
    PERFORM public.studynook_save_study_result(day - 2, 20, 25);
    PERFORM public.studynook_save_study_result(day - 2, 20, 0);
    PERFORM public.studynook_unlock_study_achievements(ARRAY[3,3,7]);
    IF NOT public.studynook_delete_goal('DAILY', day)
        OR public.studynook_delete_goal('DAILY', day)
        OR NOT public.studynook_delete_goal('WEEKLY', day) THEN
        RAISE EXCEPTION 'Delete did not distinguish present and missing goals';
    END IF;
    IF EXISTS (SELECT 1 FROM public."StudyGoal")
        OR (SELECT count(*) FROM public.study_daily_target_history) <> 2
        OR NOT EXISTS (SELECT 1 FROM public.study_daily_target_history
            WHERE effective_date = day AND target_minutes IS NULL)
        OR (SELECT count(*) FROM public.study_daily_results) <> 1
        OR NOT EXISTS (SELECT 1 FROM public.study_daily_results WHERE target_minutes = 20 AND completed_minutes = 25)
        OR (SELECT count(*) FROM public.study_achievements) <> 2 THEN
        RAISE EXCEPTION 'Deletion changed prior results/achievements or duplicated history';
    END IF;
    PERFORM public.studynook_save_goal('DAILY', 60, day);
END;
$$;
SELECT pg_temp.expect_denied('UPDATE public.study_daily_results SET completed_minutes=0');
SELECT pg_temp.expect_denied('DELETE FROM public.study_achievements');
SELECT set_config('request.jwt.claim.sub', '00000000-0000-0000-0000-000000000002', false);
DO $$
DECLARE day date := (now() AT TIME ZONE 'UTC')::date;
BEGIN
    IF EXISTS (SELECT 1 FROM public."StudyGoal") OR EXISTS (SELECT 1 FROM public.study_daily_target_history)
        OR EXISTS (SELECT 1 FROM public.study_daily_results) OR EXISTS (SELECT 1 FROM public.study_achievements)
        OR public.studynook_delete_goal('DAILY', day) THEN
        RAISE EXCEPTION 'A second account saw or modified another account''s records';
    END IF;
    PERFORM public.studynook_save_goal('DAILY', 15, day);
    IF (SELECT count(*) FROM public."StudyGoal" WHERE user_id = auth.uid() AND "targetMinutes" = 15) <> 1 THEN
        RAISE EXCEPTION 'RPC owner was not derived from authenticated identity';
    END IF;
END;
$$;
SELECT set_config('request.jwt.claim.sub', '', false);
SELECT pg_temp.expect_denied('SELECT public.studynook_save_goal(''DAILY'', 30, current_date)');
RESET ROLE;
