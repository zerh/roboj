package roboj.signal;

import java.util.function.Supplier;

/** Derived value: recalculated only when read after something it depends on changed. */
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
