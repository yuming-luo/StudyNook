BEGIN;

-- Review existing policies before adding permissive policies to these tables.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM pg_catalog.pg_policies
        WHERE schemaname = 'public' AND tablename IN ('UserAccount')
    ) THEN
        RAISE EXCEPTION 'Unexpected existing policies. Review before deploying Issue 77.';
    END IF;
END;
$$;

ALTER TABLE public."UserAccount" ENABLE ROW LEVEL SECURITY;

-- Include legacy names in uniqueness checks without reassigning their owners.
CREATE UNIQUE INDEX user_account_normalized_username_unique
    ON public."UserAccount" (lower(btrim(username) COLLATE "C"));

CREATE FUNCTION public.studynook_profile_username(profile_email text, profile_metadata jsonb)
RETURNS text
LANGUAGE plpgsql IMMUTABLE
SET search_path = ''
AS $$
DECLARE
    name text := lower(btrim(profile_metadata ->> 'username') COLLATE pg_catalog."C");
BEGIN
    IF jsonb_typeof(profile_metadata -> 'username') IS DISTINCT FROM 'string'
        OR name IS NULL OR length(name) > 64
        OR name !~ '^[a-z0-9_-]+([.][a-z0-9_-]+)*$'
        OR profile_email IS DISTINCT FROM (name || '@studynook.app') THEN
        RAISE EXCEPTION 'Auth identity does not match a valid StudyNook username';
    END IF;
    RETURN name;
END;
$$;

REVOKE ALL ON FUNCTION public.studynook_profile_username(text, jsonb)
    FROM PUBLIC, anon, authenticated;

CREATE FUNCTION public.studynook_provision_profile()
RETURNS trigger
LANGUAGE plpgsql SECURITY DEFINER
SET search_path = ''
AS $$
BEGIN
    INSERT INTO public."UserAccount" (user_id, username, created_at)
    VALUES (NEW.id, public.studynook_profile_username(NEW.email, NEW.raw_user_meta_data), CURRENT_DATE);
    RETURN NEW;
END;
$$;

REVOKE ALL ON FUNCTION public.studynook_provision_profile() FROM PUBLIC, anon, authenticated;

CREATE TRIGGER studynook_provision_profile
    AFTER INSERT ON auth.users
    FOR EACH ROW EXECUTE FUNCTION public.studynook_provision_profile();

-- A conflict aborts the whole migration. An unrelated legacy row is left untouched.
INSERT INTO public."UserAccount" (user_id, username, created_at)
SELECT id, public.studynook_profile_username(email, raw_user_meta_data), created_at::date
FROM auth.users AS account
WHERE NOT EXISTS (
    SELECT 1 FROM public."UserAccount" AS profile WHERE profile.user_id = account.id
);

REVOKE ALL ON public."UserAccount" FROM PUBLIC, anon, authenticated;
REVOKE ALL (user_id, username, password, created_at)
    ON public."UserAccount" FROM PUBLIC, anon, authenticated;
GRANT SELECT (user_id, username) ON public."UserAccount" TO authenticated;

CREATE POLICY studynook_profile_select ON public."UserAccount"
    FOR SELECT TO authenticated USING (user_id = (SELECT auth.uid()));

-- Read-only, bounded directory of profiles backed by an Auth identity.
CREATE FUNCTION public.studynook_find_usernames(search_term text)
RETURNS TABLE (user_id uuid, username text)
LANGUAGE sql STABLE SECURITY DEFINER
SET search_path = ''
AS $$
    SELECT profile.user_id, profile.username
    FROM public."UserAccount" AS profile
    JOIN auth.users AS account ON account.id = profile.user_id
    WHERE (SELECT auth.uid()) IS NOT NULL
        AND profile.user_id <> (SELECT auth.uid())
        AND length(btrim(search_term)) BETWEEN 1 AND 64
        AND strpos(lower(profile.username COLLATE pg_catalog."C"),
            lower(btrim(search_term) COLLATE pg_catalog."C")) > 0
    ORDER BY profile.username, profile.user_id
    LIMIT 25;
$$;

REVOKE ALL ON FUNCTION public.studynook_find_usernames(text) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.studynook_find_usernames(text) TO authenticated;

COMMIT;
