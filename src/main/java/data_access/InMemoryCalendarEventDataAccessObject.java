package data_access;

import entity.CalendarEvent;
import use_case.google_calendar.CalendarAccessException;
import use_case.google_calendar.CalendarEventDataAccessInterface;

import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Local development calendar. Events are scoped by StudyNook account and app process. */
public final class InMemoryCalendarEventDataAccessObject implements CalendarEventDataAccessInterface {
    private final Clock clock;
    private final Map<String, Map<List<String>, CalendarEvent>> accounts = new HashMap<>();

    public InMemoryCalendarEventDataAccessObject(Clock clock) {
        this.clock = clock;
    }

    @Override
    public synchronized List<CalendarEvent> getUpcomingEvents(String userId) {
        Instant now = clock.instant();
        return events(userId).values().stream()
                .filter(event -> event.getEndTime().toInstant().isAfter(now))
                .collect(Collectors.toList());
    }

    @Override
    public synchronized List<CalendarEvent> getEvents(String userId, Instant from, Instant to) {
        return events(userId).values().stream()
                .filter(event -> event.getStartTime().toInstant().isBefore(to)
                        && event.getEndTime().toInstant().isAfter(from))
                .collect(Collectors.toList());
    }

    @Override
    public synchronized CalendarEvent createEvent(String userId, CalendarEvent event) {
        CalendarEvent saved = copy(UUID.randomUUID().toString(), event);
        events(userId).put(key(saved.getCalendarId(), saved.getEventId()), saved);
        return saved;
    }

    @Override
    public synchronized CalendarEvent updateEvent(String userId, CalendarEvent event) {
        List<String> key = key(event.getCalendarId(), event.getEventId());
        CalendarEvent existing = find(userId, key);
        if (!existing.isEditable()) {
            throw new CalendarAccessException("You cannot edit this event.");
        }
        CalendarEvent saved = new CalendarEvent(existing.getEventId(), existing.getCalendarId(),
                event.getTitle(), event.getDescription(), event.getStartTime(), event.getEndTime(),
                existing.isAllDay(), existing.isEditable(), existing.isDeletable());
        events(userId).put(key, saved);
        return saved;
    }

    @Override
    public synchronized void deleteEvent(String userId, String calendarId, String eventId) {
        List<String> key = key(calendarId, eventId);
        if (!find(userId, key).isDeletable()) {
            throw new CalendarAccessException("You cannot delete this event.");
        }
        events(userId).remove(key);
    }

    private CalendarEvent find(String userId, List<String> key) {
        CalendarEvent event = events(userId).get(key);
        if (event == null) {
            throw new CalendarAccessException("This event no longer exists in your calendar.");
        }
        return event;
    }

    private Map<List<String>, CalendarEvent> events(String userId) {
        return accounts.computeIfAbsent(userId, ignored -> new HashMap<>());
    }

    private static List<String> key(String calendarId, String eventId) {
        if (eventId == null) {
            throw new CalendarAccessException("Select an existing event first.");
        }
        return List.of(calendarId, eventId);
    }

    private static CalendarEvent copy(String id, CalendarEvent event) {
        return new CalendarEvent(id, event.getCalendarId(), event.getTitle(), event.getDescription(),
                event.getStartTime(), event.getEndTime(), event.isAllDay(), event.isEditable(), event.isDeletable());
    }
}
