package roboj.ui;

import java.util.function.Consumer;
import roboj.signal.Signal;

/** Casilla de verificación. */
public class Checkbox extends Toggle {
    public Checkbox(String label) {
        super(label, false, null);
    }

    public Checkbox(String label, boolean checked, Consumer<Boolean> onChange) {
        super(label, checked, onChange);
    }

    public Checkbox bind(Signal<Boolean> value) {
        link(value);
        return this;
    }

    @Override
    String typeName() {
        return "Checkbox";
    }

    @Override
    float boxWidth() {
        return 24;
    }

    @Override
    void paintContent(Canvas c) {
        float s = 22, bx = insetX() + 1, by = (h - s) / 2;
        int accent = ui.theme.color("--primary"), idle = ui.theme.color("--muted");
        c.strokeRoundRect(bx + 1, by + 1, s - 2, s - 2, 6, 2, mixColor(idle, accent, progress));
        if (progress > 0) {
            c.save();
            c.alpha(progress);
            c.fillRoundRect(bx, by, s, s, 7, accent);
            c.polyline(new float[] {bx + 6, by + 11.5f, bx + 9.8f, by + 15.2f, bx + 16.2f, by + 7.6f}, 2.4f, ui.theme.color("--on-primary"));
            c.restore();
        }
        if (!text.isEmpty()) paintLabel(c, insetX() + 34);
    }

    @Override
    String role() {
        return "checkbox";
    }
}
