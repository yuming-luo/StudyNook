package use_case.friends;

/** A failure to load or change Friends data. */
public final class FriendsStorageException extends RuntimeException {
    public FriendsStorageException(Throwable cause) {
        super(cause);
    }
}
