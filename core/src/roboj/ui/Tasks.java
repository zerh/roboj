package roboj.ui;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import roboj.platform.Services;
import roboj.platform.Window;

/** Background work. The result comes back on the UI thread. */
public final class Tasks {
    private Tasks() {}

    private static final ExecutorService POOL = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "roboj-task");
        t.setDaemon(true);
        return t;
    });

    private static final AtomicInteger RUNNING = new AtomicInteger();

    static void background(Runnable work) {
        RUNNING.incrementAndGet();
        POOL.execute(() -> {
            try {
                work.run();
            } finally {
                RUNNING.decrementAndGet();
            }
        });
    }

    /** Whether there is background work left. */
    public static boolean busy() {
        return RUNNING.get() > 0;
    }

    /** Blocks until the background work finishes. Only for tests. */
    public static void awaitIdle() {
        long limit = System.currentTimeMillis() + 10_000;
        while (busy()) {
            if (System.currentTimeMillis() > limit) throw new IllegalStateException("The background work does not finish");
            try {
                Thread.sleep(1);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    /**
     * Runs {@code change} on the UI thread, where signals and components can be touched. For your
     * own threads, such as one that reads a socket.
     */
    public static void ui(Runnable change) {
        Services.platform().window().run(change);
    }

    /** Runs {@code work} on another thread and hands its result, or its error, to the UI thread. */
    public static <T> void run(Callable<T> work, Consumer<T> done, Consumer<Exception> failed) {
        Window window = Services.platform().window();
        background(() -> {
            try {
                T result = work.call();
                window.run(() -> done.accept(result));
            } catch (Exception e) {
                window.run(() -> failed.accept(e));
            }
        });
    }
}
