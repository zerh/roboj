package roboj.ui;

/** Entry point of the app. */
public abstract class App {
    /** What the app shows first: a {@link Screen} or an {@link AppLayout}. */
    public abstract Page start();
}
