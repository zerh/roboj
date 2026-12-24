package roboj.device;

import roboj.platform.Services;

/** System clipboard. */
public interface Clipboard {
    /** Null if there is no text. */
    String read();

    void write(String text);

    static void copy(String text) {
        Services.platform().clipboard().write(text);
    }

    static String paste() {
        return Services.platform().clipboard().read();
    }
}
