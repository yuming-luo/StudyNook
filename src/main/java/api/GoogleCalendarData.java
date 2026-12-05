package api;

import com.google.api.client.auth.oauth2.Credential;
import com.google.api.client.auth.oauth2.TokenResponseException;
import com.google.api.client.googleapis.json.GoogleJsonResponseException;
import com.google.api.client.http.HttpResponseException;
import com.google.api.client.extensions.java6.auth.oauth2.AuthorizationCodeInstalledApp;
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeFlow;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.json.JsonFactory;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.client.util.DateTime;
import com.google.api.client.util.store.FileDataStoreFactory;
import com.google.api.services.calendar.Calendar;
import com.google.api.services.calendar.CalendarScopes;
import com.google.api.services.calendar.model.CalendarListEntry;
import com.google.api.services.calendar.model.Event;
import com.google.api.services.calendar.model.EventDateTime;
import com.google.api.services.calendar.model.Events;
import entity.CalendarEvent;
import use_case.google_calendar.CalendarEventDataAccessInterface;
import use_case.google_calendar.CalendarAccessException;
import use_case.google_calendar.CalendarConnectionAccess;
import java.awt.Desktop;
import java.nio.file.Files;
import java.net.URI;
import java.nio.file.Path;
import java.nio.file.Paths;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.time.*;
import java.util.*;

public class GoogleCalendarData implements CalendarEventDataAccessInterface, CalendarConnectionAccess {
    /**
     * Application name.
     */
    private static final String APPLICATION_NAME = "Study Nook";
    /**
     * Global instance of the JSON factory.
     */
    private static final JsonFactory JSON_FACTORY = GsonFactory.getDefaultInstance();
    private static final List<String> SCOPES = List.of(CalendarScopes.CALENDAR_EVENTS,
            "https://www.googleapis.com/auth/calendar.calendarlist.readonly");

    private static final Duration UPCOMING_WINDOW = Duration.ofDays(30);
    private static final String UNTITLED = "(No title)";
    private static final Set<String> WRITE_ROLES = Set.of("owner", "writer");

    private final Object tokenStoreLock = new Object();
    private FileDataStoreFactory tokenStore;

    private FileDataStoreFactory tokenStore() throws IOException {
        synchronized (tokenStoreLock) {
            if (tokenStore == null) {
                Path tokens = Paths.get(System.getProperty("user.home"), ".studynook", "google-calendar-tokens");
                tokenStore = new FileDataStoreFactory(tokens.toFile());
            }
            return tokenStore;
        }
    }

    private GoogleAuthorizationCodeFlow newFlow() throws IOException {
        String configuredPath = System.getenv("STUDYNOOK_GOOGLE_CREDENTIALS");
        if (configuredPath == null || configuredPath.isBlank()) {
            throw new CalendarAccessException("Set STUDYNOOK_GOOGLE_CREDENTIALS to the team's desktop OAuth JSON file.");
        }
        try (var reader = Files.newBufferedReader(Paths.get(configuredPath))) {
            var secrets = com.google.api.client.googleapis.auth.oauth2.GoogleClientSecrets.load(JSON_FACTORY, reader);
            if (secrets.getInstalled() == null) {
                throw new CalendarAccessException("Use a Google OAuth Desktop app credentials file.");
            }
            var builder = new GoogleAuthorizationCodeFlow.Builder(GoogleNetHttpTransport.newTrustedTransport(),
                    JSON_FACTORY, secrets, SCOPES)
                    .setDataStoreFactory(tokenStore())
                    .setRequestInitializer(request -> {
                        request.setLoggingEnabled(false);
                        request.setConnectTimeout(10_000);
                        request.setReadTimeout(15_000);
                    })
                    .setAccessType("offline");
            builder.enablePKCE();
            return builder.build();
        }
        catch (CalendarAccessException failure) {
            throw failure;
        }
        catch (GeneralSecurityException | RuntimeException failure) {
            throw new CalendarAccessException("Could not initialize Google Calendar authorization.", failure);
        }
    }

