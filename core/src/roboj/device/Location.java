package roboj.device;

import java.util.function.Consumer;
import roboj.ui.Device;
import roboj.ui.Words;

/** Location while the app is in use. The permission is requested by itself. */
public interface Location {
    void locate(Answer<Position> answer);

    static void get(Consumer<Position> done) {
        Device.platform().location().locate(Device.answer(Words.say("tu ubicación", "your location"), done));
    }
}
