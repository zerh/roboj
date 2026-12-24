package roboj.platform;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import roboj.device.Answer;

/** Connects the classes of {@code roboj.device} with the platform in use. Apps do not need it. */
public final class Services {
    /** What the interface shows when a service does not answer as expected. */
    public interface Feedback {
        void toast(String message);

        /** The user denied something: offer to open the settings. */
        void denied(String what);
    }

    private static Platform platform;
    private static Feedback feedback;
    private static final List<Runnable> LISTENERS = new CopyOnWriteArrayList<>();

    private Services() {}

    public static void install(Platform p, Feedback f) {
        platform = p;
        feedback = f;
        for (Runnable r : LISTENERS) r.run();
    }

    public static Platform platform() {
        if (platform == null) throw new IllegalStateException("RoboJ has not started yet");
        return platform;
    }

    /** Runs {@code action} each time another platform takes over. */
    public static void onInstall(Runnable action) {
        LISTENERS.add(action);
    }

    /** Runs on the UI thread: now if this is it, or as soon as possible. */
    public static void onUi(Runnable action) {
        Window window = platform().window();
        if (window.isUiThread()) action.run();
        else window.run(action);
    }

    /** Shows a message, from any thread. */
    public static void toast(String message) {
        platform().window().run(() -> feedback.toast(message));
    }

    /** Answer that returns to the UI thread and takes care of what goes wrong. */
    public static <T> Answer<T> answer(String what, Consumer<T> done) {
        Platform p = platform();
        return new Answer<>() {
            @Override
            public void ok(T value) {
                p.window().run(() -> done.accept(value));
            }

            @Override
            public void denied() {
                p.window().run(() -> feedback.denied(what));
            }

            @Override
            public void cancelled() {}

            @Override
            public void failed(String reason) {
                toast(reason);
            }
        };
    }
}
