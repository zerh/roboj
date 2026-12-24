package roboj.device;

import roboj.ui.Device;

/** The system share menu. */
public interface Share {
    /** One of the two can be null. */
    void open(String text, Photo photo);

    static void text(String text) {
        Device.platform().share().open(text, null);
    }

    static void photo(Photo photo) {
        Device.platform().share().open(null, photo);
    }
}
