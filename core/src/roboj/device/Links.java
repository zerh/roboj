package roboj.device;

import roboj.ui.Device;
import roboj.ui.Words;

/** Opens addresses outside the app: {@code https:}, {@code tel:}, {@code mailto:}... */
public interface Links {
    /** False if nothing on the phone can open it. */
    boolean launch(String url);

    static void open(String url) {
        if (!Device.platform().links().launch(url)) Device.toast(Words.say("No se pudo abrir ", "Could not open ") + url);
    }
}
