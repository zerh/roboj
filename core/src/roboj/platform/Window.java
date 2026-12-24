package roboj.platform;

/** The surface where the app lives. */
public interface Window {
    /** The app is dark or light whatever the phone says, or follows it if null: for the status bar and the keyboard. */
    void appearance(Boolean dark);

    /** Asks to be redrawn as soon as possible. */
    void requestFrame();

    /** Whether the current thread is the one that draws. */
    boolean isUiThread();

    /** Runs on the UI thread, from any thread. */
    void run(Runnable task);
}
