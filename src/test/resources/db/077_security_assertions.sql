-- Run after 077_fixture.sql and both Issue 77 migrations in disposable PostgreSQL.
CREATE FUNCTION pg_temp.expect_denied(operation text) RETURNS void LANGUAGE plpgsql AS $$
BEGIN
    EXECUTE operation;
    RAISE EXCEPTION 'Expected permission denial';
EXCEPTION WHEN insufficient_privilege THEN
    NULL;
END;
$$;

INSERT INTO auth.users (id, email, raw_user_meta_data) VALUES
    ('00000000-0000-0000-0000-000000000002', 'bob@studynook.app', '{"username":"Bob"}'),
    ('00000000-0000-0000-0000-000000000003', 'eve@studynook.app', '{"username":"eve"}');

DO $$
BEGIN
    IF (SELECT count(*) FROM public."UserAccount" p JOIN auth.users u ON p.user_id = u.id
        WHERE p.password IS NULL AND u.email = p.username || '@studynook.app') <> 3 THEN
        RAISE EXCEPTION 'Profile provisioning or UUID backfill failed';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM public."UserAccount"
        WHERE user_id = '00000000-0000-0000-0000-000000000099' AND username = 'legacy'
            AND password = 'fixture-only') THEN
        RAISE EXCEPTION 'Legacy profile changed';
    END IF;
    BEGIN
        INSERT INTO auth.users VALUES ('00000000-0000-0000-0000-000000000004',
            'malformed@studynook.app', '{"username":"other"}', now());
        RAISE EXCEPTION 'Invalid signup accepted' USING ERRCODE = 'XX000';
    EXCEPTION WHEN raise_exception THEN
        NULL;
    END;
    BEGIN
        INSERT INTO auth.users VALUES ('00000000-0000-0000-0000-000000000005',
            'legacy@studynook.app', '{"username":"Legacy"}', now());
        RAISE EXCEPTION 'Conflicting username accepted';
    EXCEPTION WHEN unique_violation THEN
        NULL;
    END;
    IF EXISTS (SELECT 1 FROM auth.users WHERE email IN ('malformed@studynook.app', 'legacy@studynook.app')) THEN
        RAISE EXCEPTION 'Rejected Auth insert was retained';
    END IF;
END;
$$;

SET ROLE anon;
SELECT pg_temp.expect_denied('SELECT * FROM public."StudyGoal"');
SELECT pg_temp.expect_denied('SELECT * FROM public.studynook_find_usernames(''bob'')');
SELECT pg_temp.expect_denied('TRUNCATE public."FriendRequest"');
RESET ROLE;

SET ROLE authenticated;
SELECT set_config('request.jwt.claim.sub', '00000000-0000-0000-0000-000000000001', false);
INSERT INTO public."StudyGoal" (user_id, goal_type, "targetMinutes")
VALUES (auth.uid(), 'DAILY', 45);
INSERT INTO public."FocusSessions" (user_id, active_seconds) VALUES (auth.uid(), 300);
INSERT INTO public."FriendRequest" (sender_id, receiver_id, status)
VALUES (auth.uid(), '00000000-0000-0000-0000-000000000002', 'PENDING');

DO $$
BEGIN
    IF (SELECT count(*) FROM public."UserAccount") <> 1
        OR (SELECT count(*) FROM public.studynook_find_usernames('BOB')) <> 1
        OR (SELECT count(*) FROM public.studynook_find_usernames('legacy')) <> 0 THEN
        RAISE EXCEPTION 'Profile or directory visibility incorrect';
    END IF;
    UPDATE public."StudyGoal" SET "targetMinutes" = 60;
    IF NOT FOUND THEN RAISE EXCEPTION 'Owner could not update goal'; END IF;
    UPDATE public."FocusSessions" SET active_seconds = 400;
    IF NOT FOUND THEN RAISE EXCEPTION 'Owner could not update session'; END IF;
    UPDATE public."FriendRequest" SET status = 'ACCEPTED';
    IF FOUND THEN RAISE EXCEPTION 'Sender accepted their own request'; END IF;
    DELETE FROM public."FriendRequest";
    IF FOUND THEN RAISE EXCEPTION 'Sender deleted a pending request'; END IF;
END;
$$;

DO $$
BEGIN
    BEGIN
        INSERT INTO public."FriendRequest" (sender_id, receiver_id, status)
        VALUES (auth.uid(), '00000000-0000-0000-0000-000000000002', 'PENDING');
        RAISE EXCEPTION 'Duplicate request accepted';
    EXCEPTION WHEN unique_violation THEN
        NULL;
    END;
