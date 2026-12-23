package roboj.ui;

/** Barra superior de una pantalla, con el botón de volver cuando hace falta. */
final class Header extends Row {
    private static final class Back extends Component {
        Back() {
            style("width: 40; height: 44; color: var(--primary)");
            onTap(() -> back());
            label("Volver");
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
        add(new Back().visible(() -> ui != null && ui.depth() > 1), new HeaderTitle(title).style("margin: 0 8"));
    }
}
