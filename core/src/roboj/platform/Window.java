package roboj.platform;

/** The surface where the app lives. */
public interface Window {
    /** Asks to be redrawn as soon as possible. */
    void requestFrame();

    /** Whether the current thread is the one that draws. */
    boolean isUiThread();

    /** Runs on the UI thread, from any thread. */
    void run(Runnable task);
}
