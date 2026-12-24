package roboj.platform;

/** The surface where the app lives. */
public interface Window {
    /** Asks to be redrawn as soon as possible. */
    void requestFrame();

    /** Runs on the UI thread, from any thread. */
    void run(Runnable task);
}
