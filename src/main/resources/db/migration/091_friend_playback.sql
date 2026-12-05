BEGIN;

DO $preflight$
BEGIN
    IF to_regclass('auth.users') IS NULL
       OR to_regclass('public."UserAccount"') IS NULL
       OR to_regclass('public."FriendRequest"') IS NULL
       OR to_regprocedure('auth.uid()') IS NULL
       OR to_regprocedure('public.studynook_change_friend_request(text,text,uuid)') IS NULL
       OR NOT EXISTS (
           SELECT 1 FROM pg_catalog.pg_index
           WHERE indexrelid = to_regclass('public.friend_request_unordered_pair')
             AND indrelid = to_regclass('public."FriendRequest"')
             AND indisunique AND indisvalid AND indpred IS NULL
       ) THEN
        RAISE EXCEPTION 'Restore the existing StudyNook Auth and Friends dependencies first';
    END IF;
END;
$preflight$;

CREATE TABLE public.studynook_playback (
    user_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    device uuid NOT NULL,
    track text NOT NULL CHECK (char_length(track) BETWEEN 1 AND 512),
    updated_at timestamptz NOT NULL,
    PRIMARY KEY (user_id, device)
);

ALTER TABLE public.studynook_playback ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.studynook_playback FROM PUBLIC, anon, authenticated;

CREATE FUNCTION public.studynook_set_playback(device_id uuid, song text)
RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = '' AS $write$
DECLARE
    actor uuid := auth.uid();
BEGIN
    IF actor IS NULL OR NOT EXISTS (
        SELECT 1
        FROM auth.users a JOIN public."UserAccount" u ON u.user_id = a.id
        WHERE a.id = actor
    ) THEN
        RAISE insufficient_privilege USING MESSAGE = 'Sign in with a StudyNook profile';
    END IF;
    IF device_id IS NULL THEN
        RAISE invalid_parameter_value USING MESSAGE = 'Device ID required';
    END IF;

    DELETE FROM public.studynook_playback
    WHERE user_id = actor AND updated_at <= statement_timestamp() - interval '90 seconds';

    IF song IS NULL OR song !~ '[^[:space:]]' THEN
        DELETE FROM public.studynook_playback
        WHERE user_id = actor AND device = device_id;
    ELSE
        INSERT INTO public.studynook_playback (user_id, device, track, updated_at)
        VALUES (actor, device_id, left(song, 512), statement_timestamp())
        ON CONFLICT (user_id, device) DO UPDATE
        SET track = excluded.track, updated_at = excluded.updated_at
        WHERE studynook_playback.updated_at <= excluded.updated_at;
    END IF;
END;
$write$;

CREATE FUNCTION public.studynook_friend_playback()
RETURNS TABLE(username text, track text)
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = '' AS $read$
    WITH actor AS (SELECT auth.uid() AS id)
    SELECT latest.username, latest.track
    FROM (
        SELECT DISTINCT ON (p.user_id)
            u.username::text AS username, p.track, p.user_id
        FROM public.studynook_playback p
        JOIN public."UserAccount" u ON u.user_id = p.user_id
        CROSS JOIN actor a
        JOIN public."UserAccount" viewer ON viewer.user_id = a.id
        JOIN auth.users viewer_auth ON viewer_auth.id = viewer.user_id
        WHERE p.user_id <> a.id
          AND p.updated_at > statement_timestamp() - interval '90 seconds'
          AND EXISTS (
              SELECT 1 FROM public."FriendRequest" f
              WHERE f.status = 'ACCEPTED'
                AND ((f.sender_id = a.id AND f.receiver_id = p.user_id)
                  OR (f.receiver_id = a.id AND f.sender_id = p.user_id))
          )
        ORDER BY p.user_id, p.updated_at DESC, p.device
    ) latest
    ORDER BY latest.username;
$read$;

REVOKE ALL ON FUNCTION public.studynook_set_playback(uuid,text),
    public.studynook_friend_playback() FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.studynook_set_playback(uuid,text),
    public.studynook_friend_playback() TO authenticated;

NOTIFY pgrst, 'reload schema';
COMMIT;
