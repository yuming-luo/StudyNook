package interface_adapter.google_calendar;

import entity.CalendarEvent;
import use_case.google_calendar.CalendarInputBoundary;
import use_case.google_calendar.CalendarInputData;

import java.time.LocalDate;

public final class CalendarController {
    private final CalendarInputBoundary input;

    public CalendarController(CalendarInputBoundary input) {
        this.input = input;
    }

    public void checkConnection() { input.checkConnection(); }

    public void connect() { input.connect(); }

    public void disconnect() { input.disconnect(); }

    public void viewUpcoming() { input.viewUpcoming(); }

    public void viewRange(LocalDate from, LocalDate through) { input.viewRange(from, through); }

    public void create(CalendarInputData event) { input.create(event); }

    public void update(CalendarEvent selected, CalendarInputData event) { input.update(selected, event); }

    public void delete(CalendarEvent selected) { input.delete(selected); }
}
