package roboj.device;

import java.util.function.Consumer;
import roboj.ui.Device;

/** Fotos guardadas. El sistema muestra su propio selector y no necesita permisos. */
public interface Gallery {
    void choose(Answer<Photo> answer);

    static void pickPhoto(Consumer<Photo> done) {
        Device.platform().gallery().choose(Device.answer("tus fotos", done));
    }
}
