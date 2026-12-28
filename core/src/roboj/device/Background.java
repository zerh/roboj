package roboj.device;

import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import roboj.platform.Services;
import roboj.ui.Tasks;

/**
 * Finishes something that had already started, although the person leaves the app: sending a photo
 * or saving an order. It is a short time, about 30 seconds on an iPhone and a minute on Android.
 * For music there is {@link Player#background}.
 */
public interface Background {
    /** Time that the system gave. */
    interface Time {
        /** Gives it back. It can be called from any thread, and again without doing anything. */
        void end();
    }

    /** Asks the system for time. What it returns must be run at the end, once, from any thread. */
    Runnable ask(String name);

    /**
     * For what does not end by itself, such as a connection: the phone does not stop the app until it is given back, or
     * the time is over.
     *
     * <pre>
     * case HIDDEN -&gt; time = Background.begin("connection");
     * case ACTIVE -&gt; time.end();
     * </pre>
     *
     * {@code name} is for whoever looks for problems with the tools of the phone.
     */
    static Time begin(String name) {
        Runnable back = Services.platform().background().ask(name);
        AtomicBoolean ended = new AtomicBoolean();
        return () -> {
            if (!ended.getAndSet(true)) back.run();
        };
    }

    /** Like {@link Tasks#run}: {@code work} on another thread, and its result on the UI thread. */
    static <T> void finish(Callable<T> work, Consumer<T> done, Consumer<Exception> failed) {
        Time time = begin("roboj");
        Tasks.run(work, result -> {
            try {
                done.accept(result);
            } finally {
                time.end();
            }
        }, error -> {
            try {
                failed.accept(error);
            } finally {
                time.end();
            }
        });
    }
}
