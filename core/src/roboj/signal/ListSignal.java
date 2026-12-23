package roboj.signal;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** Lista observable. {@link #get()} devuelve una copia inmutable del momento. */
public final class ListSignal<T> extends Reactive.Source implements Supplier<List<T>> {
    private List<T> items = Collections.emptyList();

    @Override
    public List<T> get() {
        read();
        return items;
    }

    public List<T> peek() {
        return items;
    }

    public int size() {
        return get().size();
    }

    public boolean isEmpty() {
        return get().isEmpty();
    }

    public Stream<T> stream() {
        return get().stream();
    }

    public void set(Collection<? extends T> next) {
        List<T> copy = Collections.unmodifiableList(new ArrayList<>(next));
        if (copy.equals(items)) return;
        items = copy;
        changed();
    }

    public void add(T item) {
        List<T> next = new ArrayList<>(items);
        next.add(item);
        set(next);
    }

    public void add(int index, T item) {
        List<T> next = new ArrayList<>(items);
        next.add(index, item);
        set(next);
    }

    public void remove(T item) {
        List<T> next = new ArrayList<>(items);
        if (next.remove(item)) set(next);
    }

    public void removeIf(Predicate<? super T> test) {
        List<T> next = new ArrayList<>(items);
        if (next.removeIf(test)) set(next);
    }

    /** Cambia un elemento por otro en la misma posición. */
    public void replace(T old, T replacement) {
        int i = items.indexOf(old);
        if (i < 0) return;
        List<T> next = new ArrayList<>(items);
        next.set(i, replacement);
        set(next);
    }

    public void clear() {
        set(Collections.emptyList());
    }
}
