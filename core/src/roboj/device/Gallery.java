package roboj.device;

import java.util.function.Consumer;
import roboj.platform.Services;
import roboj.platform.Words;

/** Saved photos. The system shows its own picker and needs no permission. */
public interface Gallery {
    void choose(Answer<Photo> answer);

    static void pickPhoto(Consumer<Photo> done) {
        Services.platform().gallery().choose(Services.answer(Words.say("tus fotos", "your photos"), done));
    }
}
