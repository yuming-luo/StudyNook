# StudyNook Google Calendar setup and verification

Ask Onyx for the team's Google OAuth **Desktop app** client JSON through an approved private channel. Confirm the Google Calendar API is enabled and, if the consent screen is in testing mode, that the Google accounts you intend to use are registered test users. Use the existing Google Cloud project.

Save the JSON outside this repository. In the local IntelliJ run configuration for `app.Launcher`, set `STUDYNOOK_GOOGLE_CREDENTIALS` to its absolute path. Leave **Store as project file** unchecked. Credentials, token caches, and browser authorization URLs are private.

StudyNook login still uses Supabase Auth. Opening Calendar while disconnected displays its status and stays inside StudyNook. **Connect Google Calendar** starts consent in the default browser. The desktop flow uses PKCE, a one-use state value checked on an ephemeral IPv4 loopback port, and a two-minute callback timeout if the browser is closed. The adapter requests event access and read-only access to the calendar list. Event reads and writes only use cached credentials and refresh tokens.

The Google SDK stores authorizations under `~/.studynook/google-calendar-tokens`, partitioned by the verified StudyNook UUID. Signing out closes the StudyNook view and retains that account's Google connection for its next login. **Disconnect Google Calendar** removes the current account's local authorization. Google-side revocation is managed through the Google account. Already submitted Google requests may complete for their original account after logout. Their results are ignored by StudyNook.

## Manual verification

Use only designated Google test accounts and temporary events.

1. Run `app.Launcher` and sign in to StudyNook. Open Calendar. Verify that a disconnected account shows Connect and that opening the screen does not launch a browser.
2. Click Connect. Deny consent once and confirm the app becomes usable again. Connect again and approve. Confirm connected status and that events for the displayed date range appear.
3. Check the default date range, including any earlier events today. Check **Upcoming**, **Show range**, and **Refresh** with two different ranges. Check the timezone display, an all-day event, and a multi-day event.
4. Create **StudyNook temporary test** with tomorrow's date, a time, and a description. Confirm it appears in the primary calendar on Google Calendar.
5. Edit that event's title and time in StudyNook. Verify it remains one event on Google Calendar. Delete that same temporary event, then confirm its removal on Google Calendar.
6. If available, check a read-only calendar and a temporary recurring test event. Verify read-only controls stay disabled. Edit or delete only a single test occurrence and confirm the other occurrences remain. The app blocks whole-series changes.
7. Quit and reopen StudyNook. Sign in with the same StudyNook account and confirm the local Google connection survives. Sign out and use a different StudyNook account. Check it has its own connection state. If both accounts are connected, use different Google test accounts to confirm the events are distinct.
8. Disconnect the current account. Confirm its events clear without opening a browser. Reconnect explicitly. To verify revoked authorization behavior, revoke StudyNook access on a designated Google test account, then refresh or retry after expiration and reconnect when prompted.
9. Check the Study Goal, History, Focus Session, and Weather views while signed into StudyNook.

Upcoming reads cover the next 30 days. Reads include accessible calendars, and new events use Google's primary calendar. Edits in StudyNook are limited to timed events contained within one display day. All-day events can be viewed and may be deleted if Google permits it. Event mutations use the exact calendar and event IDs. Adding calendars, attendees, and recurring series is outside this screen's scope.

Mocked tests verify API request shape and connection behavior. They do not exercise the team's OAuth client, Google consent, or real Calendar changes.
