package roboj.device;

import roboj.ui.Device;

/** Portapapeles del sistema. */
public interface Clipboard {
    /** Nulo si no hay texto. */
    String read();

    void write(String text);

    static void copy(String text) {
        Device.platform().clipboard().write(text);
    }

    static String paste() {
        return Device.platform().clipboard().read();
    }
}
