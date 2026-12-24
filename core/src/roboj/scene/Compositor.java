package roboj.scene;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import roboj.platform.Texts;
import roboj.ui.Canvas;

/**
 * Shows frames with layers. It compares each frame with the previous one: what only moved is moved
 * by the GPU, and what changed inside is drawn again. Nobody has to say what changed.
 */
public final class Compositor {
    private final Layer root;
    private final Texts texts;
    private final float density;
    private final Holder top;
    private float width, height;
    private int drawn;

    /** {@code density} is how many pixels there are in a point. */
    public Compositor(Layer root, Texts texts, float density) {
        this.root = root;
        this.texts = texts;
        this.density = density;
        top = new Holder(root);
    }

    /** {@code frame} draws the whole window, of that size. */
    public void show(float width, float height, Consumer<Canvas> frame) {
        this.width = width;
        this.height = height;
        drawn = 0;
        Recorder recorder = new Recorder(texts);
        frame.accept(recorder);
        top.update(recorder.finish(), Box.of(0, 0, width, height));
    }

    /** How many pictures had to be drawn in the last frame. */
    public int drawn() {
        return drawn;
    }

    // ---- what is on screen ----

    /** What a layer is showing. */
    private abstract static class Shown {
        final Layer layer;

        Shown(Layer layer) {
            this.layer = layer;
        }
    }

    /** A layer with others inside. */
    private class Holder extends Shown {
        private List<Shown> inside = List.of();

        Holder(Layer layer) {
            super(layer);
        }

        /** {@code visible} is the part of this layer that can be seen, in its own coordinates. */
        final void update(List<Item> items, Box visible) {
            Leftovers left = new Leftovers(inside);
            List<Shown> next = new ArrayList<>(items.size());
            for (Item i : items) next.add(left.take(i));
            // The order in which the layers really are, to touch only what changes.
            List<Shown> order = new ArrayList<>(inside);
            for (Shown s : inside) {
                if (!left.has(s)) continue;
                layer.remove(s.layer);
                order.remove(s);
            }
            for (int i = 0; i < next.size(); i++) {
                Shown s = next.get(i);
                if (i < order.size() && order.get(i) == s) continue;
                order.remove(s);
                order.add(i, s);
                layer.insert(s.layer, i);
            }
            inside = next;
            for (int i = 0; i < next.size(); i++) {
                Item item = items.get(i);
                if (item instanceof Item.Drawn d) ((Still) next.get(i)).update(d.picture(), visible);
                else if (item instanceof Item.Moving m) ((Mover) next.get(i)).update(m, visible);
                else if (item instanceof Item.Clipped c) ((Porthole) next.get(i)).update(c, visible);
            }
        }
    }

    private final class Mover extends Holder {
        final Object owner;
        private Matrix matrix;
        private float alpha;

        Mover(Object owner) {
            super(root.create());
            this.owner = owner;
        }

        void update(Item.Moving m, Box visible) {
            Matrix at = m.matrix().snap(density);
            if (!at.equals(matrix) || m.alpha() != alpha) {
                matrix = at;
                alpha = m.alpha();
                layer.place(at, alpha);
            }
            Box seen = at.inside(visible);
            if (seen != null) update(m.items(), seen);
        }
    }

    private final class Porthole extends Holder {
        private Item.Clip clip;

        Porthole() {
            super(root.create());
        }

        void update(Item.Clipped c, Box visible) {
            if (!c.clip().equals(clip)) {
                clip = c.clip();
                Box b = clip.box();
                layer.clip(new Box(snap(b.left()), snap(b.top()), snap(b.right()), snap(b.bottom())), clip.radius());
            }
            update(c.items(), visible.and(clip.box()));
        }

        private float snap(float v) {
            return Math.round(v * density) / density;
        }
    }

    private final class Still extends Shown {
        /** Extra around what is seen, to have the next row ready before it arrives. */
        private static final float AHEAD = 160;

        private Picture picture;
        private Box area;

        Still() {
            super(root.create());
        }

        void update(Picture next, Box visible) {
            Box all = next.bounds(), seen = all.and(visible);
            boolean changed = picture == null || !picture.same(next);
            picture = next;
            if (!changed && area != null && area.contains(seen)) return;
            if (all.and(visible.grow(AHEAD, AHEAD)).empty()) {
                // Far away. It keeps its picture for a while, unless it is no longer true.
                if (area != null && (changed || all.and(visible.grow(width * 2, height * 2)).empty())) {
                    layer.clear();
                    area = null;
                }
                return;
            }
            Integer color = next.solid();
            if (color != null) {
                area = all;
                layer.solid(all, color);
                return;
            }
            // Something very tall is drawn in parts: memory is for what is seen and a bit more.
            boolean big = all.width() * all.height() > width * height * 1.25f;
            area = (big ? all.and(visible.grow(width / 2, height / 2)) : all).whole();
            layer.picture(area, next::replay);
            drawn++;
        }
    }

    /** The layers of the previous frame, waiting to be recognized in this one. */
    private final class Leftovers {
        private final Map<Object, Mover> movers = new IdentityHashMap<>();
        /** Two with the same owner: only one can be recognized. */
        private final List<Mover> repeated = new ArrayList<>();
        private final List<Porthole> portholes = new ArrayList<>();
        private final List<Still> stills = new ArrayList<>();

        Leftovers(List<Shown> previous) {
            for (Shown s : previous) {
                if (s instanceof Mover m) {
                    if (movers.putIfAbsent(m.owner, m) != null) repeated.add(m);
                }
                else if (s instanceof Porthole p) portholes.add(p);
                else if (s instanceof Still p) stills.add(p);
            }
        }

        boolean has(Shown s) {
            return s instanceof Mover m ? movers.get(m.owner) == m || repeated.contains(m) : portholes.contains(s) || stills.contains(s);
        }

        Shown take(Item item) {
            if (item instanceof Item.Moving m) {
                Mover found = movers.remove(m.owner());
                return found != null ? found : new Mover(m.owner());
            }
            if (item instanceof Item.Clipped c) {
                for (Porthole p : portholes) if (p.clip.equals(c.clip())) return used(portholes, p);
                return portholes.isEmpty() ? new Porthole() : used(portholes, portholes.get(0));
            }
            Picture picture = ((Item.Drawn) item).picture();
            for (Still s : stills) if (s.picture.same(picture)) return used(stills, s);
            return stills.isEmpty() ? new Still() : used(stills, stills.get(0));
        }

        private <T> T used(List<T> from, T one) {
            from.remove(one);
            return one;
        }
    }
}
