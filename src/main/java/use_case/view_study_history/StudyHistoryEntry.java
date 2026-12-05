package use_case.view_study_history;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

public class StudyHistoryEntry {
    private final LocalDateTime startTime;
    private final long activeSeconds;
    private final String drink;
    private final UUID sessionId;
    private final Instant started;
    private final Instant ended;
    private final ZoneId zone;
    private final String endReason;

    public StudyHistoryEntry(LocalDateTime startTime, int durationMinutes, String drink) {
        this(startTime, durationMinutes * 60L, drink);
    }

    public StudyHistoryEntry(LocalDateTime startTime, long activeSeconds, String drink) {
        this(startTime, activeSeconds, drink, null, null, null, null, null);
    }

    private StudyHistoryEntry(LocalDateTime startTime, long activeSeconds, String drink, UUID sessionId,
                              Instant started, Instant ended, ZoneId zone, String endReason) {
        this.startTime = startTime;
        this.activeSeconds = activeSeconds;
        this.drink = drink;
        this.sessionId = sessionId;
        this.started = started;
        this.ended = ended;
        this.zone = zone;
        this.endReason = endReason;
    }

    public static StudyHistoryEntry completed(UUID sessionId, Instant started, Instant ended, ZoneId zone,
                                              int activeSeconds, String drink, String reason) {
        return new StudyHistoryEntry(LocalDateTime.ofInstant(started, zone), activeSeconds,
                drink, sessionId, started, ended, zone, reason);
    }

    public LocalDateTime getStartTime() { return startTime; }
    public int getDurationMinutes() { return Math.toIntExact(activeSeconds / 60); }
    public long getActiveSeconds() { return activeSeconds; }
    public String getDrink() { return drink; }
    public UUID getSessionId() { return sessionId; }
    public Instant getStarted() { return started; }
    public Instant getEnded() { return ended; }
    public ZoneId getZone() { return zone; }
    public String getEndReason() { return endReason; }
}
