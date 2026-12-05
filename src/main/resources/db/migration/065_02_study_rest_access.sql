BEGIN;

-- Install after 065_study_persistence.sql, with the already deployed 077 policies.
DO $$
BEGIN
    IF to_regclass('public.study_daily_target_history') IS NULL
        OR to_regclass('public.study_daily_results') IS NULL
        OR to_regclass('public.study_achievements') IS NULL
        OR NOT EXISTS (SELECT 1 FROM pg_catalog.pg_constraint
            WHERE conrelid = 'public."StudyGoal"'::regclass
            AND conname = 'study_goal_owner_type_unique')
        OR NOT EXISTS (SELECT 1 FROM pg_catalog.pg_policies WHERE schemaname = 'public'
            AND tablename = 'StudyGoal' AND policyname = 'studynook_goal_owner') THEN
        RAISE EXCEPTION 'Study persistence requires migration 065 and deployed Issue 77';
    END IF;
END;
$$;

REVOKE ALL ON public.study_daily_target_history, public.study_daily_results, public.study_achievements
    FROM PUBLIC, anon, authenticated;
GRANT SELECT ON public.study_daily_target_history, public.study_daily_results, public.study_achievements
    TO authenticated;
CREATE POLICY study_history_owner_read ON public.study_daily_target_history
    FOR SELECT TO authenticated USING (user_id = (SELECT auth.uid()));
CREATE POLICY study_result_owner_read ON public.study_daily_results
    FOR SELECT TO authenticated USING (user_id = (SELECT auth.uid()));
CREATE POLICY study_achievement_owner_read ON public.study_achievements
    FOR SELECT TO authenticated USING (user_id = (SELECT auth.uid()));

CREATE FUNCTION public.studynook_save_goal(kind public.goaltype, minutes integer, effective_day date)
RETURNS void LANGUAGE plpgsql SECURITY DEFINER SET search_path = '' AS $$
DECLARE actor uuid := auth.uid();
BEGIN
    IF actor IS NULL THEN RAISE insufficient_privilege USING MESSAGE = 'Sign in first'; END IF;
    IF kind IS NULL OR minutes IS NULL OR minutes <= 0 OR effective_day IS NULL
        OR NOT isfinite(effective_day)
        OR abs(effective_day - (statement_timestamp() AT TIME ZONE 'UTC')::date) > 1 THEN
        RAISE invalid_parameter_value USING MESSAGE = 'Invalid study goal';
    END IF;
    INSERT INTO public."StudyGoal" (user_id, goal_type, "targetMinutes", created_at, updated_at)
    VALUES (actor, kind, minutes, effective_day, effective_day)
    ON CONFLICT (user_id, goal_type) DO UPDATE
        SET "targetMinutes" = EXCLUDED."targetMinutes", updated_at = EXCLUDED.updated_at;
    IF kind = 'DAILY' THEN
        INSERT INTO public.study_daily_target_history (user_id, effective_date, target_minutes)
        VALUES (actor, effective_day, minutes)
        ON CONFLICT (user_id, effective_date) DO UPDATE SET target_minutes = EXCLUDED.target_minutes;
    END IF;
END;
$$;

CREATE FUNCTION public.studynook_delete_goal(kind public.goaltype, effective_day date)
RETURNS boolean LANGUAGE plpgsql SECURITY DEFINER SET search_path = '' AS $$
DECLARE actor uuid := auth.uid();
BEGIN
    IF actor IS NULL THEN RAISE insufficient_privilege USING MESSAGE = 'Sign in first'; END IF;
    IF kind IS NULL OR effective_day IS NULL OR NOT isfinite(effective_day)
        OR abs(effective_day - (statement_timestamp() AT TIME ZONE 'UTC')::date) > 1 THEN
        RAISE invalid_parameter_value USING MESSAGE = 'Invalid study goal';
    END IF;
    DELETE FROM public."StudyGoal" WHERE user_id = actor AND goal_type = kind;
    IF NOT FOUND THEN RETURN false; END IF;
    IF kind = 'DAILY' THEN
        INSERT INTO public.study_daily_target_history (user_id, effective_date, target_minutes)
        VALUES (actor, effective_day, NULL)
        ON CONFLICT (user_id, effective_date) DO UPDATE SET target_minutes = NULL;
    END IF;
    RETURN true;
END;
$$;

CREATE FUNCTION public.studynook_save_study_result(study_day date, target integer, completed integer)
RETURNS void LANGUAGE plpgsql SECURITY DEFINER SET search_path = '' AS $$
DECLARE
    actor uuid := auth.uid();
    historical_target integer;
BEGIN
    IF actor IS NULL THEN RAISE insufficient_privilege USING MESSAGE = 'Sign in first'; END IF;
    IF study_day IS NULL OR NOT isfinite(study_day) OR target IS NULL OR target <= 0
        OR completed IS NULL OR completed < 0 THEN
        RAISE invalid_parameter_value USING MESSAGE = 'Invalid study result';
    END IF;
    SELECT target_minutes INTO historical_target FROM public.study_daily_target_history
        WHERE user_id = actor AND effective_date <= study_day ORDER BY effective_date DESC LIMIT 1;
    IF historical_target IS DISTINCT FROM target THEN
        RAISE invalid_parameter_value USING MESSAGE = 'Study target does not match history';
    END IF;
    INSERT INTO public.study_daily_results (user_id, study_date, target_minutes, completed_minutes)
    VALUES (actor, study_day, target, completed) ON CONFLICT (user_id, study_date) DO NOTHING;
END;
$$;

CREATE FUNCTION public.studynook_unlock_study_achievements(milestones integer[])
RETURNS void LANGUAGE plpgsql SECURITY DEFINER SET search_path = '' AS $$
DECLARE actor uuid := auth.uid();
BEGIN
    IF actor IS NULL THEN RAISE insufficient_privilege USING MESSAGE = 'Sign in first'; END IF;
    INSERT INTO public.study_achievements (user_id, milestone_days)
    SELECT actor, milestone FROM unnest(milestones) AS milestone
    ON CONFLICT (user_id, milestone_days) DO NOTHING;
END;
$$;

REVOKE ALL ON FUNCTION public.studynook_save_goal(public.goaltype, integer, date),
    public.studynook_delete_goal(public.goaltype, date),
    public.studynook_save_study_result(date, integer, integer),
    public.studynook_unlock_study_achievements(integer[]) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.studynook_save_goal(public.goaltype, integer, date),
    public.studynook_delete_goal(public.goaltype, date) TO authenticated;

-- Keep accrual closed until the Focus Session integration supplies authoritative activity.
-- The writer RPCs are exercised with explicitly granted access only on a disposable database.

-- Issue 77 grants some writes at column level. Revoke both forms.
REVOKE INSERT, UPDATE, DELETE ON public."StudyGoal" FROM PUBLIC, anon, authenticated;
REVOKE INSERT (goal_id, user_id, goal_type, "targetMinutes", created_at, updated_at),
       UPDATE (goal_id, user_id, goal_type, "targetMinutes", created_at, updated_at)
    ON public."StudyGoal" FROM PUBLIC, anon, authenticated;

COMMIT;
