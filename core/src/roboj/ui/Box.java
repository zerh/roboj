package roboj.ui;

import java.util.ArrayList;
import java.util.List;

/** Flex box: places its children in a row or a column. Each subclass decides who can add them. */
abstract class Box<S extends Box<S>> extends Fluent<S> {
    private record Line(List<Component> items, float main, float cross) {}

    private final boolean row;

    Box(boolean row) {
        this.row = row;
    }

    final void put(Component... items) {
        for (Component c : items) addChild(children.size(), c);
    }

    final void clear() {
        for (Component c : new ArrayList<>(children)) removeChild(c);
    }

    private static float mainMargin(Component c, boolean row) {
        return row ? c.style.num(Prop.MARGIN_LEFT, 0) + c.style.num(Prop.MARGIN_RIGHT, 0)
                : c.style.num(Prop.MARGIN_TOP, 0) + c.style.num(Prop.MARGIN_BOTTOM, 0);
    }

    private String align(Component c) {
        return c.style.word(Prop.ALIGN_SELF, style.word(Prop.ALIGN_ITEMS, "stretch"));
    }

    private void measureChild(Component c, float main, boolean fillMain, float cross, boolean crossDefinite) {
        float available = cross >= INF ? INF : Math.max(0, cross - mainMargin(c, !row));
        boolean stretch = crossDefinite && align(c).equals("stretch");
        if (row) c.layout(main, fillMain, available, stretch);
        else c.layout(available, stretch, main, fillMain);
    }

    private float main(Component c) {
        return (row ? c.w : c.h) + mainMargin(c, row);
    }

    private float cross(Component c) {
        return (row ? c.h : c.w) + mainMargin(c, !row);
    }

    private List<Line> lines = List.of();

    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        float mainAvail = row ? availW : availH, crossAvail = row ? availH : availW;
        boolean mainFill = row ? fillW : fillH, crossFill = row ? fillH : fillW;
        float gap = style.num(Prop.GAP, 0);
        List<Component> items = new ArrayList<>();
        for (Component c : children) if (c.present()) items.add(c);

        if (row && style.word(Prop.FLEX_WRAP, "nowrap").equals("wrap")) {
            wrap(items, mainAvail, crossAvail, gap);
            return;
        }

        float used = gap * Math.max(0, items.size() - 1), grow = 0;
        for (Component c : items) {
            float g = c.style.num(Prop.FLEX_GROW, 0);
            if (g > 0 && mainAvail < INF && mainFill) {
                grow += g;
                used += mainMargin(c, row);
            } else {
                measureChild(c, mainAvail, false, crossAvail, crossFill);
                used += main(c);
            }
        }
        // If it does not fit in width, texts and containers shrink, since they can break into lines.
        if (row && used > mainAvail + 0.5f) {
            float over = used - mainAvail, shrinkable = 0;
            for (Component c : items) if (canShrink(c)) shrinkable += c.w;
            if (shrinkable > 0) {
                for (Component c : items) {
                    if (!canShrink(c)) continue;
                    float before = c.w;
                    measureChild(c, Math.max(0, c.w - over * c.w / shrinkable), false, crossAvail, crossFill);
                    used += c.w - before;
                }
            }
        }
        if (grow > 0) {
            float free = Math.max(0, mainAvail - used);
            for (Component c : items) {
                float g = c.style.num(Prop.FLEX_GROW, 0);
                if (g <= 0) continue;
                measureChild(c, free * g / grow, true, crossAvail, crossFill);
                used += main(c) - mainMargin(c, row);
            }
        }
        float crossMax = 0;
        for (Component c : items) crossMax = Math.max(crossMax, cross(c));
        // With the cross size known, stretch the ones that ask for it.
        if (!crossFill) {
            for (Component c : items) {
                if (align(c).equals("stretch") && cross(c) < crossMax - 0.01f) {
                    if (c.style.has(Prop.ASPECT_RATIO)) {
                        // Its other side changes too.
                        used -= main(c);
                        measureChild(c, mainAvail, false, crossMax, true);
                        used += main(c);
                        continue;
                    }
                    measureChild(c, row ? c.w : c.h, true, crossMax, true);
                }
            }
        }
        lines = List.of(new Line(items, used, crossMax));
        contentW = row ? used : crossMax;
        contentH = row ? crossMax : used;
    }

    private static boolean canShrink(Component c) {
        return (c instanceof Text || c instanceof Box || c instanceof Composite || c instanceof Stack) && c.style.num(Prop.FLEX_GROW, 0) == 0 && !c.style.has(Prop.WIDTH);
    }

    private void wrap(List<Component> items, float mainAvail, float crossAvail, float gap) {
        List<Line> out = new ArrayList<>();
        List<Component> current = new ArrayList<>();
        float main = 0, cross = 0;
        contentW = 0;
        contentH = 0;
        for (Component c : items) {
            measureChild(c, mainAvail, false, crossAvail, false);
            float next = current.isEmpty() ? main(c) : main + gap + main(c);
            if (!current.isEmpty() && next > mainAvail) {
                out.add(new Line(current, main, cross));
                contentW = Math.max(contentW, main);
                contentH += cross + gap;
                current = new ArrayList<>();
                next = main(c);
                cross = 0;
            }
            current.add(c);
            main = next;
            cross = Math.max(cross, cross(c));
        }
        out.add(new Line(current, main, cross));
        contentW = Math.max(contentW, main);
        contentH += cross;
        lines = out;
    }

    @Override
    void arrange() {
        float gap = style.num(Prop.GAP, 0), mainSize = row ? innerW() : innerH(), crossSize = row ? innerH() : innerW();
        float crossAt = 0;
        for (Line line : lines) {
            float free = Math.max(0, mainSize - line.main), at = 0, between = gap;
            int n = line.items.size();
            switch (style.word(Prop.JUSTIFY_CONTENT, "flex-start")) {
                case "center" -> at = free / 2;
                case "flex-end" -> at = free;
                case "space-between" -> between = n > 1 ? gap + free / (n - 1) : gap;
                case "space-around" -> {
                    at = free / (2 * n);
                    between = gap + free / n;
                }
                default -> {}
            }
            float lineCross = lines.size() == 1 ? crossSize : line.cross;
            for (Component c : line.items) {
                float spare = lineCross - cross(c);
                float shift = switch (align(c)) {
                    case "center" -> spare / 2;
                    case "flex-end" -> spare;
                    default -> 0;
                };
                float along = at + c.style.num(row ? Prop.MARGIN_LEFT : Prop.MARGIN_TOP, 0);
                float across = crossAt + shift + c.style.num(row ? Prop.MARGIN_TOP : Prop.MARGIN_LEFT, 0);
                c.x = insetX() + (row ? along : across);
                c.y = insetY() + (row ? across : along);
                at += main(c) + between;
            }
            crossAt += line.cross + gap;
        }
    }
}
