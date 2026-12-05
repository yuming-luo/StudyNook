package use_case.google_calendar;

import java.time.LocalDate;
import java.time.LocalTime;

public final class CalendarInputData {
    private final String title;
    private final String description;
    private final LocalDate date;
    private final LocalTime start;
    private final LocalTime end;

    public CalendarInputData(String title, String description, LocalDate date, LocalTime start, LocalTime end) {
        this.title = title;
        this.description = description;
        this.date = date;
        this.start = start;
        this.end = end;
    }

    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public LocalDate getDate() { return date; }
    public LocalTime getStart() { return start; }
    public LocalTime getEnd() { return end; }
}
