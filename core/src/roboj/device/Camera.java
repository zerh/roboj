package roboj.device;

import java.util.function.Consumer;
import roboj.ui.Device;

/**
 * Cámara. No hay que declarar ni pedir permisos: RoboJ lo hace al usarla.
 *
 * <pre>Camera.takePhoto(photo -> picture.set(photo));</pre>
 */
public interface Camera {
    void capture(Answer<Photo> answer);

    static void takePhoto(Consumer<Photo> done) {
        Device.platform().camera().capture(Device.answer("la cámara", done));
    }
}
