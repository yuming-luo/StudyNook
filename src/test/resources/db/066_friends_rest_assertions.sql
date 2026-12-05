-- Run after the disposable Issue 77 fixture and all deployed migrations.
INSERT INTO auth.users (id,email,raw_user_meta_data) VALUES
    ('00000000-0000-0000-0000-000000000002','bob@studynook.app','{"username":"bob"}'),
    ('00000000-0000-0000-0000-000000000003','eve@studynook.app','{"username":"eve"}');

CREATE FUNCTION pg_temp.expect_denied(operation text) RETURNS void LANGUAGE plpgsql AS $$
BEGIN
    EXECUTE operation;
    RAISE EXCEPTION 'Expected permission denial';
EXCEPTION WHEN insufficient_privilege THEN NULL;
END;
$$;

SET ROLE anon;
SELECT pg_temp.expect_denied('SELECT * FROM public.studynook_friend_relationships()');
SELECT pg_temp.expect_denied('SELECT public.studynook_change_friend_request(''SEND'',''bob'')');
RESET ROLE;
SET ROLE authenticated;
SELECT set_config('request.jwt.claim.sub','00000000-0000-0000-0000-000000000001',false);
SELECT pg_temp.expect_denied('SELECT password FROM public."UserAccount"');
SELECT pg_temp.expect_denied('INSERT INTO public."FriendRequest" (sender_id,receiver_id,status)
    VALUES (auth.uid(),''00000000-0000-0000-0000-000000000002'',''PENDING'')');
DO $$
DECLARE request uuid;
BEGIN
    IF (SELECT count(*) FROM public.studynook_find_usernames('bob')) <> 1
        OR EXISTS (SELECT 1 FROM public.studynook_find_usernames('alice'))
        OR EXISTS (SELECT 1 FROM public.studynook_find_usernames('legacy'))
        OR public.studynook_change_friend_request('SEND','alice') <> 'invalid_peer'
        OR public.studynook_change_friend_request('SEND','legacy') <> 'invalid_peer'
        OR public.studynook_change_friend_request('SEND','bob') <> 'ok' THEN
        RAISE EXCEPTION 'Directory or send failed';
    END IF;
    SELECT request_id INTO STRICT request FROM public.studynook_friend_relationships('bob')
        WHERE sender_username='alice' AND receiver_username='bob' AND status='PENDING';
    IF public.studynook_change_friend_request('SEND','bob') <> 'conflict'
        OR public.studynook_change_friend_request('ACCEPT','bob',request) <> 'conflict'
        OR public.studynook_change_friend_request('REMOVE','bob',request) <> 'conflict' THEN
        RAISE EXCEPTION 'Duplicate or invalid sender transition accepted';
    END IF;
    PERFORM set_config('test.request',request::text,false);
END;
$$;

SELECT set_config('request.jwt.claim.sub','00000000-0000-0000-0000-000000000003',false);
DO $$
DECLARE request uuid := current_setting('test.request')::uuid;
BEGIN
    IF EXISTS (SELECT 1 FROM public.studynook_friend_relationships())
        OR EXISTS (SELECT 1 FROM public."FriendRequest")
        OR public.studynook_change_friend_request('ACCEPT','alice',request) <> 'conflict'
        OR public.studynook_change_friend_request('DECLINE','bob',request) <> 'conflict'
        OR public.studynook_change_friend_request('SEND','alice',request) <> 'conflict'
        OR public.studynook_change_friend_request('REMOVE','bob',request) <> 'conflict' THEN
        RAISE EXCEPTION 'Outsider accessed another pair';
    END IF;
END;
$$;

SELECT set_config('request.jwt.claim.sub','00000000-0000-0000-0000-000000000002',false);
DO $$
DECLARE
    old_id uuid := current_setting('test.request')::uuid;
    new_id uuid;
BEGIN
    IF public.studynook_change_friend_request('SEND','alice') <> 'conflict'
        OR public.studynook_change_friend_request('DECLINE','alice',old_id) <> 'ok'
        OR public.studynook_change_friend_request('DECLINE','alice',old_id) <> 'conflict'
        OR public.studynook_change_friend_request('SEND','alice',old_id) <> 'ok' THEN
        RAISE EXCEPTION 'Reverse duplicate, decline, or resend failed';
    END IF;
    SELECT request_id INTO STRICT new_id FROM public.studynook_friend_relationships('alice')
        WHERE sender_username='bob' AND receiver_username='alice' AND status='PENDING';
    IF new_id = old_id THEN RAISE EXCEPTION 'Resend reused a stale request ID'; END IF;
    PERFORM set_config('test.new_request',new_id::text,false);
END;
$$;

SELECT set_config('request.jwt.claim.sub','00000000-0000-0000-0000-000000000001',false);
DO $$
DECLARE request uuid := current_setting('test.new_request')::uuid;
BEGIN
    IF public.studynook_change_friend_request('ACCEPT','bob',current_setting('test.request')::uuid) <> 'conflict'
        OR public.studynook_change_friend_request('ACCEPT','bob',request) <> 'ok'
        OR public.studynook_change_friend_request('ACCEPT','bob',request) <> 'conflict'
        OR public.studynook_change_friend_request('SEND','bob',request) <> 'conflict' THEN
        RAISE EXCEPTION 'Acceptance or stale action failed';
    END IF;
    IF (SELECT count(*) FROM public.studynook_friend_relationships('bob') WHERE status='ACCEPTED') <> 1 THEN
        RAISE EXCEPTION 'Accepted relationship was not visible to the receiver';
    END IF;
END;
$$;

SELECT set_config('request.jwt.claim.sub','00000000-0000-0000-0000-000000000002',false);
DO $$
DECLARE request uuid := current_setting('test.new_request')::uuid;
BEGIN
    IF (SELECT count(*) FROM public.studynook_friend_relationships('alice') WHERE status='ACCEPTED') <> 1
        OR public.studynook_change_friend_request('REMOVE','alice',request) <> 'ok'
        OR public.studynook_change_friend_request('REMOVE','alice',request) <> 'conflict' THEN
        RAISE EXCEPTION 'Accepted visibility or removal failed';
    END IF;
    IF EXISTS (SELECT 1 FROM public.studynook_friend_relationships()) THEN
        RAISE EXCEPTION 'Removal was not visible to the sender';
    END IF;
END;
$$;
SELECT set_config('request.jwt.claim.sub','00000000-0000-0000-0000-000000000001',false);
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM public.studynook_friend_relationships()) THEN
        RAISE EXCEPTION 'Removal was not visible to both participants';
    END IF;
END;
$$;
SELECT set_config('request.jwt.claim.sub','',false);
SELECT pg_temp.expect_denied('SELECT public.studynook_change_friend_request(''SEND'',''bob'')');
RESET ROLE;