    private static String key(String userId) {
        return UUID.fromString(userId).toString();
    }

    @Override
    public boolean isConnected(String userId) {
        String config = System.getenv("STUDYNOOK_GOOGLE_CREDENTIALS");
        if (config == null || config.isBlank()) {
            return false;
        }
        try {
            Credential credential = newFlow().loadCredential(key(userId));
            return credential != null;
        }
        catch (IOException failure) {
            throw new CalendarAccessException("Could not read the local Google connection.", failure);
        }
    }

    @Override
    public synchronized void connect(String userId) {
        try {
            GoogleAuthorizationCodeFlow flow = newFlow();
            String account = key(userId);
            flow.getCredentialDataStore().delete(account);
            CalendarOAuthReceiver receiver = new CalendarOAuthReceiver();
            new AuthorizationCodeInstalledApp(flow, receiver) {
                @Override
                protected void onAuthorization(com.google.api.client.auth.oauth2.AuthorizationCodeRequestUrl url)
                        throws IOException {
                    if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                        throw new IOException("Could not open the default browser.");
                    }
                    Desktop.getDesktop().browse(URI.create(url.setState(receiver.state())
                            .set("prompt", "consent").build()));
                }
            }.authorize(account);
        }
        catch (IOException | IllegalArgumentException failure) {
            throw new CalendarAccessException(
                    "Google authorization did not complete. Try Connect Google Calendar again.", failure);
        }
    }

    @Override
    public synchronized void disconnect(String userId) {
        try {
            newFlow().getCredentialDataStore().delete(key(userId));
        }
        catch (IOException failure) {
            throw new CalendarAccessException("Could not remove the local Google connection.", failure);
        }
    }

    Calendar getClient(String userId) throws IOException {
        GoogleAuthorizationCodeFlow flow = newFlow();
        Credential credential = flow.loadCredential(key(userId));
        if (credential == null) {
            throw new CalendarAccessException("Connect Google Calendar first.", null, true);
        }
        Long remaining = credential.getExpiresInSeconds();
        if (credential.getAccessToken() == null || (remaining != null && remaining <= 60)) {
            if (!credential.refreshToken()) {
                throw new CalendarAccessException("Google authorization expired. Reconnect Google Calendar.", null, true);
            }
        }
        return new Calendar.Builder(flow.getTransport(), JSON_FACTORY, request -> {
            credential.initialize(request);
            request.setLoggingEnabled(false);
            request.setConnectTimeout(10_000);
            request.setReadTimeout(15_000);
        }).setApplicationName(APPLICATION_NAME).build();
    }

    private static CalendarAccessException apiFailure(String message, IOException failure) {
        if ((failure instanceof HttpResponseException
                && ((HttpResponseException) failure).getStatusCode() == 401)
                || (failure instanceof TokenResponseException
                && ((TokenResponseException) failure).getDetails() != null
                && "invalid_grant".equals(((TokenResponseException) failure).getDetails().getError()))) {
            return new CalendarAccessException("Google authorization expired or was revoked. Reconnect Google Calendar.",
                    failure, true);
        }
        if (failure instanceof GoogleJsonResponseException
                && ((GoogleJsonResponseException) failure).getStatusCode() == 403) {
            return new CalendarAccessException("Google denied permission for this Calendar operation.", failure);
        }
        return new CalendarAccessException(message, failure);
    }

    // read methods

    public List<CalendarEvent> getUpcomingEvents(String userId) {
        Instant now = Instant.now();
        return getEvents(userId, now, now.plus(UPCOMING_WINDOW));
    }

    public List<CalendarEvent> getEvents(String userId, Instant startInclusive, Instant endExclusive) {
        try {
            Calendar client = getClient(userId);
            com.google.api.client.util.DateTime timeMin =
                    new com.google.api.client.util.DateTime(startInclusive.toEpochMilli());
            com.google.api.client.util.DateTime timeMax =
                    new com.google.api.client.util.DateTime(endExclusive.toEpochMilli());

            List<CalendarEvent> result = new ArrayList<>();
            String calendarPageToken = null;
            do {
                var calendars = client.calendarList().list().setPageToken(calendarPageToken).execute();
                if (calendars.getItems() != null) {
                    for (CalendarListEntry calendar : calendars.getItems()) {
                        result.addAll(listCalendarEvents(client, calendar, timeMin, timeMax));
                    }
                }
                calendarPageToken = calendars.getNextPageToken();
            } while (calendarPageToken != null);

            return result;
        } catch (IOException e) {
            throw apiFailure("Failed to retrieve calendar events.", e);
        }
    }

    private List<CalendarEvent> listCalendarEvents(Calendar client, CalendarListEntry calendar,
                                                   DateTime timeMin, DateTime timeMax) throws IOException {
        List<CalendarEvent> events = new ArrayList<>();
        String pageToken = null;
        do {
            Events page = client.events().list(calendar.getId())
                    .setTimeMin(timeMin)
                    .setTimeMax(timeMax)
                    .setSingleEvents(true)
                    .setOrderBy("startTime")
                    .setShowDeleted(false)
                    .setPageToken(pageToken)
                    .execute();
            if (page.getItems() != null) {
                for (Event event : page.getItems()) {
                    if ("cancelled".equals(event.getStatus()) || event.getId() == null
                            || event.getStart() == null || event.getEnd() == null) {
                        continue;
                    }
                    events.add(toEntity(calendar, event));
                }
            }
            pageToken = page.getNextPageToken();
        } while (pageToken != null);
        return events;
    }

    // write methods

    public CalendarEvent createEvent(String userId, CalendarEvent event) {
        try {
            Calendar client = getClient(userId);
            CalendarListEntry calendar = requireWritableCalendar(client, event.getCalendarId());

            Event created = client.events().insert(event.getCalendarId(), toGoogleEvent(event)).execute();
            return toEntity(calendar, created);
        } catch (IOException e) {
            throw apiFailure("Failed to create calendar event.", e);
        }
    }


    public CalendarEvent updateEvent(String userId, CalendarEvent event) {
        try {
            Calendar client = getClient(userId);
            String calendarId = event.getCalendarId();
            String eventId = event.getEventId();

            if (eventId == null || eventId.isBlank()) {
                throw new CalendarAccessException("An exact event ID is required.");
            }

            CalendarListEntry calendar = requireWritableCalendar(client, calendarId);
            requireWritableOccurrence(client.events().get(calendarId, eventId).execute(), true);
            if (event.isAllDay()) {
                throw new CalendarAccessException("All-day events cannot be edited in StudyNook.");
            }

            Event patch = new Event()
                    .setSummary(event.getTitle())
                    .setDescription(event.getDescription())
                    .setStart(toEventDateTime(event, true))
                    .setEnd(toEventDateTime(event, false));

            Event updated = client.events().patch(calendarId, eventId, patch).execute();
            return toEntity(calendar, updated);
        } catch (IOException e) {
            throw apiFailure("Failed to update calendar event.", e);
        }

    }

    public void deleteEvent(String userId, String calendarId, String eventId) {
        try {
            Calendar client = getClient(userId);
            if (calendarId == null || calendarId.isBlank()) {
                throw new CalendarAccessException("A calendar ID is required.");
            }

            if (eventId == null || eventId.isBlank()) {
                throw new CalendarAccessException("An exact event ID is required.");
            }

            requireWritableCalendar(client, calendarId);
            requireWritableOccurrence(client.events().get(calendarId, eventId).execute(), false);
            client.events().delete(calendarId, eventId).execute(); // exact ID only, never the parent series
        } catch (IOException e) {
            throw apiFailure("Failed to delete calendar event.", e);
        }
    }

    // helper functions to check whether event or calendar is writable or not

    private CalendarListEntry requireWritableCalendar(Calendar client, String calendarId) throws IOException {
        CalendarListEntry calendar = client.calendarList().get(calendarId).execute();
        if (!WRITE_ROLES.contains(calendar.getAccessRole())) {
            throw new CalendarAccessException("You do not have permission to modify this calendar.");
        }
        return calendar;
    }

    static void requireWritableOccurrence(Event event, boolean editing) {
        if (!isEventWritable(event)) {
            throw new CalendarAccessException("This event cannot be modified.");
        }
        if (event.getRecurrence() != null && !event.getRecurrence().isEmpty()) {
            throw new CalendarAccessException("Select a single occurrence rather than an entire recurring series.");
        }
        if (editing && event.getStart() != null && event.getStart().getDate() != null) {
            throw new CalendarAccessException("All-day events cannot be edited in StudyNook.");
        }
    }

    private static boolean isEventWritable(Event event) {
        boolean defaultType = event.getEventType() == null || "default".equals(event.getEventType());
        boolean locked = Boolean.TRUE.equals(event.getLocked());
        return event.getId() != null && defaultType && !locked && !"cancelled".equals(event.getStatus());
    }

    // helper functions to convert between Google event class and our own event entity class

    private CalendarEvent toEntity(CalendarListEntry calendar, Event event) {
        ZoneId calendarZone = calendar.getTimeZone() != null
                ? ZoneId.of(calendar.getTimeZone()) : ZoneId.systemDefault();
        boolean writable = WRITE_ROLES.contains(calendar.getAccessRole()) && isEventWritable(event)
                && (event.getRecurrence() == null || event.getRecurrence().isEmpty());

        EventDateTime start = event.getStart();
        EventDateTime end = event.getEnd();
        boolean allDay = start.getDate() != null;

        ZonedDateTime startTime;
        ZonedDateTime endTime;
        if (allDay) {
            startTime = LocalDate.parse(start.getDate().toStringRfc3339()).atStartOfDay(calendarZone);
            endTime = LocalDate.parse(end.getDate().toStringRfc3339()).atStartOfDay(calendarZone);
        } else {
            ZoneId zone = start.getTimeZone() != null ? ZoneId.of(start.getTimeZone()) : calendarZone;
            startTime = Instant.ofEpochMilli(start.getDateTime().getValue()).atZone(zone);
            endTime = Instant.ofEpochMilli(end.getDateTime().getValue()).atZone(zone);
        }
        if (!endTime.isAfter(startTime)) {
            endTime = startTime.plusMinutes(1);
        }

        String title = event.getSummary() == null || event.getSummary().isBlank()
                ? UNTITLED : event.getSummary();

        return new CalendarEvent(event.getId(), calendar.getId(), title, event.getDescription(),
                startTime, endTime, allDay, writable, writable);
    }

    private Event toGoogleEvent(CalendarEvent event) {
        return new Event()
                .setSummary(event.getTitle())
                .setDescription(event.getDescription())
                .setStart(toEventDateTime(event, true))
                .setEnd(toEventDateTime(event, false));
    }

    private EventDateTime toEventDateTime(CalendarEvent event, boolean isStart) {
        ZonedDateTime time = isStart ? event.getStartTime() : event.getEndTime();
        EventDateTime result = new EventDateTime();
        if (event.isAllDay()) {
            // End stays exclusive: an event on Dec 5 only is start Dec 5, end Dec 6.
            result.setDate(new com.google.api.client.util.DateTime(time.toLocalDate().toString()));
        } else {
            result.setDateTime(new com.google.api.client.util.DateTime(time.toInstant().toEpochMilli()));
            if (!(time.getZone() instanceof ZoneOffset)) { // Google needs an IANA zone, not "+01:00"
                result.setTimeZone(time.getZone().getId());
            }
        }
        return result;
    }
}
