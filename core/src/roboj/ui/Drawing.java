package roboj.ui;

import java.util.function.Supplier;

/** Espacio para dibujar a mano: gráficos, medidores, animaciones. */
public class Drawing extends Component {
    private Painter painter;

    public Drawing(Painter painter) {
        this.painter = painter;
    }

    /** Vuelve a dibujar cuando cambian los signals que lee {@code painter}. */
    public Drawing(Supplier<Painter> painter) {
        bind(() -> {
            this.painter = painter.get();
            repaint();
        });
    }

    @Override
    void paintContent(Canvas c) {
        if (painter == null) return;
        c.save();
        c.translate(insetX(), insetY());
        painter.paint(c, innerW(), innerH());
        c.restore();
    }

    @Override
    String role() {
        return accessibleText().isEmpty() ? null : "image";
    }
}
