BEGIN;

-- Review existing policies before adding permissive policies to these tables.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM pg_catalog.pg_policies
        WHERE schemaname = 'public' AND tablename IN ('StudyGoal', 'FocusSessions', 'FriendRequest')
    ) THEN
        RAISE EXCEPTION 'Unexpected existing policies. Review before deploying Issue 77.';
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_catalog.pg_index
        WHERE indexrelid = to_regclass('public.friend_request_unordered_pair')
            AND indrelid = 'public."FriendRequest"'::regclass
            AND indisunique AND indisvalid AND indpred IS NULL
    ) THEN
        RAISE EXCEPTION 'Apply migration 066 before enabling FriendRequest writes.';
    END IF;
END;
$$;

ALTER TABLE public."StudyGoal" ENABLE ROW LEVEL SECURITY;
ALTER TABLE public."FocusSessions" ENABLE ROW LEVEL SECURITY;
ALTER TABLE public."FriendRequest" ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON public."StudyGoal", public."FocusSessions", public."FriendRequest"
    FROM PUBLIC, anon, authenticated;
REVOKE ALL (goal_id, user_id, goal_type, "targetMinutes", created_at, updated_at)
    ON public."StudyGoal" FROM PUBLIC, anon, authenticated;
REVOKE ALL (session_id, user_id, start_time, end_time, active_seconds, session_status)
    ON public."FocusSessions" FROM PUBLIC, anon, authenticated;
REVOKE ALL (request_id, sender_id, receiver_id, status, created_at, updated_at)
    ON public."FriendRequest" FROM PUBLIC, anon, authenticated;

GRANT SELECT, DELETE ON public."StudyGoal", public."FocusSessions", public."FriendRequest"
    TO authenticated;
GRANT INSERT (user_id, goal_type, "targetMinutes", created_at, updated_at) ON public."StudyGoal" TO authenticated;
GRANT UPDATE ("targetMinutes", updated_at) ON public."StudyGoal" TO authenticated;
GRANT INSERT (session_id, user_id, start_time, end_time, active_seconds, session_status)
    ON public."FocusSessions" TO authenticated;
GRANT UPDATE (start_time, end_time, active_seconds, session_status) ON public."FocusSessions" TO authenticated;
GRANT INSERT (sender_id, receiver_id, status, created_at, updated_at) ON public."FriendRequest" TO authenticated;
GRANT UPDATE (status, updated_at) ON public."FriendRequest" TO authenticated;

CREATE POLICY studynook_goal_owner ON public."StudyGoal" FOR ALL TO authenticated
    USING (user_id = (SELECT auth.uid())) WITH CHECK (user_id = (SELECT auth.uid()));
CREATE POLICY studynook_session_owner ON public."FocusSessions" FOR ALL TO authenticated
    USING (user_id = (SELECT auth.uid())) WITH CHECK (user_id = (SELECT auth.uid()));

CREATE POLICY studynook_friend_participant_read ON public."FriendRequest" FOR SELECT TO authenticated
    USING ((SELECT auth.uid()) IN (sender_id, receiver_id));
CREATE POLICY studynook_friend_sender_insert ON public."FriendRequest" FOR INSERT TO authenticated
    WITH CHECK (sender_id = (SELECT auth.uid()) AND receiver_id IS NOT NULL
        AND sender_id <> receiver_id AND status = 'PENDING');
CREATE POLICY studynook_friend_receiver_response ON public."FriendRequest" FOR UPDATE TO authenticated
    USING (receiver_id = (SELECT auth.uid()) AND status = 'PENDING')
    WITH CHECK (receiver_id = (SELECT auth.uid()) AND status IN ('ACCEPTED', 'REJECTED'));
CREATE POLICY studynook_friend_accepted_remove ON public."FriendRequest" FOR DELETE TO authenticated
    USING ((SELECT auth.uid()) IN (sender_id, receiver_id) AND status = 'ACCEPTED');

COMMIT;
