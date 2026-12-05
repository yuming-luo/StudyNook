package use_case.study_streak;

/** A study data failure with a message safe to present to the user. */
public final class StudyStorageException extends RuntimeException {
    public StudyStorageException(String message) {
        super(message);
    }

    public StudyStorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
