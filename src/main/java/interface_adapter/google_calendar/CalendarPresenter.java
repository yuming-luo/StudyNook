package interface_adapter.google_calendar;

import use_case.google_calendar.CalendarOutputBoundary;
import use_case.google_calendar.CalendarOutputData;

public final class CalendarPresenter implements CalendarOutputBoundary {
    private final CalendarViewModel model;

    public CalendarPresenter(CalendarViewModel model) {
        this.model = model;
    }

    @Override
    public void present(CalendarOutputData output) {
        model.apply(output.getResult(), output.getEvents(), output.getMessage());
    }
}
