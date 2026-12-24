package roboj.ui;

/** A {@link Box} that anyone can fill: what {@link Row} and {@link Column} have in common. */
abstract class Container<S extends Container<S>> extends Box<S> {
    Container(boolean row, Component... items) {
        super(row);
        put(items);
    }

    public S add(Component... items) {
        put(items);
        return self();
    }

    public S remove(Component item) {
        removeChild(item);
        return self();
    }

    public S removeAll() {
        clear();
        return self();
    }
}
