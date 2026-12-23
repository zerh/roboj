package roboj.ui;

/** Barra superior de una pantalla, con el botón de volver cuando hace falta. */
final class Header extends Row {
    private static final class Back extends Component {
        Back() {
            style("width: 40; height: 44; color: var(--primary)");
            onTap(() -> back());
            label(Words.say("Volver", "Back"));
        }

        @Override
        void paintContent(Canvas c) {
            float cx = w / 2 - 2, cy = h / 2;
            c.polyline(new float[] {cx + 5, cy - 9, cx - 4, cy, cx + 5, cy + 9}, 2.5f, style.color(Prop.COLOR, 0));
        }
    }

    private static final class HeaderTitle extends Text {
        HeaderTitle(String s) {
            super(s);
        }

        @Override
        String typeName() {
            return "HeaderTitle";
        }
    }

    Header(String title) {
        add(new Button(Icon.MENU, () -> layout().openDrawer()).addClass("header-menu").label(Words.say("Menú", "Menu")), new Back().visible(() -> ui != null && ui.depth() > 1), new HeaderTitle(title).style("margin: 0 8"));
    }

    /** El AppLayout que contiene esta pantalla, o nulo. */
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
