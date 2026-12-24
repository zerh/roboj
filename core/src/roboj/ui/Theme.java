package roboj.ui;

/**
 * Changes the colors of the whole app while it runs: a brand, the color a person chose, or dark
 * mode from the app's own settings. Everything that uses the variables of styles.css follows.
 *
 * <pre>
 * Theme.set("--primary", "#e11d62");
 * Theme.dark(true);
 * </pre>
 *
 * It lasts until the app is closed. To remember it, keep it in {@link roboj.data.Storage} and set
 * it again in {@link App#start}.
 */
public final class Theme {
    private Theme() {}

    private static UI ui() {
        UI ui = UI.current();
        if (ui == null) throw new IllegalStateException("Theme can be used from App.start() onwards, not before");
        return ui;
    }

    /** The same value in light and in dark mode. */
    public static void set(String variable, String value) {
        set(variable, value, value);
    }

    /** The variable must exist in styles.css or be one of RoboJ's. With a wrong value, nothing changes. */
    public static void set(String variable, String light, String dark) {
        ui().variable(variable, light, dark);
    }

    /** Back to the values of styles.css. */
    public static void reset() {
        ui().resetVariables();
    }

    /** Dark or light, whatever the phone says. */
    public static void dark(boolean on) {
        ui().forceDark(on);
    }

    /** Dark or light as the phone, which is how every app starts. */
    public static void followPhone() {
        ui().forceDark(null);
    }

    /** Whether the app is dark right now. It is read like a signal, so whoever uses it follows it. */
    public static boolean isDark() {
        return ui().isDark();
    }
}
