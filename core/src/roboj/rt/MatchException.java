package roboj.rt;

/** Reemplaza a {@code java.lang.MatchException}, que no existe en los teléfonos. */
@SuppressWarnings("serial")
public final class MatchException extends RuntimeException {
    public MatchException(String message, Throwable cause) {
        super(message, cause);
    }
}
