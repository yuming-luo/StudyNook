-- Run only in a newly created, disposable PostgreSQL database.
CREATE ROLE anon NOLOGIN;
CREATE ROLE authenticated NOLOGIN;
CREATE SCHEMA auth;
CREATE TABLE auth.users (
    id uuid PRIMARY KEY,
    email text NOT NULL,
    raw_user_meta_data jsonb NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE FUNCTION auth.uid() RETURNS uuid LANGUAGE sql STABLE
AS $$ SELECT nullif(current_setting('request.jwt.claim.sub', true), '')::uuid $$;
GRANT USAGE ON SCHEMA auth TO authenticated;

CREATE TYPE public.goaltype AS ENUM ('DAILY', 'WEEKLY');
CREATE TYPE public.friendstatus AS ENUM ('PENDING', 'REJECTED', 'ACCEPTED');

CREATE TABLE public."UserAccount" (
    user_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    username text NOT NULL UNIQUE,
    password text,
    created_at date
);
CREATE TABLE public."StudyGoal" (
    goal_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid REFERENCES public."UserAccount",
    goal_type public.goaltype,
    "targetMinutes" bigint,
    created_at date,
    updated_at date
);
CREATE TABLE public."FocusSessions" (
    session_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid REFERENCES public."UserAccount",
    active_seconds smallint,
    session_status boolean,
    start_time timestamptz,
    end_time timestamptz
);
CREATE TABLE public."FriendRequest" (
    request_id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    sender_id uuid REFERENCES public."UserAccount",
    receiver_id uuid REFERENCES public."UserAccount",
    status public.friendstatus,
    created_at date,
    updated_at date
);
GRANT TRUNCATE ON ALL TABLES IN SCHEMA public TO anon, authenticated;
GRANT SELECT (password) ON public."UserAccount" TO authenticated;

INSERT INTO public."UserAccount" (user_id, username, password)
VALUES ('00000000-0000-0000-0000-000000000099', 'legacy', 'fixture-only');
INSERT INTO auth.users (id, email, raw_user_meta_data)
VALUES ('00000000-0000-0000-0000-000000000001', 'alice@studynook.app', '{"username":" Alice " }');
