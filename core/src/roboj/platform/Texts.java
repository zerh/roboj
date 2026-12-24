package roboj.platform;

import roboj.ui.Font;

/** Measures text with the app's font. */
public interface Texts {
    float width(String text, Font font);
}
