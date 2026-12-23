package roboj.signal;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Supplier;

/** Motor de reactividad. Todo ocurre en el hilo de la interfaz. */
public final class Reactive {
    private Reactive() {}

    static Computation current;
    private static int batchDepth;
    private static LinkedHashSet<Effect> queue = new LinkedHashSet<>();
    private static boolean flushing;

    /** Algo que lee signals y debe enterarse cuando cambian. */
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

    /** Algo que se puede leer y observar. */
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

    /** Agrupa varios cambios para que cada efecto corra una sola vez. */
    public static void batch(Runnable body) {
        batchDepth++;
        try {
            body.run();
        } finally {
            batchDepth--;
        }
        flush();
    }

    /** Lee signals sin suscribirse a ellos. */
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
                    throw new IllegalStateException("Ciclo de signals: un efecto modifica un valor del que él mismo depende");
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
