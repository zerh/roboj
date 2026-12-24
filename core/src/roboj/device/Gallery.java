package roboj.device;

import java.util.function.Consumer;
import roboj.ui.Device;
import roboj.ui.Words;

/** Saved photos. The system shows its own picker and needs no permission. */
public interface Gallery {
    void choose(Answer<Photo> answer);

    static void pickPhoto(Consumer<Photo> done) {
        Device.platform().gallery().choose(Device.answer(Words.say("tus fotos", "your photos"), done));
    }
}
