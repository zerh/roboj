package roboj.device;

import java.util.function.Consumer;
import roboj.platform.Services;
import roboj.platform.Words;

/**
 * Camera. No permission to declare or request: RoboJ does it when you use it.
 *
 * <pre>Camera.takePhoto(photo -> picture.set(photo));</pre>
 */
public interface Camera {
    void capture(Answer<Photo> answer);

    static void takePhoto(Consumer<Photo> done) {
        Services.platform().camera().capture(Services.answer(Words.say("la cámara", "the camera"), done));
    }
}
