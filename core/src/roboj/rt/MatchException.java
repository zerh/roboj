package roboj.rt;

/** Replaces {@code java.lang.MatchException}, which does not exist on phones. */
@SuppressWarnings("serial")
public final class MatchException extends RuntimeException {
    public MatchException(String message, Throwable cause) {
        super(message, cause);
    }
}
