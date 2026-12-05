package use_case.google_calendar;

import entity.CalendarEvent;
import java.time.LocalDate;

public interface CalendarInputBoundary {
    void checkConnection();
    void connect();
    void disconnect();
    void viewUpcoming();
    void viewRange(LocalDate from, LocalDate through);
    void create(CalendarInputData input);
    void update(CalendarEvent selected, CalendarInputData input);
    void delete(CalendarEvent selected);
}
