package use_case.focus_session;

import entity.FocusSession.TimerMode;
import org.junit.jupiter.api.Test;
import use_case.view_study_history.StudyHistoryEntry;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FocusSessionRecordingTest {
    private final TestClock clock = new TestClock();
    private final List<StudyHistoryEntry> records = new ArrayList<>();
    private String savedId;
    private final FocusSessionInteractor interactor = new FocusSessionInteractor(new FocusSessionOutputBoundary() {
        @Override public void prepareSuccessView(FocusSessionOutputData output) { }
        @Override public void prepareFailView(String error) { fail(error); }
    }, (id, seconds) -> savedId = id, records::add, clock);

    @Test
    void countdownEmitsOnceWithOriginalIdAndStartDateAcrossMidnight() {
        interactor.start(new FocusSessionInputData(35, TimerMode.COUNT_DOWN, "Tea"));
        tick(35);
        interactor.end();
        interactor.checkPauseTimeout();
        StudyHistoryEntry entry = onlyEntry(35, "TIMER_FINISHED");
        assertEquals(savedId, entry.getSessionId().toString());
        assertEquals(LocalDate.of(2026, 11, 29), entry.getStartTime().toLocalDate());
        assertEquals(LocalDate.of(2026, 11, 30), entry.getEnded().atZone(entry.getZone()).toLocalDate());
    }

    @Test
    void manualEndingKeepsActiveTimeAcrossMultiplePauses() {
        interactor.start(new FocusSessionInputData(0, TimerMode.COUNT_UP, "Tea"));
        tick(20);
        for (int index = 0; index < 2; index++) {
            interactor.pause();
            tick(55);
            interactor.resume();
            tick(11);
        }
        interactor.end();
        interactor.end();
        onlyEntry(42, "MANUAL");
    }

    @Test
    void pauseTimeoutSavesPositiveTimeAndCannotSaveAgain() {
        interactor.start(new FocusSessionInputData(0, TimerMode.COUNT_UP, "Tea"));
        tick(12);
        interactor.pause();
        tick(900);
        interactor.checkPauseTimeout();
        interactor.resume();
        interactor.end();
        onlyEntry(12, "PAUSE_TIMEOUT");
    }

    @Test
    void zeroSecondSessionIsNotRecorded() {
        interactor.start(new FocusSessionInputData(0, TimerMode.COUNT_UP, "Tea"));
        interactor.end();
        assertTrue(records.isEmpty());
    }

    private StudyHistoryEntry onlyEntry(int seconds, String reason) {
        assertEquals(1, records.size());
        StudyHistoryEntry entry = records.get(0);
        assertEquals(seconds, entry.getActiveSeconds());
        assertEquals(reason, entry.getEndReason());
        return entry;
    }

    private void tick(int seconds) {
        clock.now = clock.now.plusSeconds(seconds);
        interactor.updateElapsedTime(seconds);
    }

    private static final class TestClock extends Clock {
        private Instant now = Instant.parse("2026-11-30T04:59:45Z");

        @Override public Instant instant() { return now; }
        @Override public ZoneId getZone() { return ZoneId.of("America/Toronto"); }
        @Override public Clock withZone(ZoneId zone) { return Clock.fixed(now, zone); }
    }
}
