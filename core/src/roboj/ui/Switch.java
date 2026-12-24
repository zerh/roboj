package roboj.ui;

import java.util.function.Consumer;
import java.util.function.Supplier;

/** Sliding switch. */
public class Switch extends Toggle<Switch> {
    public Switch(String label) {
        super(label, false, null);
    }

    /** A label that changes with the signals it reads, such as the language. */
    public Switch(Supplier<String> label) {
        this("");
        text(label);
    }

    public Switch(String label, boolean on, Consumer<Boolean> onChange) {
        super(label, on, onChange);
    }

    @Override
    String typeName() {
        return "Switch";
    }

    @Override
    float boxWidth() {
        return 50;
    }

    @Override
    void paintContent(Canvas c) {
        float tw = 50, th = 30, bx = w - tw - (w - innerW() - insetX()), by = (h - th) / 2;
        int track = mixColor(ui.theme.color("--border"), ui.theme.color("--primary"), progress);
        c.fillRoundRect(bx, by, tw, th, th / 2, track);
        float cx = bx + 15 + 20 * progress;
        c.shadow(cx - 13, by + 3, 26, 26, 13, 5, 0x40000000);
        c.fillCircle(cx, by + 15, 13, 0xFFFFFFFF);
        if (!text.isEmpty()) paintLabel(c, insetX());
    }

    @Override
    String role() {
        return "switch";
    }
}
