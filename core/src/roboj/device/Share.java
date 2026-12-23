package roboj.device;

import roboj.ui.Device;

/** El menú de compartir del sistema. */
public interface Share {
    /** Uno de los dos puede ser nulo. */
    void open(String text, Photo photo);

    static void text(String text) {
        Device.platform().share().open(text, null);
    }

    static void photo(Photo photo) {
        Device.platform().share().open(null, photo);
    }
}
