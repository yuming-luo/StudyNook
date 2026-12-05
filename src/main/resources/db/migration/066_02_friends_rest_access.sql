BEGIN;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_catalog.pg_index
        WHERE indexrelid = to_regclass('public.friend_request_unordered_pair')
            AND indrelid = 'public."FriendRequest"'::regclass
            AND indisunique AND indisvalid AND indpred IS NULL
    ) OR to_regprocedure('public.studynook_find_usernames(text)') IS NULL
      OR NOT EXISTS (SELECT 1 FROM pg_catalog.pg_policies WHERE schemaname = 'public'
          AND tablename = 'FriendRequest' AND policyname = 'studynook_friend_participant_read') THEN
        RAISE EXCEPTION 'Friends persistence requires the deployed Issue 66 constraints and Issue 77 access';
    END IF;
END;
$$;

CREATE FUNCTION public.studynook_friend_relationships(peer_name text DEFAULT NULL, after_id uuid DEFAULT NULL)
RETURNS TABLE (request_id uuid, sender_username text, receiver_username text, status public.friendstatus)
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = '' AS $$
    SELECT request.request_id, sender.username, receiver.username, request.status
    FROM public."FriendRequest" AS request
    JOIN public."UserAccount" AS sender ON sender.user_id = request.sender_id
    JOIN public."UserAccount" AS receiver ON receiver.user_id = request.receiver_id
    JOIN auth.users AS sender_auth ON sender_auth.id = sender.user_id
    JOIN auth.users AS receiver_auth ON receiver_auth.id = receiver.user_id
    WHERE (SELECT auth.uid()) IN (request.sender_id, request.receiver_id)
        AND (peer_name IS NULL OR peer_name = CASE WHEN request.sender_id = (SELECT auth.uid())
                                               THEN receiver.username ELSE sender.username END)
        AND (after_id IS NULL OR request.request_id > after_id)
    ORDER BY request.request_id
    LIMIT 100;
$$;

CREATE FUNCTION public.studynook_change_friend_request(
    operation text, peer_name text, expected_request_id uuid DEFAULT NULL)
RETURNS text LANGUAGE plpgsql SECURITY DEFINER SET search_path = '' AS $$
DECLARE
    actor uuid := auth.uid();
    peer uuid;
BEGIN
    IF actor IS NULL OR NOT EXISTS (
        SELECT 1 FROM auth.users a JOIN public."UserAccount" p ON p.user_id = a.id WHERE a.id = actor
    ) THEN
        RAISE insufficient_privilege USING MESSAGE = 'Sign in first';
    END IF;
    IF operation IS NULL OR operation NOT IN ('SEND', 'ACCEPT', 'DECLINE', 'REMOVE')
        OR (operation <> 'SEND' AND expected_request_id IS NULL) THEN
        RAISE invalid_parameter_value USING MESSAGE = 'Invalid friend request operation';
    END IF;

    SELECT profile.user_id INTO peer FROM public."UserAccount" profile
        JOIN auth.users account ON account.id = profile.user_id WHERE profile.username = peer_name;
    IF peer IS NULL OR peer = actor THEN
        RETURN 'invalid_peer';
    END IF;

    CASE operation
        WHEN 'SEND' THEN
            IF expected_request_id IS NULL THEN
                INSERT INTO public."FriendRequest" (sender_id, receiver_id, status, created_at, updated_at)
                VALUES (actor, peer, 'PENDING', CURRENT_DATE, CURRENT_DATE)
                ON CONFLICT DO NOTHING;
            ELSE
                -- Either participant may start a fresh request after rejection.
                -- A new ID prevents an action on the old request from applying to the new one.
                UPDATE public."FriendRequest"
                SET request_id = gen_random_uuid(), sender_id = actor, receiver_id = peer,
                    status = 'PENDING', created_at = CURRENT_DATE, updated_at = CURRENT_DATE
                WHERE request_id = expected_request_id AND status = 'REJECTED'
                    AND ((sender_id = actor AND receiver_id = peer)
                        OR (sender_id = peer AND receiver_id = actor));
            END IF;
        WHEN 'ACCEPT', 'DECLINE' THEN
            UPDATE public."FriendRequest"
            SET status = (CASE WHEN operation = 'ACCEPT' THEN 'ACCEPTED' ELSE 'REJECTED' END)::public.friendstatus,
                updated_at = CURRENT_DATE
            WHERE request_id = expected_request_id AND sender_id = peer AND receiver_id = actor
                AND status = 'PENDING';
        WHEN 'REMOVE' THEN
            DELETE FROM public."FriendRequest"
            WHERE request_id = expected_request_id AND status = 'ACCEPTED'
                AND ((sender_id = actor AND receiver_id = peer)
                    OR (sender_id = peer AND receiver_id = actor));
    END CASE;

    RETURN CASE WHEN FOUND THEN 'ok' ELSE 'conflict' END;
END;
$$;

REVOKE ALL ON FUNCTION public.studynook_friend_relationships(text, uuid),
    public.studynook_change_friend_request(text, text, uuid) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.studynook_friend_relationships(text, uuid),
    public.studynook_change_friend_request(text, text, uuid) TO authenticated;

-- Preserve participant SELECT RLS and column privacy. Require the RPC for state transitions.
REVOKE INSERT, UPDATE, DELETE ON public."FriendRequest" FROM PUBLIC, anon, authenticated;
REVOKE INSERT (request_id, sender_id, receiver_id, status, created_at, updated_at),
       UPDATE (request_id, sender_id, receiver_id, status, created_at, updated_at)
    ON public."FriendRequest" FROM PUBLIC, anon, authenticated;

COMMIT;
