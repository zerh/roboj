package roboj.ui;

import roboj.platform.Words;

/** Loading indicator. */
public class Spinner extends Fluent<Spinner> {
    @Override
    void paintContent(Canvas c) {
        float r = Math.min(w, h) / 2 - 2, start = (float) (ui.now() * 0.4 % 360);
        c.arc(w / 2, h / 2, r, start, 270, 3, visual(Prop.COLOR, 0xFF000000));
        repaint();
    }

    @Override
    boolean movesAlone() {
        return true;
    }

    @Override
    String role() {
        return "text";
    }

    @Override
    String accessibleText() {
        return Words.say("Cargando", "Loading");
    }
}
