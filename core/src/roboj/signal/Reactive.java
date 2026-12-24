package roboj.signal;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Supplier;

/** Reactivity engine. Everything happens on the UI thread. */
public final class Reactive {
    private Reactive() {}

    static Computation current;
    private static int batchDepth;
    private static LinkedHashSet<Effect> queue = new LinkedHashSet<>();
    private static boolean flushing;

    /** Something that reads signals and must know when they change. */
    abstract static class Computation {
        final List<Source> sources = new ArrayList<>();

        abstract void invalidate();

        void unsubscribe() {
            for (Source s : sources) s.subscribers.remove(this);
            sources.clear();
        }

        <T> T track(Supplier<T> body) {
            unsubscribe();
            Computation previous = current;
            current = this;
            try {
                return body.get();
            } finally {
                current = previous;
            }
        }
    }

    /** Something that can be read and observed. */
    abstract static class Source {
        final LinkedHashSet<Computation> subscribers = new LinkedHashSet<>();

        void read() {
            if (current != null && subscribers.add(current)) current.sources.add(this);
        }

        void changed() {
            batchDepth++;
            try {
                for (Computation c : new ArrayList<>(subscribers)) c.invalidate();
            } finally {
                batchDepth--;
            }
            flush();
        }
    }

    static void enqueue(Effect e) {
        queue.add(e);
    }

    /** Groups several changes so each effect runs only once. */
    public static void batch(Runnable body) {
        batchDepth++;
        try {
            body.run();
        } finally {
            batchDepth--;
        }
        flush();
    }

    /** Reads signals without subscribing to them. */
    public static <T> T untracked(Supplier<T> body) {
        Computation previous = current;
        current = null;
        try {
            return body.get();
        } finally {
            current = previous;
        }
    }

    private static void flush() {
        if (batchDepth > 0 || flushing) return;
        flushing = true;
        int rounds = 0;
        try {
            while (!queue.isEmpty()) {
                if (++rounds > 100) {
                    throw new IllegalStateException("Signal cycle: an effect changes a value it depends on");
                }
                LinkedHashSet<Effect> now = queue;
                queue = new LinkedHashSet<>();
                for (Effect e : now) e.run();
            }
        } finally {
            queue.clear();
            flushing = false;
        }
    }
}
