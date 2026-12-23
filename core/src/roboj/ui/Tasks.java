package roboj.ui;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Trabajo en segundo plano. El resultado vuelve al hilo de la interfaz. */
public final class Tasks {
    private Tasks() {}

    private static final ExecutorService POOL = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "roboj-tarea");
        t.setDaemon(true);
        return t;
    });

    public static <T> void run(Callable<T> work, Consumer<T> done, Consumer<Exception> failed) {
        UI ui = UI.current();
        POOL.execute(() -> {
            try {
                T result = work.call();
                ui.host.runOnUi(() -> done.accept(result));
            } catch (Exception e) {
                ui.host.runOnUi(() -> failed.accept(e));
            }
        });
    }
}
