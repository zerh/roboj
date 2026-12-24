package roboj.ui;

import java.util.function.Supplier;

/** Space to draw by hand: charts, gauges, animations. */
public class Drawing extends Fluent<Drawing> {
    private Painter painter;

    public Drawing(Painter painter) {
        this.painter = painter;
    }

    /** Redraws when the signals read by {@code painter} change. */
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
