package roboj.data;

/** Something SQLite rejected, or a result that does not fit where it was asked to go. */
public final class DatabaseException extends RuntimeException {
    public DatabaseException(String message) {
        super(message);
    }

    DatabaseException(String message, Throwable cause) {
        super(message, cause);
    }
}
