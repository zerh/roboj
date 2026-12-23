package roboj.device;

import java.util.function.Consumer;
import roboj.ui.Device;

/** Ubicación mientras se usa la app. El permiso se pide solo. */
public interface Location {
    void locate(Answer<Position> answer);

    static void get(Consumer<Position> done) {
        Device.platform().location().locate(Device.answer("tu ubicación", done));
    }
}
