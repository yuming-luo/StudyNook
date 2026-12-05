package use_case.google_calendar;

import data_access.InMemoryCalendarEventDataAccessObject;
import entity.CalendarEvent;
import interface_adapter.google_calendar.CalendarPresenter;
import interface_adapter.google_calendar.CalendarViewModel;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static use_case.google_calendar.CalendarOutputData.Result.*;

class CalendarInteractorTest {
    private static final ZoneId ZONE = ZoneId.of("America/Toronto");
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 29);
    private static final String USER = "student";
    private final InMemoryCalendarEventDataAccessObject store = new InMemoryCalendarEventDataAccessObject(
            Clock.fixed(Instant.parse("2026-11-29T14:00:00Z"), ZoneOffset.UTC));
    private final CalendarViewModel model = new CalendarViewModel();
    private final CalendarInteractor calendar = interactor(store);

    @Test
    void listsUpcomingAndInclusiveDateRangesInStartOrder() {
        calendar.viewUpcoming();
        assertEquals(LOADED, model.getResult());
        assertTrue(model.getEvents().isEmpty());
        assertFalse(model.getMessage().isBlank());

        calendar.create(event("Later", TODAY.plusDays(1), 12, 13));
        calendar.create(event("Before today", TODAY.minusDays(1), 15, 16));
        calendar.create(event("Ongoing", TODAY, 8, 10));
        calendar.create(event("Today", TODAY, 10, 11));

        calendar.viewUpcoming();
        assertEquals(List.of("Ongoing", "Today", "Later"), titles());
        calendar.viewRange(TODAY.minusDays(1), TODAY);
        assertEquals(List.of("Before today", "Ongoing", "Today"), titles());
        calendar.viewRange(TODAY.plusDays(1), TODAY.plusDays(1));
        assertEquals(List.of("Later"), titles());
        calendar.viewRange(TODAY.plusDays(1), TODAY);
        assertEquals(ERROR, model.getResult());
        assertEquals(List.of("Later"), titles());
    }

    @Test
    void updatesByIdentityAndDeletesOneEventDespiteDuplicateTitles() {
        calendar.create(event("Study", TODAY, 10, 11));
        assertEquals(CREATED, model.getResult());
        calendar.create(event("Study", TODAY, 10, 12));
        calendar.viewUpcoming();
        CalendarEvent original = model.getEvents().get(0);
        calendar.update(original, event("Updated", TODAY, 13, 14));
        assertEquals(UPDATED, model.getResult());
        calendar.viewUpcoming();
        assertEquals(List.of("Study", "Updated"), titles());
        CalendarEvent updated = model.getEvents().get(1);
        assertEquals(original.getEventId(), updated.getEventId());
        assertEquals(original.getCalendarId(), updated.getCalendarId());
        assertEquals("Notes", updated.getDescription());
        assertTrue(store.getUpcomingEvents("other").isEmpty());

        calendar.delete(updated);
        assertEquals(DELETED, model.getResult());
        calendar.viewUpcoming();
        assertEquals(List.of("Study"), titles());
        calendar.update(updated, event("Missing", TODAY, 13, 14));
        assertEquals(ERROR, model.getResult());
        calendar.delete(updated);
        assertEquals(ERROR, model.getResult());
        assertEquals(List.of("Study"), titles());
    }

    @Test
    void rejectsMissingFieldsInvalidTimesAndDaylightSavingGapsWithoutWriting() {
        for (CalendarInputData input : List.of(event(" ", TODAY, 10, 11),
                event("Equal", TODAY, 10, 10), event("Backward", TODAY, 11, 10),
                event("Missing date", null, 10, 11),
                new CalendarInputData("Missing time", null, TODAY, null, LocalTime.NOON),
                event("DST gap", LocalDate.of(2026, 3, 8), 2, 4),
                event("Ambiguous hour", LocalDate.of(2026, 11, 1), 1, 3))) {
            calendar.create(input);
            assertEquals(ERROR, model.getResult());
        }
        assertTrue(store.getUpcomingEvents(USER).isEmpty());
        calendar.create(event("Keep", TODAY, 10, 11));
        calendar.viewUpcoming();
        calendar.update(model.getEvents().get(0), event("Invalid edit", TODAY, 11, 10));
        assertEquals(ERROR, model.getResult());
        assertEquals("Keep", store.getUpcomingEvents(USER).get(0).getTitle());
    }

    @Test
    void displaysAllDayEventsAndRespectsPermissionsAndAccountScope() {
        CalendarEvent saved = store.createEvent(USER, new CalendarEvent(null, "primary", "All day", null,
                TODAY.atStartOfDay(ZONE), TODAY.plusDays(1).atStartOfDay(ZONE), true, false, false));
        calendar.viewRange(TODAY, TODAY);
        assertTrue(model.getEvents().get(0).isAllDay());
        calendar.update(saved, event("Attempt", TODAY, 10, 11));
        assertEquals(ERROR, model.getResult());
        calendar.delete(saved);
        assertEquals(ERROR, model.getResult());
        CalendarEvent other = store.createEvent("other", new CalendarEvent(null, "primary", "Private", null,
                TODAY.atTime(10, 0).atZone(ZONE), TODAY.atTime(11, 0).atZone(ZONE)));
        calendar.delete(other);
        assertEquals(ERROR, model.getResult());
        assertEquals(1, store.getUpcomingEvents("other").size());
        assertEquals(List.of("All day"), titles());
    }

    @Test
    void reportsFailedReadsAndWritesAndKeepsTheLastSuccessfulList() {
        calendar.create(event("Keep", TODAY, 10, 11));
        calendar.viewUpcoming();
        CalendarEvent saved = model.getEvents().get(0);
        CalendarInteractor failed = interactor(new UnavailableCalendar());
        failed.viewUpcoming();
        assertUnavailable();
        failed.viewRange(TODAY, TODAY);
        assertUnavailable();
        failed.create(event("Create", TODAY, 11, 12));
        assertUnavailable();
        failed.update(saved, event("Update", TODAY, 11, 12));
        assertUnavailable();
        failed.delete(saved);
        assertUnavailable();
        assertEquals("Keep", store.getUpcomingEvents(USER).get(0).getTitle());
    }

    private void assertUnavailable() {
        assertEquals(ERROR, model.getResult());
        assertEquals("Connect your Google account.", model.getMessage());
        assertEquals(List.of("Keep"), titles());
    }

    private CalendarInteractor interactor(CalendarEventDataAccessInterface dao) {
        return new CalendarInteractor(USER, ZONE, dao, new CalendarPresenter(model));
    }

    private List<String> titles() {
        return model.getEvents().stream().map(CalendarEvent::getTitle).collect(Collectors.toList());
    }

    private static CalendarInputData event(String title, LocalDate date, int start, int end) {
        return new CalendarInputData(title, "Notes", date, LocalTime.of(start, 0), LocalTime.of(end, 0));
    }

    private static class UnavailableCalendar implements CalendarEventDataAccessInterface {
        private CalendarAccessException unavailable() {
            return new CalendarAccessException("Connect your Google account.");
        }

        @Override
        public List<CalendarEvent> getUpcomingEvents(String userId) { throw unavailable(); }

        @Override
        public List<CalendarEvent> getEvents(String userId, Instant from, Instant to) { throw unavailable(); }

        @Override
        public CalendarEvent createEvent(String userId, CalendarEvent event) { throw unavailable(); }

        @Override
        public CalendarEvent updateEvent(String userId, CalendarEvent event) { throw unavailable(); }

        @Override
        public void deleteEvent(String userId, String calendarId, String eventId) { throw unavailable(); }
    }
}
