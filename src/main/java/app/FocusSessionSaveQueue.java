package app;

import javafx.concurrent.Task;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import use_case.view_study_history.StudyHistoryEntry;
import use_case.view_study_history.StudySessionDataAccessInterface;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.BooleanSupplier;

/** JavaFX-owned queue. The immutable head is retained on a failed request. */
final class FocusSessionSaveQueue {
    private final Deque<StudyHistoryEntry> pending = new ArrayDeque<>();
    private final StudySessionDataAccessInterface dao;
    private final BooleanSupplier active;
    private final Runnable refresh;
    private final Label status;
    private final Button retry;
    private boolean saving;
    private boolean failed;

    FocusSessionSaveQueue(StudySessionDataAccessInterface dao, BooleanSupplier active, Runnable refresh,
                          Label status, Button retry) {
        this.dao = dao;
        this.active = active;
        this.refresh = refresh;
        this.status = status;
        this.retry = retry;
        retry.setVisible(false);
        retry.managedProperty().bind(retry.visibleProperty());
        retry.setOnAction(event -> saveNext());
    }

    void enqueue(StudyHistoryEntry entry) {
        if (active.getAsBoolean()) {
            pending.addLast(entry);
            if (!failed) {
                saveNext();
            }
        }
    }

    boolean hasPending() {
        return !pending.isEmpty();
    }

    private void saveNext() {
        if (saving || !active.getAsBoolean() || pending.isEmpty()) {
            return;
        }
        saving = true;
        retry.setVisible(false);
        status.setText("Saving study session…");
        StudyHistoryEntry entry = pending.getFirst();
        Task<Void> save = new Task<Void>() {
            @Override
            protected Void call() {
                if (active.getAsBoolean()) {
                    dao.addSession(entry);
                }
                return null;
            }
        };
        save.setOnSucceeded(event -> {
            saving = false;
            failed = false;
            if (active.getAsBoolean()) {
                pending.removeFirst();
                status.setText("Study session saved.");
                refresh.run();
                saveNext();
            }
        });
        save.setOnFailed(event -> {
            saving = false;
            failed = true;
            if (active.getAsBoolean()) {
                status.setText(save.getException().getMessage());
                retry.setVisible(true);
            }
        });
        Thread worker = new Thread(save, "focus-session-save");
        worker.setDaemon(true);
        worker.start();
    }
}
