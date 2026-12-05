package use_case.google_calendar;

import entity.CalendarEvent;

import java.time.Instant;
import java.util.List;

/**
 * Defines the data access operations for Google Calendar events.
 * Implementations report rejected or failed operations with CalendarAccessException.
 * Lists return stable calendar/event IDs and capability flags for each entry.
 * Set both write flags to false when an individual occurrence cannot be safely targeted.
 * Represent all-day events with a start date and an exclusive end date in the calendar zone.
 */
public interface CalendarEventDataAccessInterface {

    /**
     * Retrieves upcoming calendar events for a Study Nook user.
     *
     * @param userId the Study Nook user ID
     * @return the list of upcoming calendar events
     */
    List<CalendarEvent> getUpcomingEvents(String userId);

    /** Returns events overlapping [startInclusive, endExclusive), including ongoing events. */
    List<CalendarEvent> getEvents(String userId, Instant startInclusive, Instant endExclusive);

    /**
     * Creates a new Google Calendar event.
     *
     * @param userId the Study Nook user ID
     * @param event the event to create
     * @return the created event with its assigned event ID
     */
    CalendarEvent createEvent(String userId, CalendarEvent event);

    /**
     * Updates an existing Google Calendar event.
     * Patch only title, description, start and end. Recheck permission and use the exact event ID.
     *
     * @param userId the Study Nook user ID
     * @param event the event with updated information
     * @return the updated event
     */
    CalendarEvent updateEvent(String userId, CalendarEvent event);

    /**
     * Deletes an existing Google Calendar event.
     * Recheck permission and delete only the exact event ID, never its parent series.
     *
     * @param userId the Study Nook user ID
     * @param calendarId the calendar containing the event
     * @param eventId the event ID to delete
     */
    void deleteEvent(String userId, String calendarId, String eventId);
}
