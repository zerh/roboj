package roboj.signal;

import java.util.Objects;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/** Un valor observable. Leerlo dentro de {@code () -> ...} crea la dependencia. */
public final class Signal<T> extends Reactive.Source implements Supplier<T> {
    private T value;

    public Signal(T initial) {
        value = initial;
    }

    public static <T> Signal<T> signal(T initial) {
        return new Signal<>(initial);
    }

    public static <T> ListSignal<T> listSignal() {
        return new ListSignal<>();
    }

    public static <T> Computed<T> computed(Supplier<T> body) {
        return new Computed<>(body);
    }

    @Override
    public T get() {
        read();
        return value;
    }

    /** Lee sin suscribirse. */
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
