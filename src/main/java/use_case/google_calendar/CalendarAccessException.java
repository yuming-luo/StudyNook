package use_case.google_calendar;

/** An adapter failure with a message safe to display in StudyNook. */
public final class CalendarAccessException extends RuntimeException {
    private final boolean reconnectRequired;

    public CalendarAccessException(String message) {
        this(message, null);
    }

    public CalendarAccessException(String message, Throwable cause) {
        this(message, cause, false);
    }

    public CalendarAccessException(String message, Throwable cause, boolean reconnectRequired) {
        super(message, cause);
        this.reconnectRequired = reconnectRequired;
    }

    public boolean requiresReconnect() {
        return reconnectRequired;
    }
}
