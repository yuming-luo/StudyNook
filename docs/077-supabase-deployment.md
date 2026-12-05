# Issue 77 Supabase deployment

Run the deployment as the project database owner in Supabase SQL Editor. The migrations assume StudyNook's username-based Auth flow. Any other Auth provider or administrative account creation must supply the same username and email convention before the provisioning trigger can support it.

## Before deployment

Run the following read-only checks. Expect no overlapping policies, no trigger handling Auth signup already, no invalid missing profile metadata, and no username or duplicate conflicts. Existing unmatched legacy accounts are expected and stay intact.

```sql
SELECT tablename, policyname, cmd, roles
FROM pg_policies
WHERE schemaname = 'public'
  AND tablename IN ('UserAccount', 'StudyGoal', 'FocusSessions', 'FriendRequest');

SELECT tgname FROM pg_trigger
WHERE tgrelid = 'auth.users'::regclass AND NOT tgisinternal;

WITH missing AS (
    SELECT lower(btrim(a.raw_user_meta_data ->> 'username') COLLATE "C") AS normalized,
           jsonb_typeof(a.raw_user_meta_data -> 'username') AS metadata_type, a.email
    FROM auth.users AS a
    WHERE NOT EXISTS (SELECT 1 FROM public."UserAccount" AS p WHERE p.user_id = a.id)
)
SELECT count(*) AS missing_profiles,
       count(*) FILTER (
           WHERE metadata_type IS DISTINCT FROM 'string' OR normalized IS NULL
              OR length(normalized) > 64 OR normalized !~ '^[a-z0-9_-]+([.][a-z0-9_-]+)*$'
              OR email IS DISTINCT FROM normalized || '@studynook.app'
       ) AS invalid_metadata,
       count(*) FILTER (
           WHERE EXISTS (SELECT 1 FROM public."UserAccount" AS p
                         WHERE lower(btrim(p.username) COLLATE "C") = missing.normalized)
       ) AS conflicts_with_existing_profile
FROM missing;

SELECT count(*) AS duplicate_normalized_names FROM (
    SELECT lower(btrim(username) COLLATE "C")
    FROM public."UserAccount" GROUP BY 1 HAVING count(*) > 1
) AS duplicates;

SELECT count(*) AS duplicate_goal_pairs FROM (
    SELECT user_id, goal_type FROM public."StudyGoal"
    WHERE user_id IS NOT NULL AND goal_type IS NOT NULL
    GROUP BY 1, 2 HAVING count(*) > 1
) AS duplicates;

SELECT count(*) AS invalid_friend_rows FROM public."FriendRequest"
WHERE sender_id IS NULL OR receiver_id IS NULL OR status IS NULL OR sender_id = receiver_id;

SELECT count(*) AS duplicate_friend_pairs FROM (
    SELECT least(sender_id, receiver_id), greatest(sender_id, receiver_id)
    FROM public."FriendRequest" GROUP BY 1, 2 HAVING count(*) > 1
) AS duplicates;

SELECT to_regclass('public.study_daily_target_history') AS study_history_migration,
       to_regclass('public.friend_request_unordered_pair') AS friend_pair_index,
       EXISTS (
           SELECT 1 FROM pg_constraint
           WHERE conrelid = 'public."FriendRequest"'::regclass
             AND conname = 'friend_request_distinct_users'
       ) AS friend_distinct_users_constraint;
```

If any check reveals a conflict, pause and resolve it using verified account ownership. A matching username by itself never authorizes attaching a legacy profile to an Auth identity. Keep database access in maintenance while applying the files and capture the current privileges and policies for review.

## Apply the reviewed SQL

Open and execute the entire contents of each file in sequence. Each file contains its own transaction. A failure stops that file's deployment. Do not continue until the cause is understood.

1. From the Issue #65 branch, apply `src/main/resources/db/migration/065_study_persistence.sql` if deploying Study Goal persistence in this release and it has not already been applied. This prepares the later feature migrations. It is optional for the Issue #77 baseline.
2. From this branch, apply `src/main/resources/db/migration/066_friends_relationship_constraints.sql` if it has not already been applied. This is required before step 4 to enforce one relationship per pair.
3. From this branch, apply `src/main/resources/db/migration/077_01_auth_profiles.sql`. It installs the signup trigger, backfills valid missing profiles and exposes a username directory only to the authenticated role.
4. Apply `src/main/resources/db/migration/077_02_feature_access.sql`. It grants owner-scoped Study Goal and Focus Session operations and participant-scoped Friends operations. It stops if the Friends uniqueness index is absent or if existing policies require review.

