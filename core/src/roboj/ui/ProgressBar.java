package roboj.ui;

import java.util.function.Supplier;
import roboj.anim.Curve;

/** Progress between 0 and 1. */
public class ProgressBar extends Fluent<ProgressBar> {
    private float shown;
    private Animation anim;

    public ProgressBar(Supplier<Double> value) {
        boolean[] first = {true};
        bind(() -> {
            float to = (float) Math.max(0, Math.min(1, value.get())), from = shown;
            if (anim != null) anim.cancel();
            if (first[0]) shown = to;
            else anim = ui.animate(250, 0, Curve.EASE_OUT, v -> shown = Transform.lerp(from, to, v), null);
            first[0] = false;
            repaint();
        });
    }

    @Override
    String typeName() {
        return "ProgressBar";
    }

    @Override
    void paintContent(Canvas c) {
        if (shown > 0) c.fillRoundRect(0, 0, Math.max(h, w * shown), h, h / 2, visual(Prop.COLOR, 0xFF000000));
    }

    @Override
    String role() {
        return "text";
    }

    @Override
    String accessibleText() {
        return Math.round(shown * 100) + "%";
    }
}
