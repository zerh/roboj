package roboj.device;

import roboj.platform.Services;

/** The system share menu. */
public interface Share {
    /** One of the two can be null. */
    void open(String text, Photo photo);

    static void text(String text) {
        Services.platform().share().open(text, null);
    }

    static void photo(Photo photo) {
        Services.platform().share().open(null, photo);
    }
}
