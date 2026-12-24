package roboj.ui;

import java.util.ArrayList;
import java.util.List;

/**
 * Puts things on top of another: a button over a list, a counter on an icon, a text on a photo.
 *
 * <pre>
 * new Stack(list)
 *     .over(new Button(Icon.PLUS, this::create).addClass("floating"), Place.BOTTOM_RIGHT)
 *     .grow()
 * </pre>
 *
 * The first one decides the size, and the rest go over it in order. {@code margin} separates them
 * from the edge, and a negative one takes them out of it.
 */
public class Stack extends Fluent<Stack> {
    private record Over(Component view, Place place) {}

    private final Component base;
    private final List<Over> overs = new ArrayList<>();

    public Stack(Component base) {
        this.base = base;
        addChild(0, base);
    }

    public Stack over(Component view, Place place) {
        overs.add(new Over(view, place));
        addChild(children.size(), view);
        return this;
    }

    @Override
    String typeName() {
        return "Stack";
    }

    private static float left(Component c) {
        return c.style.num(Prop.MARGIN_LEFT, 0);
    }

    private static float top(Component c) {
        return c.style.num(Prop.MARGIN_TOP, 0);
    }

    private static float marginW(Component c) {
        return left(c) + c.style.num(Prop.MARGIN_RIGHT, 0);
    }

    private static float marginH(Component c) {
        return top(c) + c.style.num(Prop.MARGIN_BOTTOM, 0);
    }

    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        super.measure(availW, fillW, availH, fillH);
        if (!base.present()) return;
        base.layout(Math.max(0, availW - marginW(base)), fillW, availH >= INF ? INF : Math.max(0, availH - marginH(base)), fillH);
        base.x = insetX() + left(base);
        base.y = insetY() + top(base);
        contentW = base.w + marginW(base);
        contentH = base.h + marginH(base);
    }

    @Override
    void arrange() {
        for (Over o : overs) {
            Component c = o.view;
            if (!c.present()) continue;
            float freeW = Math.max(0, innerW() - marginW(c)), freeH = Math.max(0, innerH() - marginH(c));
            boolean fill = o.place == Place.FILL;
            c.layout(freeW, fill, freeH, fill);
            c.x = insetX() + left(c) + (freeW - c.w) * o.place.across();
            c.y = insetY() + top(c) + (freeH - c.h) * o.place.down();
        }
    }
}
