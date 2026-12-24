package roboj.ui;

import java.util.function.Supplier;

/** Top bar of a screen, with the back button when needed. */
final class Header extends Box<Header> {
    private static final class Back extends Fluent<Back> {
        Back() {
            style("width: 40; height: 44; color: var(--primary)");
            onTap(() -> back());
            label(() -> Language.own("Volver", "Back"));
        }

        @Override
        void paintContent(Canvas c) {
            float cx = w / 2 - 2, cy = h / 2;
            c.polyline(new float[] {cx + 5, cy - 9, cx - 4, cy, cx + 5, cy + 9}, 2.5f, style.color(Prop.COLOR, 0));
        }
    }

    private static final class HeaderTitle extends Text {
        HeaderTitle(Supplier<String> s) {
            super(s);
        }

        @Override
        String typeName() {
            return "HeaderTitle";
        }
    }

    Header(Supplier<String> title) {
        super(true);
        put(
                new Button(Icon.MENU, () -> layout().openDrawer()).addClass("header-menu").label(() -> Language.own("Menú", "Menu")),
                new Back().visible(() -> ui != null && ui.depth() > 1),
                new HeaderTitle(title).maxLines(1).style("margin: 0 8").grow());
    }

    @Override
    String typeName() {
        return "Header";
    }

    void actions(Component... items) {
        while (children.size() > 3) removeChild(children.get(3));
        for (Component c : items) {
            if (c instanceof Button) c.addClass("header-action");
            put(c);
        }
    }

    /** The AppLayout that contains this screen, or null. */
    private AppLayout layout() {
        for (Component c = parent; c != null; c = c.parent) if (c instanceof AppLayout a) return a;
        return null;
    }

    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        AppLayout a = layout();
        children.get(0).appear(a != null && a.needsMenuButton());
        super.measure(availW, fillW, availH, fillH);
    }
}
