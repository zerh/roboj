package roboj.camera;

import roboj.device.Answer;
import roboj.device.Photo;
import roboj.plugin.NativeBox;

/** The camera of each phone, inside the app. Apps use {@link CameraView}. */
public interface Lens {
    /** Asks for the permission if it is missing. {@code codes} is whether it has to look for them. */
    Engine open(Events events, boolean front, boolean codes);

    interface Engine {
        NativeBox box();

        void front(boolean yes);

        void torch(boolean on);

        void photo(Answer<Photo> answer);

        /** After its box has closed. */
        void close();
    }

    /** What happens in it. It can come from any thread. */
    interface Events {
        /** The image is there. */
        void ready(boolean hasTorch);

        void denied();

        void failed(String why);

        /** It sees a code. It says it again for as long as it sees it. */
        void code(String text);
    }
}
