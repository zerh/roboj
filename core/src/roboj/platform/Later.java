package roboj.platform;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Runs something on the UI thread after a while, without drawing in the meantime. */
public final class Later {
    private Later() {}

    private static final ScheduledExecutorService CLOCK = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "roboj-later");
        t.setDaemon(true);
        return t;
    });

    public static void run(long millis, Runnable action) {
        Window window = Services.platform().window();
        CLOCK.schedule(() -> window.run(action), millis, TimeUnit.MILLISECONDS);
    }
}
