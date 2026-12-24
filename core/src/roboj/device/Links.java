package roboj.device;

import roboj.platform.Services;
import roboj.platform.Words;

/** Opens addresses outside the app: {@code https:}, {@code tel:}, {@code mailto:}... */
public interface Links {
    /** False if nothing on the phone can open it. */
    boolean launch(String url);

    static void open(String url) {
        if (!Services.platform().links().launch(url)) Services.toast(Words.say("No se pudo abrir ", "Could not open ") + url);
    }
}
