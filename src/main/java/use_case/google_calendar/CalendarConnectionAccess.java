package use_case.google_calendar;

/** Lifecycle of the optional Google authorization, keyed by the StudyNook account. */
public interface CalendarConnectionAccess {
    boolean isConnected(String userId);

    void connect(String userId);

    void disconnect(String userId);
}
