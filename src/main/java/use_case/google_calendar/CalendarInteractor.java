package use_case.google_calendar;

import entity.CalendarEvent;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static use_case.google_calendar.CalendarOutputData.Result.*;

/** Manages events in the configured display zone and delegates storage to the calendar adapter. */
public final class CalendarInteractor implements CalendarInputBoundary {
    private final String userId;
    private final ZoneId zone;
    private final CalendarEventDataAccessInterface dataAccess;
    private final CalendarOutputBoundary output;
    private final CalendarConnectionAccess connection;

    public CalendarInteractor(String userId, ZoneId zone, CalendarEventDataAccessInterface dataAccess,
                              CalendarOutputBoundary output) {
        this(userId, zone, dataAccess, output, null);
    }

    public CalendarInteractor(String userId, ZoneId zone, CalendarEventDataAccessInterface dataAccess,
                              CalendarOutputBoundary output, CalendarConnectionAccess connection) {
        this.connection = connection;
        this.userId = userId;
        this.zone = zone;
        this.dataAccess = dataAccess;
        this.output = output;
    }

    @Override
    public void checkConnection() {
        execute(() -> {
            boolean connected = connection != null && connection.isConnected(userId);
            present(connected ? CONNECTED : DISCONNECTED, "");
        });
    }

    @Override
    public void connect() {
        execute(() -> {
            connection.connect(userId);
            present(CONNECTED, "Google Calendar connected.");
        });
    }

    @Override
    public void disconnect() {
        execute(() -> {
            connection.disconnect(userId);
            present(DISCONNECTED, "Google Calendar disconnected on this device.");
        });
    }

    @Override
    public void viewUpcoming() {
        execute(() -> presentEvents(dataAccess.getUpcomingEvents(userId)));
    }

    @Override
    public void viewRange(LocalDate from, LocalDate through) {
        execute(() -> {
            if (from == null || through == null || through.isBefore(from)) {
                throw new IllegalArgumentException("Enter a valid date range.");
            }
            presentEvents(dataAccess.getEvents(userId, from.atStartOfDay(zone).toInstant(),
                    through.plusDays(1).atStartOfDay(zone).toInstant()));
        });
    }

    @Override
    public void create(CalendarInputData input) {
        execute(() -> {
            dataAccess.createEvent(userId, event(null, "primary", input));
            present(CREATED, "Event created.");
        });
    }

    @Override
    public void update(CalendarEvent selected, CalendarInputData input) {
        execute(() -> {
            requireSelection(selected);
            if (!selected.isEditable() || spansMultipleDisplayDates(selected)) {
                throw new IllegalArgumentException("This event cannot be edited in StudyNook.");
            }
            dataAccess.updateEvent(userId, event(selected.getEventId(), selected.getCalendarId(), input));
            present(UPDATED, "Event updated.");
        });
    }

    @Override
    public void delete(CalendarEvent selected) {
        execute(() -> {
            requireSelection(selected);
            if (!selected.isDeletable()) {
                throw new IllegalArgumentException("You cannot delete this event.");
            }
            dataAccess.deleteEvent(userId, selected.getCalendarId(), selected.getEventId());
            present(DELETED, "Event deleted.");
        });
    }

    private boolean spansMultipleDisplayDates(CalendarEvent event) {
        return !event.getStartTime().withZoneSameInstant(zone).toLocalDate()
                .equals(event.getEndTime().withZoneSameInstant(zone).toLocalDate());
    }

    private static void requireSelection(CalendarEvent selected) {
        if (selected == null || selected.getEventId() == null) {
            throw new IllegalArgumentException("Select an existing event first.");
        }
    }

    private CalendarEvent event(String id, String calendarId, CalendarInputData input) {
        if (input == null || input.getDate() == null || input.getStart() == null || input.getEnd() == null) {
            throw new IllegalArgumentException("Enter an event date and both times.");
        }
        ZonedDateTime start = resolve(LocalDateTime.of(input.getDate(), input.getStart()));
        ZonedDateTime end = resolve(LocalDateTime.of(input.getDate(), input.getEnd()));
        return new CalendarEvent(id, calendarId, input.getTitle(), input.getDescription(), start, end);
    }

    private ZonedDateTime resolve(LocalDateTime localTime) {
        if (zone.getRules().getValidOffsets(localTime).size() != 1) {
            throw new IllegalArgumentException("Choose a time outside the daylight saving clock change.");
        }
        return localTime.atZone(zone);
    }

    private void presentEvents(List<CalendarEvent> events) {
        List<CalendarEvent> sorted = new ArrayList<>(events);
        sorted.sort(Comparator.comparing(event -> event.getStartTime().toInstant()));
        output.present(new CalendarOutputData(LOADED, sorted, sorted.isEmpty() ? "No events in this view." : ""));
    }

    private void present(CalendarOutputData.Result result, String message) {
        output.present(new CalendarOutputData(result, List.of(), message));
    }

    private void execute(Runnable operation) {
        try {
            operation.run();
        }
        catch (CalendarAccessException exception) {
            present(exception.requiresReconnect() ? DISCONNECTED : ERROR, exception.getMessage());
        }
        catch (IllegalArgumentException | java.time.DateTimeException exception) {
            present(ERROR, exception.getMessage());
        }
    }
}
