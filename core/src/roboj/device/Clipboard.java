package roboj.device;

import roboj.ui.Device;

/** System clipboard. */
public interface Clipboard {
    /** Null if there is no text. */
    String read();

    void write(String text);

    static void copy(String text) {
        Device.platform().clipboard().write(text);
    }

    static String paste() {
        return Device.platform().clipboard().read();
    }
}
