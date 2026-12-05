-- Run after 085_focus_session_integration.sql on the disposable legacy fixture.
SET ROLE anon;
DO $$
BEGIN
    PERFORM public.studynook_refresh_focus_streak('UTC');
    RAISE EXCEPTION 'anonymous refresh allowed';
EXCEPTION WHEN insufficient_privilege THEN NULL;
END;
$$;
RESET ROLE;

SET ROLE authenticated;
SELECT set_config('request.jwt.claim.sub', '00000000-0000-0000-0000-000000000001', false);
DO $$
DECLARE
    started timestamptz := date_trunc('minute', now()) - interval '2 minutes';
    finished timestamptz := started + interval '35 seconds';
    key uuid := '00000000-0000-0000-0000-000000000085';
    snapshot jsonb;
BEGIN
    IF (SELECT count(*) FROM public.study_sessions WHERE session_uuid IS NULL AND duration_minutes = 4) <> 3 THEN
        RAISE EXCEPTION 'legacy rows changed';
    END IF;
    IF public.studynook_save_focus_session(key, started, finished, 31, 'Tea', 'MANUAL', 'UTC') <> 'saved' THEN
        RAISE EXCEPTION 'save failed';
    END IF;
    IF public.studynook_save_focus_session(key, started, finished, 31, 'Tea', 'MANUAL', 'UTC') <> 'saved' THEN
        RAISE EXCEPTION 'exact retry failed';
    END IF;
    IF (SELECT count(*) FROM public.study_sessions WHERE session_uuid = key AND active_seconds = 31) <> 1 THEN
        RAISE EXCEPTION 'saved row is missing or duplicated';
    END IF;
    IF public.studynook_save_focus_session(key, started, finished, 32, 'Tea', 'MANUAL', 'UTC') <> 'conflict' THEN
        RAISE EXCEPTION 'conflicting retry allowed';
    END IF;
    IF public.studynook_save_focus_session(gen_random_uuid(), started, finished, 31, 'Tea', 'MANUAL', 'UTC') <> 'conflict' THEN
        RAISE EXCEPTION 'overlapping replay allowed';
    END IF;
    IF public.studynook_save_focus_session(gen_random_uuid(), started - interval '5 days',
        finished - interval '5 days', 31, 'Tea', 'MANUAL', 'UTC') <> 'finalized' THEN
        RAISE EXCEPTION 'late backfill allowed';
    END IF;
    BEGIN
        PERFORM public.studynook_save_focus_session(gen_random_uuid(), started, finished, 1000, NULL, 'MANUAL', 'UTC');
        RAISE EXCEPTION 'invalid active seconds allowed';
    EXCEPTION WHEN invalid_parameter_value THEN NULL;
    END;
    BEGIN
        UPDATE public.study_sessions SET active_seconds = 200;
        RAISE EXCEPTION 'direct mutation allowed';
    EXCEPTION WHEN insufficient_privilege THEN NULL;
    END;
    BEGIN
        PERFORM public.studynook_unlock_study_achievements(ARRAY[365]);
        RAISE EXCEPTION 'arbitrary achievement allowed';
    EXCEPTION WHEN insufficient_privilege THEN NULL;
    END;
    BEGIN
        PERFORM public.studynook_save_study_result(current_date - 1, 1, 10);
        RAISE EXCEPTION 'arbitrary result allowed';
    EXCEPTION WHEN insufficient_privilege THEN NULL;
    END;
    snapshot := public.studynook_refresh_focus_streak('UTC');
    IF jsonb_array_length(snapshot->'past') <> 4 OR (snapshot->>'today_met')::boolean THEN
        RAISE EXCEPTION 'past results, missed day, or goal gap incorrect';
    END IF;
    PERFORM public.studynook_refresh_focus_streak('UTC');
    IF (SELECT count(*) FROM public.study_achievements WHERE milestone_days = 3) <> 1
        OR (SELECT count(*) FROM public.study_daily_results) <> 4 THEN
        RAISE EXCEPTION 'derived results or achievement not stored exactly once';
    END IF;
    PERFORM public.studynook_save_goal('DAILY', 5, current_date);
    PERFORM public.studynook_delete_goal('DAILY', current_date);
    PERFORM public.studynook_refresh_focus_streak('UTC');
    IF (SELECT count(*) FROM public.study_achievements WHERE milestone_days = 3) <> 1
        OR (SELECT count(*) FROM public.study_daily_results WHERE target_minutes = 4) <> 4 THEN
        RAISE EXCEPTION 'goal edits/deletion changed finalized results or achievements';
    END IF;
END;
$$;

SELECT set_config('request.jwt.claim.sub', '00000000-0000-0000-0000-000000000002', false);
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM public.study_sessions)
        OR EXISTS (SELECT 1 FROM public.study_daily_results)
        OR EXISTS (SELECT 1 FROM public.study_daily_target_history)
        OR EXISTS (SELECT 1 FROM public.study_achievements) THEN
        RAISE EXCEPTION 'cross-account row visible';
    END IF;
    PERFORM public.studynook_refresh_focus_streak('UTC');
    IF EXISTS (SELECT 1 FROM public.study_achievements) THEN
        RAISE EXCEPTION 'cross-account achievement accrued';
    END IF;
END;
$$;
RESET ROLE;
