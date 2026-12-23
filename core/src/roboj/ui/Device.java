package roboj.ui;

import java.util.List;
import java.util.function.Consumer;
import roboj.device.Answer;
import roboj.platform.Platform;

/** Une los servicios del teléfono con la app que está en pantalla. Las apps no lo usan directamente. */
public final class Device {
    private Device() {}

    private static Platform platform;

    /** La plataforma en uso. Se puede fijar antes de crear la {@link UI}. */
    public static void install(Platform p) {
        platform = p;
    }

    public static Platform platform() {
        if (platform == null) throw new IllegalStateException("RoboJ todavía no ha iniciado");
        return platform;
    }

    public static void toast(String message) {
        UI ui = UI.current();
        if (ui != null) platform().window().run(() -> ui.toast(message));
    }

    /**
     * Respuesta que vuelve al hilo de la interfaz y se encarga de lo que salga mal: si falta el
     * permiso, ofrece abrir los ajustes; si falla, lo avisa.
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

    /** Pantallas abiertas, de la primera a la actual. */
    static List<Screen> screens() {
        return UI.current().screens();
    }
}
