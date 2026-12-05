# Issue 66 Friends persistence

Deploy only `src/main/resources/db/migration/066_02_friends_rest_access.sql` through Supabase SQL Editor as the project database owner. Keep the existing 065, 066, and 077 migrations in place.

## Read-only preflight

```sql
SELECT column_name, udt_name, is_nullable
FROM information_schema.columns
WHERE table_schema = 'public' AND table_name IN ('FriendRequest', 'UserAccount')
ORDER BY table_name, ordinal_position;

SELECT conname, pg_get_constraintdef(oid)
FROM pg_constraint WHERE conrelid = 'public."FriendRequest"'::regclass;

SELECT indexdef FROM pg_indexes
WHERE schemaname='public' AND indexname='friend_request_unordered_pair';

SELECT policyname, cmd, roles FROM pg_policies
WHERE schemaname='public' AND tablename='FriendRequest';

SELECT to_regprocedure('public.studynook_find_usernames(text)') AS existing_directory,
       to_regprocedure('public.studynook_friend_relationships(text,uuid)') AS new_reader,
       to_regprocedure('public.studynook_change_friend_request(text,text,uuid)') AS new_writer;

SELECT count(*) AS relationships_without_both_auth_identities
FROM public."FriendRequest" f
WHERE NOT EXISTS (SELECT 1 FROM auth.users a WHERE a.id=f.sender_id)
   OR NOT EXISTS (SELECT 1 FROM auth.users a WHERE a.id=f.receiver_id);
```

Expect the existing directory, unique pair index, and participant RLS policy. The new functions should be absent on first deployment. Review any legacy relationships flagged by the last check. This migration preserves their rows and the app excludes them from the Auth-backed directory and lists.

## Deploy

Run the complete migration in one SQL Editor invocation. It adds the participant-only relationship reader and one transactional writer. Both derive the actor from Supabase Auth. The reader resolves exact usernames from the relationship, returning only request ID, public usernames, and status. It uses cursor pagination. Existing username search remains limited to the deployed Auth-backed directory.

The writer revokes direct client INSERT, UPDATE and DELETE privileges on FriendRequest and becomes the only authenticated mutation path. It checks actor, peer, request ID, and allowed state. An accepted request represents one mutual friendship. The sender can create a pending request, only the receiver can respond, and either participant can remove an accepted friendship. After rejection, either participant may send again. The same unordered pair is updated atomically to a new pending request with a fresh ID and current sender. Concurrent or stale transitions fail to match and do not overwrite a successful transition.

No relationship rows are changed by deployment. If an emergency requires disabling Friends, revoke EXECUTE on the two new functions from authenticated in SQL Editor. Leave existing data, participant RLS and direct write revocations in place. This contains access through the new application path and preserves data. It does not restore the prior configuration.

## Read-only post-deployment checks

```sql
SELECT has_function_privilege('authenticated','public.studynook_friend_relationships(text,uuid)','EXECUTE')
           AS authenticated_reader,
       has_function_privilege('authenticated','public.studynook_change_friend_request(text,text,uuid)','EXECUTE')
           AS authenticated_writer,
       has_function_privilege('anon','public.studynook_friend_relationships(text,uuid)','EXECUTE')
           AS anon_reader,
       has_function_privilege('anon','public.studynook_change_friend_request(text,text,uuid)','EXECUTE')
           AS anon_writer,
       has_column_privilege('authenticated','public."FriendRequest"','status','UPDATE')
           AS direct_update,
       has_table_privilege('authenticated','public."FriendRequest"','DELETE') AS direct_delete,
       has_column_privilege('authenticated','public."UserAccount"','password','SELECT')
           AS password_visible;
```

Expect only the first two values to be true. During manual testing inspect only the test pair:

```sql
SELECT sender.username AS sender, receiver.username AS receiver, request.status
FROM public."FriendRequest" request
JOIN public."UserAccount" sender ON sender.user_id=request.sender_id
JOIN public."UserAccount" receiver ON receiver.user_id=request.receiver_id
WHERE (sender.username='tingtest' AND receiver.username='tingtest2')
   OR (sender.username='tingtest2' AND receiver.username='tingtest');
```

Expect one row per pair throughout the request lifecycle and no row after removing an accepted friendship. SQL Editor is privileged. Its output does not demonstrate authenticated isolation.

## Manual verification with app.Launcher

1. Sign in as `tingtest`, search for `tingtest2` without first signing that account in during this app run, and send a request. Confirm Outgoing updates. Search for yourself and for a nonexistent name. Confirm neither appears as a valid target.
2. Repeat Send and verify the duplicate is rejected. Sign in as `tingtest2`, confirm Incoming, then try sending in the opposite direction while pending. It should direct you to Incoming.
3. Accept. Check Friends for both accounts. Log out and in, then quit and relaunch the app. Verify the relationship survives. Remove it as either user and verify it disappears for both.
4. Send again and decline as the recipient. Verify pending lists clear. Resend after the rejection, trying the reverse direction as well. Confirm the pair has one pending row and the new receiver must accept it.
5. Repeat an action after the underlying request has been removed, or test using a second app instance, and confirm the UI reports the missing or changed state. Sign out during a refresh and check the next session cannot see the previous list.
6. If you need a third account, create a dedicated test account through the normal Signup screen with a unique test username, then sign in. It should see neither the test pair's requests nor their friendship. For direct isolation checks, use the app's authenticated REST client with that account to request relationship rows and try a mutation against a known test request ID. Expect no rows and a conflict. Use test IDs only. Never use a teammate's account as the outsider.
7. Keep the app at its default 800×500 size and check all Friends lists and controls fit beside the navigation. Resize and verify scrolling. Smoke-test Study Goal persistence, History, Focus Session with Weather, and Calendar.

Network requests run in a background worker. Friends actions on a single screen are serialized while a request is in flight. Use Refresh to see updates made in another session. Live authentication, persistence, and isolation require this manual check after deployment.
