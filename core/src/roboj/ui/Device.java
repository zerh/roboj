package roboj.ui;

import java.util.List;
import java.util.function.Consumer;
import roboj.device.Answer;
import roboj.platform.Platform;

/** Connects the phone's services with the app on screen. Apps do not use it directly. */
public final class Device {
    private Device() {}

    private static Platform platform;

    /** The platform in use. Can be set before creating the {@link UI}. */
    public static void install(Platform p) {
        platform = p;
    }

    public static Platform platform() {
        if (platform == null) throw new IllegalStateException("RoboJ has not started yet");
        return platform;
    }

    public static void toast(String message) {
        UI ui = UI.current();
        if (ui != null) platform().window().run(() -> ui.toast(message));
    }

    /**
     * Answer that returns to the UI thread and takes care of what goes wrong: if the permission is
     * missing, offers to open the settings; if it fails, says so.
     */
    public static <T> Answer<T> answer(String what, Consumer<T> done) {
        Platform p = platform();
        return new Answer<>() {
            @Override
            public void ok(T value) {
                p.window().run(() -> done.accept(value));
            }

            @Override
            public void denied() {
                p.window().run(() -> Dialog.confirm(Words.say("Falta un permiso", "Permission needed"),
                        Words.say("Para usar " + what + ", actívalo en los ajustes de la app.", "Turn it on in the app's settings to use this."),
                        Words.say("Abrir ajustes", "Open settings"), p::openSettings));
            }

            @Override
            public void cancelled() {}

            @Override
            public void failed(String reason) {
                toast(reason);
            }
        };
    }

    /** Open screens, from the first to the current one. */
    static List<Screen> screens() {
        return UI.current().screens();
    }
}
