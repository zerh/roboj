package roboj.device;

import roboj.ui.Device;

/** Abre direcciones fuera de la app: {@code https:}, {@code tel:}, {@code mailto:}... */
public interface Links {
    /** Falso si nada en el teléfono puede abrirla. */
    boolean launch(String url);

    static void open(String url) {
        if (!Device.platform().links().launch(url)) Device.toast("No se pudo abrir " + url);
    }
}
