package api;

import com.google.api.client.http.LowLevelHttpRequest;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.client.testing.http.MockHttpTransport;
import com.google.api.client.testing.http.MockLowLevelHttpRequest;
import com.google.api.client.testing.http.MockLowLevelHttpResponse;
import com.google.api.services.calendar.Calendar;
import entity.CalendarEvent;
import org.junit.jupiter.api.Test;
import use_case.google_calendar.CalendarAccessException;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

import static org.junit.jupiter.api.Assertions.*;

class GoogleCalendarDataTest {
    private static final Instant START = Instant.parse("2026-12-02T14:00:00Z");
    private static final Instant END = START.plusSeconds(3600);
    private static final String CALENDAR = "{\"id\":\"study-calendar\",\"accessRole\":\"writer\",\"timeZone\":\"America/Toronto\"}";
    private static final String EVENT = "{\"id\":\"instance-1\",\"recurringEventId\":\"series\",\"summary\":\"Study\","
            + "\"start\":{\"dateTime\":\"2026-12-02T14:00:00Z\"},\"end\":{\"dateTime\":\"2026-12-02T15:00:00Z\"}}";
    private final Queue<MockLowLevelHttpResponse> replies = new ArrayDeque<>();
    private final List<String> requests = new ArrayList<>();
    private final List<String> accounts = new ArrayList<>();

    private final GoogleCalendarData adapter = new GoogleCalendarData() {
        @Override
        Calendar getClient(String userId) {
            accounts.add(userId);
            return new Calendar.Builder(new MockHttpTransport() {
                @Override
                public LowLevelHttpRequest buildRequest(String method, String url) {
                    requests.add(method + " " + url);
                    return new MockLowLevelHttpRequest(url).setResponse(replies.remove());
                }
            }, GsonFactory.getDefaultInstance(), null).setApplicationName("StudyNook tests").build();
        }
    };

    @Test
    void readsRangeAndPreservesExclusiveAllDayEnd() {
        reply("{\"items\":[" + CALENDAR + "]}");
        reply("{\"items\":[{\"id\":\"all-day\",\"summary\":\"Exam\",\"start\":{\"date\":\"2026-12-02\"},"
                + "\"end\":{\"date\":\"2026-12-05\"}}]}");
        CalendarEvent event = adapter.getEvents("a", START, END).get(0);
        assertTrue(event.isAllDay());
        assertFalse(event.isEditable());
        assertEquals("2026-12-05", event.getEndTime().toLocalDate().toString());
        assertEquals(List.of("a"), accounts);
        assertTrue(requests.get(1).contains("singleEvents=true"));
        assertTrue(requests.get(1).contains("timeMin="));
        assertTrue(requests.get(1).contains("timeMax="));
    }

    @Test
    void createsOnPrimaryAndPatchesAndDeletesTheExactOccurrence() {
        CalendarEvent input = new CalendarEvent(null, "primary", "Study", "Notes",
                START.atZone(ZoneOffset.UTC), END.atZone(ZoneOffset.UTC));
        reply(CALENDAR);
        reply(EVENT);
        CalendarEvent created = adapter.createEvent("a", input);
        assertTrue(requests.get(1).startsWith("POST "));
        assertTrue(requests.get(1).endsWith("/calendars/primary/events"));
        reply(CALENDAR);
        reply(EVENT);
        reply(EVENT);
        adapter.updateEvent("a", created);
        assertTrue(requests.get(4).startsWith("PATCH "));
        assertTrue(requests.get(4).endsWith("/calendars/study-calendar/events/instance-1"));
        reply(CALENDAR);
        reply(EVENT);
        replies.add(new MockLowLevelHttpResponse().setStatusCode(204));
        adapter.deleteEvent("b", created.getCalendarId(), created.getEventId());
        assertTrue(requests.get(7).startsWith("DELETE "));
        assertTrue(requests.get(7).endsWith("/calendars/study-calendar/events/instance-1"));
        assertEquals(List.of("a", "a", "b"), accounts);
    }

    @Test
    void refusesRecurringSeriesUpdatesAndDeletesBeforeMutation() {
        CalendarEvent selected = new CalendarEvent("series", "study-calendar", "Study", "",
                START.atZone(ZoneOffset.UTC), END.atZone(ZoneOffset.UTC));
        String master = "{\"id\":\"series\",\"recurrence\":[\"RRULE:FREQ=WEEKLY\"]}";
        reply(CALENDAR);
        reply(master);
        assertThrows(CalendarAccessException.class, () -> adapter.updateEvent("a", selected));
        reply(CALENDAR);
        reply(master);
        assertThrows(CalendarAccessException.class, () -> adapter.deleteEvent("a", "study-calendar", "series"));
        assertTrue(requests.stream().allMatch(request -> request.startsWith("GET ")));
    }

    @Test
    void readOnlyAndUnauthorizedResponsesRemainFailures() {
        reply(CALENDAR.replace("writer", "reader"));
        assertThrows(CalendarAccessException.class, () -> adapter.deleteEvent("a", "study-calendar", "one"));
        replies.add(new MockLowLevelHttpResponse().setStatusCode(401).setContentType("application/json")
                .setContent("{\"error\":{\"code\":401,\"message\":\"Fixture\"}}"));
        assertTrue(assertThrows(CalendarAccessException.class, () -> adapter.getUpcomingEvents("b"))
                .requiresReconnect());
    }

    private void reply(String json) {
        replies.add(new MockLowLevelHttpResponse().setStatusCode(200).setContentType("application/json")
                .setContent(json));
    }
}
