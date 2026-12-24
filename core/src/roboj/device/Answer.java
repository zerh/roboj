package roboj.device;

/**
 * Answer from a phone service. Can be called from any thread, and only once unless the
 * service says otherwise.
 */
public interface Answer<T> {
    void ok(T value);

    /** The user did not allow it. */
    void denied();

    /** The user changed their mind. Not an error. */
    void cancelled();

    void failed(String reason);
}
