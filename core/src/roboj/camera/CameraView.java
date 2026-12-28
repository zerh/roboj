package roboj.camera;

import java.util.function.Consumer;
import roboj.device.Answer;
import roboj.device.Photo;
import roboj.platform.Services;
import roboj.platform.Words;
import roboj.plugin.NativeBox;
import roboj.plugin.Plugins;
import roboj.signal.Signal;
import roboj.ui.NativeView;

/**
 * What the camera sees, inside a screen of the app. It takes photos and reads codes:
 *
 * <pre>
 * CameraView camera = new CameraView().onCode(text -&gt; open(text));
 * add(camera.grow());
 * </pre>
 *
 * The permission is asked for by itself. For only a photo, {@code Camera.takePhoto} opens the camera
 * of the phone, and does not need this.
 */
public final class CameraView extends NativeView<CameraView> {
    /** The same code is not said twice while the camera is still looking at it. */
    private static final long AGAIN = 2_000_000_000L;

    /** Whether it already shows something. */
    public final Signal<Boolean> ready = new Signal<>(false);
    /** The light. {@code torch.set(true)} turns it on, if {@link #hasTorch}. */
    public final Signal<Boolean> torch = new Signal<>(false);
    public final Signal<Boolean> hasTorch = new Signal<>(false);
    /** The camera that looks at the person. It can change at any moment. */
    public final Signal<Boolean> front = new Signal<>(false);
    /** Why there is no image, or empty. */
    public final Signal<String> error = new Signal<>("");

    private Lens.Engine engine;
    private Consumer<String> onCode;
    private String lastCode;
    private long lastSeen;

    public CameraView() {
        bind(torch, on -> {
            if (engine != null) engine.torch(on);
        });
        bind(front, yes -> {
            if (engine == null) return;
            ready.set(false);
            torch.set(false);
            engine.front(yes);
        });
    }

    /** Reads QR codes and the barcodes of products. Say it before the component is on screen. */
    public CameraView onCode(Consumer<String> action) {
        onCode = action;
        return this;
    }

    /** Takes one of what it sees. Nothing happens if there is no image: see {@link #ready}. */
    public void takePhoto(Consumer<Photo> done) {
        if (engine != null && ready.peek()) engine.photo(Services.answer(camera(), done));
    }

    private static String camera() {
        return Words.say("la cámara", "the camera");
    }

    /** Taller than wide, as people hold a phone. */
    @Override
    protected float shape() {
        return 3 / 4f;
    }

    @Override
    protected NativeBox open() {
        error.set("");
        lastCode = null;
        Seen seen = new Seen();
        engine = Plugins.get(Lens.class).open(seen, front.peek(), onCode != null);
        seen.from = engine;
        return engine.box();
    }

    @Override
    protected void closed() {
        engine.close();
        engine = null;
        ready.set(false);
        torch.set(false);
    }

    private final class Seen implements Lens.Events {
        private volatile Lens.Engine from;

        /** What the camera of before still says does not count. */
        private void now(Runnable action) {
            Services.onUi(() -> {
                if (engine != null && (from == null || from == engine)) action.run();
            });
        }

        @Override
        public void ready(boolean light) {
            now(() -> {
                error.set("");
                hasTorch.set(light);
                ready.set(true);
            });
        }

        @Override
        public void denied() {
            now(() -> {
                error.set(Words.say("Sin permiso para usar la cámara", "The camera is not allowed"));
                Answer<Object> answer = Services.answer(camera(), x -> {});
                answer.denied();
            });
        }

        @Override
        public void failed(String why) {
            now(() -> {
                ready.set(false);
                error.set(why);
            });
        }

        @Override
        public void code(String text) {
            now(() -> {
                long time = System.nanoTime();
                boolean same = text.equals(lastCode) && time - lastSeen < AGAIN;
                lastCode = text;
                lastSeen = time;
                if (!same && onCode != null) onCode.accept(text);
            });
        }
    }
}
