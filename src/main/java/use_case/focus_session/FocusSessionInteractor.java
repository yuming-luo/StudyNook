package use_case.focus_session;

import entity.FocusSession.FocusSession;
import java.util.UUID;
import entity.FocusSession.SessionState;
import java.time.Instant;
import java.time.Clock;
import java.util.function.Consumer;
import use_case.view_study_history.StudyHistoryEntry;

public class FocusSessionInteractor implements FocusSessionInputBoundary{

    private FocusSession currentSession;
    // This is a private attribute belonging to the implementor
    private final FocusSessionOutputBoundary outputBoundary;
    private String selectedDrink;
    private final FocusSessionDataAccessInterface dataAccess;
    private String sessionId;
    private final Consumer<StudyHistoryEntry> completedSession;
    private final Clock clock;
    private Instant sessionStartTime;

    public FocusSessionInteractor(
            FocusSessionOutputBoundary outputBoundary,
            FocusSessionDataAccessInterface dataAccess) {
        this(outputBoundary, dataAccess, entry -> { }, Clock.systemDefaultZone());
    }

    public FocusSessionInteractor(
            FocusSessionOutputBoundary outputBoundary,
            FocusSessionDataAccessInterface dataAccess,
            Consumer<StudyHistoryEntry> completedSession, Clock clock) {
        this.outputBoundary = outputBoundary;
        this.dataAccess = dataAccess;
        this.completedSession = completedSession;
        this.clock = clock;
    }


    @Override
    public void start(FocusSessionInputData inputData) {
        this.sessionId = UUID.randomUUID().toString();
        this.sessionStartTime = clock.instant();
        this.currentSession = new FocusSession(
                inputData.getDuration(),
                inputData.getTimerMode(), clock
        );
        this.selectedDrink = inputData.getDrink();
        this.currentSession.start();

        updateOutput();

    }

    @Override
    public void pause() {
        if (currentSession != null && currentSession.getState() == SessionState.RUNNING) {
            currentSession.pause();
        }
        updateOutput();
    }

    @Override
    public void resume() {
        if (this.currentSession != null && this.currentSession.getState() == SessionState.PAUSED) {
            this.currentSession.resume();
            if (this.currentSession.getState() == SessionState.ENDED) {
                saveStudyTime();
            }
        }
        updateOutput();
    }

    @Override
    public void end() {
        if (this.currentSession != null && (this.currentSession.getState() == SessionState.RUNNING
                || this.currentSession.getState() == SessionState.PAUSED)) {
            this.currentSession.checkPauseTimeout();
            this.currentSession.end();
            saveStudyTime();
        }
        updateOutput();
    }

    @Override
    public void updateElapsedTime(int secondsPassed) {
        if (this.currentSession != null && this.currentSession.getState() == SessionState.RUNNING) {
            this.currentSession.updateElapsedTime(secondsPassed);

            if (this.currentSession.getState() == SessionState.COMPLETED) {
                saveStudyTime();
            }
        }
        updateOutput();
    }

    @Override
    public void checkPauseTimeout() {
        if (this.currentSession != null && this.currentSession.getState() == SessionState.PAUSED) {
            this.currentSession.checkPauseTimeout();
            if (this.currentSession.getState() == SessionState.ENDED) {
                saveStudyTime();
            }
        }
        updateOutput();
    }

    private void updateOutput() {
        if (this.currentSession == null) {
            return;
        }
        FocusSessionOutputData outputData = new FocusSessionOutputData(
                this.currentSession.getState(),
                this.currentSession.getTimerType(),
                this.currentSession.getElapsedSeconds(),
                this.currentSession.getRemainingSeconds(),
                this.currentSession.getRemainingPausedSeconds(),
                this.currentSession.getSessionEndReason(),
                this.selectedDrink
        );
        if (this.currentSession == null) {
            return;
        }
        outputBoundary.prepareSuccessView(outputData);

    }

    private void saveStudyTime() {
        int elapsedSeconds = currentSession.getElapsedSeconds();
        dataAccess.saveStudyTime(sessionId, elapsedSeconds);

        if (elapsedSeconds > 0) {
            completedSession.accept(StudyHistoryEntry.completed(UUID.fromString(sessionId), sessionStartTime,
                    clock.instant(), clock.getZone(), elapsedSeconds, selectedDrink,
                    currentSession.getSessionEndReason().name()));
        }
    }
}
