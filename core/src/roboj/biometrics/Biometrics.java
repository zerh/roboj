package roboj.biometrics;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import roboj.platform.Services;
import roboj.plugin.Plugins;

/**
 * Asks for the fingerprint or the face of whoever has the phone:
 *
 * <pre>
 * if (Biometrics.available()) Biometrics.confirm("Open your account", ok -&gt; { if (ok) open(); });
 * </pre>
 *
 * It says that the person is the one of the phone, not which person it is. Keep another way in, such
 * as a password: not all phones have this, and not everybody uses it.
 */
public interface Biometrics {
    /** Whether the phone has it and the person has set it up. */
    boolean ready();

    /** {@code done} is false if the person cancels or is not recognized. It can come from any thread. */
    void ask(String reason, Consumer<Boolean> done);

    static boolean available() {
        return Plugins.has(Biometrics.class) && Plugins.get(Biometrics.class).ready();
    }

    /** The phone shows {@code reason}. {@code done} is false if the person cancels, is not recognized, or it is not available. */
    static void confirm(String reason, Consumer<Boolean> done) {
        if (!available()) {
            done.accept(false);
            return;
        }
        AtomicBoolean answered = new AtomicBoolean();
        Plugins.get(Biometrics.class).ask(reason, ok -> {
            if (!answered.getAndSet(true)) Services.onUi(() -> done.accept(ok));
        });
    }
}
