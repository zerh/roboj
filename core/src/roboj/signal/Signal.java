package roboj.signal;

import java.util.Objects;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/** An observable value. Reading it inside {@code () -> ...} creates the dependency. */
public final class Signal<T> extends Reactive.Source implements Supplier<T> {
    private T value;

    public Signal(T initial) {
        value = initial;
    }

    public static <T> Signal<T> signal(T initial) {
        return new Signal<>(initial);
    }

    @SafeVarargs
    @SuppressWarnings("varargs")
    public static <T> ListSignal<T> listSignal(T... items) {
        ListSignal<T> list = new ListSignal<>();
        list.set(java.util.List.of(items));
        return list;
    }

    public static <T> Computed<T> computed(Supplier<T> body) {
        return new Computed<>(body);
    }

    @Override
    public T get() {
        read();
        return value;
    }

    /** Reads without subscribing. */
    public T peek() {
        return value;
    }

    public void set(T next) {
        if (Objects.equals(value, next)) return;
        value = next;
        changed();
    }

    public void update(UnaryOperator<T> change) {
        set(change.apply(value));
    }

    @Override
    public String toString() {
        return "Signal(" + value + ")";
    }
}
