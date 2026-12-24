package roboj.device;

import java.util.function.Consumer;
import roboj.ui.Device;
import roboj.ui.Words;

/**
 * Camera. No permission to declare or request: RoboJ does it when you use it.
 *
 * <pre>Camera.takePhoto(photo -> picture.set(photo));</pre>
 */
public interface Camera {
    void capture(Answer<Photo> answer);

    static void takePhoto(Consumer<Photo> done) {
        Device.platform().camera().capture(Device.answer(Words.say("la cámara", "the camera"), done));
    }
}