END;
$$;
SELECT pg_temp.expect_denied('SELECT password FROM public."UserAccount"');
SELECT pg_temp.expect_denied('TRUNCATE public."StudyGoal"');
SELECT pg_temp.expect_denied('INSERT INTO public."StudyGoal" (user_id,goal_type,"targetMinutes")
    VALUES (''00000000-0000-0000-0000-000000000002'',''DAILY'',60)');
SELECT pg_temp.expect_denied('INSERT INTO public."FocusSessions" (user_id,active_seconds)
    VALUES (''00000000-0000-0000-0000-000000000002'',150)');
SELECT pg_temp.expect_denied('INSERT INTO public."FriendRequest" (sender_id,receiver_id,status)
    VALUES (''00000000-0000-0000-0000-000000000002'', auth.uid(), ''PENDING'')');
SELECT pg_temp.expect_denied('INSERT INTO public."FriendRequest" (sender_id,receiver_id,status)
    VALUES (auth.uid(), ''00000000-0000-0000-0000-000000000002'', ''ACCEPTED'')');
SELECT pg_temp.expect_denied('INSERT INTO public."FriendRequest" (sender_id,receiver_id,status)
    VALUES (auth.uid(), auth.uid(), ''PENDING'')');

SELECT set_config('request.jwt.claim.sub', '00000000-0000-0000-0000-000000000003', false);
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM public."StudyGoal")
        OR EXISTS (SELECT 1 FROM public."FocusSessions")
        OR EXISTS (SELECT 1 FROM public."FriendRequest") THEN
        RAISE EXCEPTION 'Outsider can read private records';
    END IF;
    UPDATE public."StudyGoal" SET "targetMinutes" = 1;
    IF FOUND THEN RAISE EXCEPTION 'Outsider updated a goal'; END IF;
    DELETE FROM public."StudyGoal";
    IF FOUND THEN RAISE EXCEPTION 'Outsider deleted a goal'; END IF;
    UPDATE public."FocusSessions" SET active_seconds = 1;
    IF FOUND THEN RAISE EXCEPTION 'Outsider updated a session'; END IF;
    DELETE FROM public."FocusSessions";
    IF FOUND THEN RAISE EXCEPTION 'Outsider deleted a session'; END IF;
    UPDATE public."FriendRequest" SET status = 'REJECTED';
    IF FOUND THEN RAISE EXCEPTION 'Outsider updated a request'; END IF;
END;
$$;

SELECT set_config('request.jwt.claim.sub', '00000000-0000-0000-0000-000000000002', false);
DO $$
BEGIN
    BEGIN
        INSERT INTO public."FriendRequest" (sender_id, receiver_id, status)
        VALUES (auth.uid(), '00000000-0000-0000-0000-000000000001', 'PENDING');
        RAISE EXCEPTION 'Reversed duplicate request accepted';
    EXCEPTION WHEN unique_violation THEN
        NULL;
    END;
END;
$$;
SELECT pg_temp.expect_denied('UPDATE public."FriendRequest" SET sender_id = auth.uid(), status = ''ACCEPTED''');
DO $$
BEGIN
    UPDATE public."FriendRequest" SET status = 'ACCEPTED';
    IF NOT FOUND THEN RAISE EXCEPTION 'Receiver could not accept'; END IF;
    UPDATE public."FriendRequest" SET status = 'REJECTED';
    IF FOUND THEN RAISE EXCEPTION 'Accepted request changed status'; END IF;
END;
$$;
SELECT set_config('request.jwt.claim.sub', '00000000-0000-0000-0000-000000000003', false);
DO $$
BEGIN
    DELETE FROM public."FriendRequest";
    IF FOUND THEN RAISE EXCEPTION 'Outsider removed a friendship'; END IF;
END;
$$;
SELECT set_config('request.jwt.claim.sub', '00000000-0000-0000-0000-000000000001', false);
DO $$
BEGIN
    DELETE FROM public."FriendRequest";
    IF NOT FOUND THEN RAISE EXCEPTION 'Participant could not remove friendship'; END IF;
    DELETE FROM public."StudyGoal";
    IF NOT FOUND THEN RAISE EXCEPTION 'Owner could not delete goal'; END IF;
    DELETE FROM public."FocusSessions";
    IF NOT FOUND THEN RAISE EXCEPTION 'Owner could not delete session'; END IF;
END;
$$;
INSERT INTO public."FriendRequest" (sender_id, receiver_id, status)
VALUES (auth.uid(), '00000000-0000-0000-0000-000000000002', 'PENDING');
SELECT set_config('request.jwt.claim.sub', '00000000-0000-0000-0000-000000000002', false);
DO $$
BEGIN
    UPDATE public."FriendRequest" SET status = 'REJECTED';
    IF NOT FOUND THEN RAISE EXCEPTION 'Receiver could not decline'; END IF;
END;
$$;
RESET ROLE;
