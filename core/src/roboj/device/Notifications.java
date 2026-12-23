package roboj.device;

import java.time.Duration;
import roboj.ui.Device;

/** Avisos locales. El permiso se pide solo, la primera vez. */
public interface Notifications {
    /** {@code answer.ok} cuando quedó mostrada o programada. */
    void post(String title, String body, long delayMillis, Answer<Void> answer);

    /** Quita las programadas que todavía no aparecen. */
    void clearScheduled();

    static void show(String title, String body) {
        after(Duration.ZERO, title, body);
    }

    /** La muestra más tarde, aunque la app esté cerrada. */
    static void after(Duration delay, String title, String body) {
        Device.platform().notifications().post(title, body, Math.max(0, delay.toMillis()), Device.answer("las notificaciones", v -> {}));
    }

    static void cancelAll() {
        Device.platform().notifications().clearScheduled();
    }
}