Migration 066 is the exact file from Issue #66, at the same path. When that branch is integrated later, keep the single existing migration and record 066 as applied if it was run in SQL Editor. Do not execute it again. Confirm the index and constraint exist before marking the migration applied.

Signup sends the same canonical username in Auth metadata and the synthetic email. The trigger verifies that pair and independently enforces the 64-character limit and username pattern. The backfill also accepts existing mixed-case ASCII metadata when it matches the canonical email.

The files preserve existing accounts and records. They change grants, add constraints or indexes, and add profiles for unmatched Auth UUIDs. Public clients lose direct access to account passwords and unnecessary privileges such as TRUNCATE. Supabase Auth itself still receives login and signup requests through the existing client. Verify any teammate code that talks to the Data API uses a signed-in user token and sends only the granted fields.

Issue 77 does not ship the feature DAOs or grant access to the three new Issue #65 tables. Their owner policies and atomic goal/history RPC belong with Issue #65. The baseline Friends policies allow recipient responses and removal of accepted relationships. Resending after rejection needs an authorized atomic transition in Issue #66 so clients cannot overwrite prior participants or create duplicate rows.

## After deployment

```sql
SELECT count(*) AS missing_profiles
FROM auth.users a
WHERE NOT EXISTS (SELECT 1 FROM public."UserAccount" p WHERE p.user_id = a.id);

SELECT tablename, policyname, cmd, roles
FROM pg_policies
WHERE schemaname = 'public'
  AND tablename IN ('UserAccount', 'StudyGoal', 'FocusSessions', 'FriendRequest')
ORDER BY tablename, policyname;

SELECT has_column_privilege('authenticated', 'public."UserAccount"', 'password', 'SELECT')
           AS password_visible,
       has_table_privilege('authenticated', 'public."FriendRequest"', 'TRUNCATE')
           AS friends_truncate_granted,
       has_function_privilege('anon', 'public.studynook_find_usernames(text)', 'EXECUTE')
           AS anonymous_directory_granted;
```

Expect zero missing profiles and three false privilege results. Then use approved disposable accounts through the normal Supabase Auth path. SQL Editor runs as a privileged role and cannot establish app-level isolation.

- Run StudyNook through `app.Launcher`. Sign up with a new test username, log in, confirm the aggregate missing-profile check stays at zero, then log out and verify a feature request needs a new sign-in. Check signup with the project's actual email-confirmation settings.
- After the respective persistence wiring is available, sign in as A and create an owned goal or focus session. Verify A can read, update and remove it, and B cannot read, change or remove it. Test inserting a row as B with A's owner ID and expect a denial.
- With A, B and C, verify A can find B by username and send a pending request. B can accept or decline. A cannot respond to its own request. C cannot read, update or remove it. Verify both participants see accepted requests and either can remove the relationship.

## Emergency access containment

The procedure below contains an incident by revoking app access. It does not restore the previous database configuration. It leaves policies, indexes, constraints, provisioned profiles and feature records in place.

If a migration fails before commit, PostgreSQL rolls back that file. Previously committed files remain in place. For an incident after deployment, first stop the affected app flow. Revoke access without deleting any new profiles, goals, friendships or sessions:

```sql
BEGIN;
REVOKE ALL ON public."StudyGoal", public."FocusSessions", public."FriendRequest", public."UserAccount"
    FROM anon, authenticated;
REVOKE ALL (goal_id, user_id, goal_type, "targetMinutes", created_at, updated_at)
    ON public."StudyGoal" FROM anon, authenticated;
REVOKE ALL (session_id, user_id, start_time, end_time, active_seconds, session_status)
    ON public."FocusSessions" FROM anon, authenticated;
REVOKE ALL (request_id, sender_id, receiver_id, status, created_at, updated_at)
    ON public."FriendRequest" FROM anon, authenticated;
REVOKE ALL (user_id, username, password, created_at) ON public."UserAccount" FROM anon, authenticated;
REVOKE EXECUTE ON FUNCTION public.studynook_find_usernames(text) FROM authenticated;
COMMIT;
```

If profile provisioning itself is the problem, pause signups first, then run `ALTER TABLE auth.users DISABLE TRIGGER studynook_provision_profile;`. Leave RLS enabled and preserve all existing data. Before re-enabling signup, fix the trigger, run the same guarded missing-profile backfill for any users created while it was disabled, and restore only reviewed grants. Review separately any feature RPC privileges granted by later issues. Do not restore the former broad or TRUNCATE grants as a rollback shortcut.
