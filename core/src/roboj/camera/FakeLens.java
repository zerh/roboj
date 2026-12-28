package roboj.camera;

import roboj.device.Answer;
import roboj.device.Photo;
import roboj.plugin.NativeBox;
import roboj.plugin.Plugins;
import roboj.ui.DrawnBox;
import roboj.ui.Icon;

/**
 * The one that {@code roboj test} uses. The test says what the camera sees:
 *
 * <pre>
 * app.tap("Scan");
 * FakeLens.now().sees("7460001234567");
 * assert app.shows("Rice");
 * </pre>
 */
public final class FakeLens implements Lens {
    private Seeing last;

    /** The camera that is open. */
    public static Seeing now() {
        if (!(Plugins.get(Lens.class) instanceof FakeLens lens) || lens.last == null || !lens.last.isOpen()) throw new IllegalStateException("No camera is open");
        return lens.last;
    }

    @Override
    public Engine open(Events events, boolean front, boolean codes) {
        last = new Seeing(events, front, codes);
        events.ready(true);
        return last;
    }

    /** An open camera. */
    public static final class Seeing implements Engine {
        private final Events events;
        private final boolean codes;
        private boolean front, torch, open = true;
        /** What {@code takePhoto} gives. */
        public Photo photo = new Photo(new byte[] {1, 1});

        private Seeing(Events events, boolean front, boolean codes) {
            this.events = events;
            this.front = front;
            this.codes = codes;
        }

        /** As if there were a code in front of it. */
        public void sees(String code) {
            if (!codes) throw new IllegalStateException("The camera does not look for codes: the CameraView needs onCode");
            events.code(code);
        }

        /** As if the person did not allow it. */
        public void deny() {
            events.denied();
        }

        public boolean isFront() {
            return front;
        }

        public boolean isTorchOn() {
            return torch;
        }

        /** False when it is no longer on screen. */
        public boolean isOpen() {
            return open;
        }

        @Override public NativeBox box() { return new DrawnBox(Icon.CAMERA, () -> "", null); }
        @Override public void torch(boolean on) { torch = on; }
        @Override public void photo(Answer<Photo> answer) { answer.ok(photo); }
        @Override public void close() { open = false; }

        @Override
        public void front(boolean yes) {
            front = yes;
            events.ready(!yes);
        }
    }
}
