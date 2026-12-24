package roboj.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import roboj.signal.Reactive;

/**
 * Long list: only the visible rows exist. {@code key} identifies each element, to keep its row
 * when the list changes.
 */
public class ListView<T> extends Scroller<ListView<T>> {
    private static final float OVERSCAN = 160;

    private record Mounted<T>(T item, Component view) {}

    private final Function<T, ?> key;
    private final Function<T, Component> rowFactory;
    private List<T> items = List.of();
    private final Map<Object, Mounted<T>> mounted = new HashMap<>();
    private final Map<Object, Float> heights = new HashMap<>();
    private float estimate = 56, rowWidth = -1;
    private boolean estimated, changed;

    public ListView(Supplier<List<T>> source, Function<T, ?> key, Function<T, Component> row) {
        this.key = key;
        this.rowFactory = row;
        grow();
        bind(() -> {
            items = List.copyOf(source.get());
            Set<Object> keys = new HashSet<>();
            for (T t : items) {
                if (!keys.add(key.apply(t))) throw new IllegalStateException("ListView: the key " + key.apply(t) + " is repeated");
            }
            heights.keySet().retainAll(keys);
            changed = !mounted.isEmpty();
            invalidate();
        });
    }

    @Override
    String typeName() {
        return "ListView";
    }

    /** Scrolls the list to an element. */
    public void scrollTo(int index) {
        stop();
        float at = 0;
        for (int i = 0; i < index && i < items.size(); i++) at += height(i) + gap();
        offset = Math.max(0, Math.min(maxOffset(), at));
        invalidate();
    }

    private float gap() {
        return style.num(Prop.GAP, 0);
    }

    private float height(int i) {
        return heights.getOrDefault(key.apply(items.get(i)), estimate);
    }

    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        contentHeight = total();
        contentW = availW;
        contentH = contentHeight;
    }

    private float total() {
        float sum = Math.max(0, items.size() - 1) * gap();
        for (int i = 0; i < items.size(); i++) sum += height(i);
        return sum;
    }

    @Override
    void arrange() {
        super.arrange();
        update();
        super.arrange();
    }

    @Override
    void scrolled() {
        update();
    }

    /** Mounts the visible rows, measures new ones and unmounts those far away. */
    private void update() {
        float width = innerW();
        if (width != rowWidth) {
            heights.clear();
            estimated = false;
            rowWidth = width;
        }
        // After a data change, each row slides from where it was and new ones fade in.
        boolean animate = changed;
        changed = false;
        Map<Object, Float> places = new HashMap<>();
        if (animate) mounted.forEach((k, m) -> places.put(k, m.view.y));
        List<Component> visible = new ArrayList<>();
        Set<Object> keep = new HashSet<>();
        float top = 0, from = offset - OVERSCAN, to = offset + innerH() + OVERSCAN;
        for (int i = 0; i < items.size(); i++) {
            T item = items.get(i);
            Object k = key.apply(item);
            float rowH = height(i);
            if (top + rowH >= from && top <= to) {
                Component view = view(k, item);
                view.applyStyle(false);
                view.layout(width, true, INF, false);
                view.settle();
                Float before = heights.put(k, view.h);
                // If a row above turned out a different size, compensate so nothing jumps.
                if (top + rowH < offset && before == null) shift(view.h - rowH);
                rowH = view.h;
                view.x = insetX();
                view.y = insetY() + top;
                if (animate) {
                    Float old = places.get(k);
                    if (old == null) view.fadeIn();
                    else if (Math.abs(old - view.y) > 0.5f) view.slideFrom(old - view.y);
                }
                visible.add(view);
                keep.add(k);
            } else if (top > to) {
                break;
            }
            top += rowH + gap();
        }
        for (Object k : new ArrayList<>(mounted.keySet())) {
            if (!keep.contains(k)) drop(k);
        }
        children.clear();
        children.addAll(visible);
        // The estimated height is fixed with the first real rows: if it changed later, the list would jump.
        if (!estimated && !visible.isEmpty()) {
            float sum = 0;
            for (Component c : visible) sum += c.h;
            estimate = sum / visible.size();
            estimated = true;
        }
        contentHeight = total();
    }

    private Component view(Object k, T item) {
        Mounted<T> m = mounted.get(k);
        if (m != null && m.item.equals(item)) return m.view;
        if (m != null) drop(k);
        Component view = Reactive.untracked(() -> rowFactory.apply(item));
        view.parent = this;
        view.mount(ui);
        mounted.put(k, new Mounted<>(item, view));
        return view;
    }

    private void drop(Object k) {
        Mounted<T> m = mounted.remove(k);
        children.remove(m.view);
        m.view.unmount();
        m.view.parent = null;
    }

    @Override
    void unmount() {
        super.unmount();
        for (Mounted<T> m : mounted.values()) m.view.parent = null;
        mounted.clear();
        children.clear();
    }
}
