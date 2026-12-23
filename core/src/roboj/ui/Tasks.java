package roboj.ui;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import roboj.platform.Window;

/** Trabajo en segundo plano. El resultado vuelve al hilo de la interfaz. */
public final class Tasks {
    private Tasks() {}

    private static final ExecutorService POOL = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "roboj-tarea");
        t.setDaemon(true);
        return t;
    });

    static void background(Runnable work) {
        POOL.execute(work);
    }

    public static <T> void run(Callable<T> work, Consumer<T> done, Consumer<Exception> failed) {
        Window window = Device.platform().window();
        POOL.execute(() -> {
            try {
                T result = work.call();
                window.run(() -> done.accept(result));
            } catch (Exception e) {
                window.run(() -> failed.accept(e));
            }
        });
    }
}
