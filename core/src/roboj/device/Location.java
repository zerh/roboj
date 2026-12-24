package roboj.device;

import java.util.function.Consumer;
import roboj.platform.Services;
import roboj.platform.Words;

/** Location while the app is in use. The permission is requested by itself. */
public interface Location {
    void locate(Answer<Position> answer);

    static void get(Consumer<Position> done) {
        Services.platform().location().locate(Services.answer(Words.say("tu ubicación", "your location"), done));
    }
}
