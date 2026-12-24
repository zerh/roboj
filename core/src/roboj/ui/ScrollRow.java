package roboj.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * A row that scrolls sideways: categories, photos of a product, cards. It accepts {@code gap},
 * {@code padding} and {@code align-items}, like a {@link Row}.
 *
 * <pre>new ScrollRow(photos).snap()</pre>
 */
public class ScrollRow extends Scroller<ScrollRow> {
    private boolean snap;

    public ScrollRow(Component... items) {
        put(List.of(items));
    }

    /** Its contents change with the signals they read. */
    public ScrollRow(Supplier<List<Component>> items) {
        bind(() -> {
            List<Component> next = items.get();
            for (Component c : new ArrayList<>(children)) removeChild(c);
            put(next);
        });
    }

    private void put(List<Component> items) {
        for (Component c : items) addChild(children.size(), c);
    }

    /** Always stops with one of them at the beginning, like the pages of a gallery. */
    public ScrollRow snap() {
        snap = true;
        return this;
    }

    @Override
    boolean sideways() {
        return true;
    }

    @Override
    String typeName() {
        return "ScrollRow";
    }

    private static float marginW(Component c) {
        return c.style.num(Prop.MARGIN_LEFT, 0) + c.style.num(Prop.MARGIN_RIGHT, 0);
    }

    private static float marginH(Component c) {
        return c.style.num(Prop.MARGIN_TOP, 0) + c.style.num(Prop.MARGIN_BOTTOM, 0);
    }

    private String align(Component c) {
        return c.style.word(Prop.ALIGN_SELF, style.word(Prop.ALIGN_ITEMS, "stretch"));
    }

    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        float at = 0, tallest = fillH ? availH : 0, gap = style.num(Prop.GAP, 0);
        for (Component c : children) {
            if (!c.present()) continue;
            // A percentage is of what is seen, not of everything there is.
            c.layout(Math.max(0, availW - marginW(c)), false, availH >= INF ? INF : Math.max(0, availH - marginH(c)), fillH && align(c).equals("stretch"));
            tallest = Math.max(tallest, c.h + marginH(c));
        }
        boolean first = true;
        for (Component c : children) {
            if (!c.present()) continue;
            if (align(c).equals("stretch") && c.h + marginH(c) < tallest - 0.01f) {
                if (c.style.has(Prop.ASPECT_RATIO)) c.layout(Math.max(0, availW - marginW(c)), false, tallest - marginH(c), true);
                else c.layout(c.w, true, tallest - marginH(c), true);
            }
            if (!first) at += gap;
            first = false;
            float spare = tallest - c.h - marginH(c);
            c.x = insetX() + at + c.style.num(Prop.MARGIN_LEFT, 0);
            c.y = insetY() + c.style.num(Prop.MARGIN_TOP, 0) + switch (align(c)) {
                case "center" -> spare / 2;
                case "flex-end" -> spare;
                default -> 0;
            };
            at += c.w + marginW(c);
        }
        length = at;
        contentW = Math.min(availW, at);
        contentH = tallest;
    }

    @Override
    float rest(float at) {
        if (!snap) return at;
        float best = 0, distance = Float.MAX_VALUE;
        for (Component c : children) {
            if (!c.present()) continue;
            float start = Math.min(maxOffset(), c.x - insetX() - c.style.num(Prop.MARGIN_LEFT, 0)), d = Math.abs(start - at);
            if (d >= distance) continue;
            distance = d;
            best = start;
        }
        return best;
    }
}
