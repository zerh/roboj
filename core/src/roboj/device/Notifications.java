package roboj.device;

import java.time.Duration;
import roboj.platform.Services;
import roboj.platform.Words;

/** Local notifications. The permission is requested by itself, the first time. */
public interface Notifications {
    /** {@code answer.ok} once it is shown or scheduled. */
    void post(String title, String body, long delayMillis, Answer<Void> answer);

    /** Removes the scheduled ones that have not appeared yet. */
    void clearScheduled();

    static void show(String title, String body) {
        after(Duration.ZERO, title, body);
    }

    /** Shows it later, even if the app is closed. */
    static void after(Duration delay, String title, String body) {
        Services.platform().notifications().post(title, body, Math.max(0, delay.toMillis()), Services.answer(Words.say("las notificaciones", "notifications"), v -> {}));
    }

    static void cancelAll() {
        Services.platform().notifications().clearScheduled();
    }
}
