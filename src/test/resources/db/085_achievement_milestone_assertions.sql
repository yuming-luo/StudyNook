-- Disposable test only. Run after 085_focus_session_assertions.sql.
BEGIN;
SET LOCAL TIME ZONE 'UTC';

-- Ten distinct accounts. For every milestone, seed one streak just below it
-- and one exactly at it. Leave four missed days after both streaks.
INSERT INTO auth.users(id, email, raw_user_meta_data)
SELECT ('00000000-0000-0000-0000-' || lpad(n::text, 12, '0'))::uuid,
       'milestone' || n || '@studynook.app',
       jsonb_build_object('username', 'milestone' || n)
FROM generate_series(101, 110) n;

INSERT INTO public.study_daily_target_history(user_id, effective_date, target_minutes)
SELECT ('00000000-0000-0000-0000-' || lpad((100 + ord)::text, 12, '0'))::uuid,
       current_date - (days + 4), 1
FROM unnest(ARRAY[2,3,6,7,29,30,179,180,364,365]) WITH ORDINALITY m(days, ord);

INSERT INTO public.study_sessions(user_id, start_time, duration_minutes)
SELECT history.user_id, day::timestamp, 1
FROM public.study_daily_target_history history
CROSS JOIN LATERAL generate_series(history.effective_date, current_date - 5, interval '1 day') day
WHERE history.user_id::text LIKE '00000000-0000-0000-0000-00000000010_'
   OR history.user_id = '00000000-0000-0000-0000-000000000110';

SET LOCAL ROLE authenticated;
DO $$
DECLARE
    days integer;
    n integer := 100;
    actor uuid;
    snapshot jsonb;
    expected integer[];
BEGIN
    FOREACH days IN ARRAY ARRAY[2,3,6,7,29,30,179,180,364,365] LOOP
        n := n + 1;
        actor := ('00000000-0000-0000-0000-' || lpad(n::text, 12, '0'))::uuid;
        PERFORM set_config('request.jwt.claim.sub', actor::text, true);
        SELECT ARRAY(SELECT milestone FROM unnest(ARRAY[3,7,30,180,365]) milestone
                     WHERE milestone <= days ORDER BY milestone) INTO expected;

        snapshot := public.studynook_refresh_focus_streak('UTC');
        IF (snapshot->>'today_met')::boolean
            OR (SELECT count(*) FROM public.study_daily_results WHERE completed_minutes >= target_minutes) <> days
            OR (SELECT count(*) FROM public.study_daily_results WHERE completed_minutes < target_minutes) < 1 THEN
            RAISE EXCEPTION 'Derived daily results incorrect for a % day streak', days;
        END IF;
        IF ARRAY(SELECT milestone_days FROM public.study_achievements ORDER BY milestone_days) <> expected THEN
            RAISE EXCEPTION 'Incorrect milestones at % days', days;
        END IF;

        PERFORM public.studynook_save_goal('DAILY', 5, current_date);
        PERFORM public.studynook_delete_goal('DAILY', current_date);
        PERFORM public.studynook_refresh_focus_streak('UTC');
        IF ARRAY(SELECT milestone_days FROM public.study_achievements ORDER BY milestone_days) <> expected THEN
            RAISE EXCEPTION 'Milestones changed after repeat refresh and goal deletion at % days', days;
        END IF;

        IF EXISTS (SELECT 1 FROM public.study_daily_results WHERE user_id <> actor)
            OR EXISTS (SELECT 1 FROM public.study_achievements WHERE user_id <> actor) THEN
            RAISE EXCEPTION 'Populated cross-account rows were visible';
        END IF;
    END LOOP;
END;
$$;
ROLLBACK;
