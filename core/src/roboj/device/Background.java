package roboj.device;

import java.util.concurrent.Callable;
import java.util.function.Consumer;
import roboj.platform.Services;
import roboj.ui.Tasks;

/**
 * Finishes something that had already started, although the person leaves the app: sending a photo
 * or saving an order. It is a short time, about 30 seconds on an iPhone and a minute on Android.
 * For music there is {@link Player#background}.
 */
public interface Background {
    /** Asks the system for time. What it returns must be run at the end, once, from any thread. */
    Runnable begin(String name);

    /** Like {@link Tasks#run}: {@code work} on another thread, and its result on the UI thread. */
    static <T> void finish(Callable<T> work, Consumer<T> done, Consumer<Exception> failed) {
        Runnable end = Services.platform().background().begin("roboj");
        Tasks.run(work, result -> {
            try {
                done.accept(result);
            } finally {
                end.run();
            }
        }, error -> {
            try {
                failed.accept(error);
            } finally {
                end.run();
            }
        });
    }
}
