package roboj.signal;

import java.util.function.Supplier;

/** Valor derivado: se recalcula solo cuando se lee y algo de lo que depende cambió. */
public final class Computed<T> implements Supplier<T> {
    private final Supplier<T> body;
    private T value;
    private boolean dirty = true;

    private final Reactive.Source out = new Reactive.Source() {};
    private final Reactive.Computation in = new Reactive.Computation() {
        @Override
        void invalidate() {
            if (dirty) return;
            dirty = true;
            unsubscribe();
            out.changed();
        }
    };

    Computed(Supplier<T> body) {
        this.body = body;
    }

    @Override
    public T get() {
        out.read();
        if (dirty) {
            value = in.track(body);
            dirty = false;
        }
        return value;
    }
}
