package use_case.google_calendar;

import entity.CalendarEvent;
import java.util.List;

public final class CalendarOutputData {
    public enum Result { CONNECTED, DISCONNECTED, LOADED, CREATED, UPDATED, DELETED, ERROR }

    private final Result result;
    private final List<CalendarEvent> events;
    private final String message;

    public CalendarOutputData(Result result, List<CalendarEvent> events, String message) {
        this.result = result;
        this.events = List.copyOf(events);
        this.message = message;
    }

    public Result getResult() { return result; }
    public List<CalendarEvent> getEvents() { return events; }
    public String getMessage() { return message; }
}
