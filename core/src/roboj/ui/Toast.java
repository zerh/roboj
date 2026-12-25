package roboj.ui;

import java.util.List;
import roboj.anim.Curve;

/** The short message at the bottom, which can have a button. A new one replaces the previous. */
final class Toast {
    private final UI ui;
    private String message, button;
    private Runnable action;
    private float alpha;
    private Animation anim;
    private boolean held;

    Toast(UI ui) {
        this.ui = ui;
    }

    void show(String text, String button, Runnable action) {
        message = text;
        this.button = button;
        this.action = action;
        held = false;
        if (anim != null) anim.cancel();
        // Reading it and deciding takes longer than only reading it.
        double seconds = button == null ? 2.6 : 5;
        anim = ui.animate(seconds * 1000, 0, Curve.LINEAR, v -> alpha = (float) Math.min(1, Math.min(v * seconds * 5.4, (1 - v) * seconds * 3.8)), () -> message = null);
    }

    String message() {
        return message;
    }

    String button() {
        return message == null ? null : button;
    }

    private Font letter() {
        return new Font(15 * ui.textScale(), 400);
    }

    private Font bold() {
        return new Font(15 * ui.textScale(), 700);
    }

    private float line() {
        return 21 * ui.textScale();
    }

    private List<String> lines() {
        float side = button == null ? 0 : ui.textWidth(button, bold()) + 20;
        return Text.breakLines(ui.platform.texts(), message, letter(), ui.width - ui.insetLeft - ui.insetRight - 80 - side, 3);
    }

    /** x, y, width and height in the window. */
    float[] box() {
        float text = 0;
        List<String> lines = lines();
        for (String l : lines) text = Math.max(text, ui.textWidth(l, letter()));
        float w = text + 32 + (button == null ? 0 : ui.textWidth(button, bold()) + 20), h = lines.size() * line() + (button == null ? 20 : 26);
        return new float[] {ui.insetLeft + (ui.width - ui.insetLeft - ui.insetRight - w) / 2, ui.height - ui.insetBottom - h - 20, w, h};
    }

    /** The part that is tapped, a bit bigger than its letters. */
    float[] buttonBox() {
        float[] b = box();
        float w = ui.textWidth(button, bold()) + 32;
        return new float[] {b[0] + b[2] - w, b[1], w, b[3]};
    }

    private boolean over(float px, float py) {
        if (button() == null) return false;
        float[] b = buttonBox();
        return px >= b[0] && px < b[0] + b[2] && py >= b[1] && py < b[1] + b[3];
    }

    /** True if the touch was for the button, and nobody else should see it. */
    boolean pointer(UI.Pointer type, float px, float py) {
        if (type == UI.Pointer.DOWN) held = over(px, py);
        if (!held) return false;
        if (type == UI.Pointer.UP || type == UI.Pointer.CANCEL) {
            held = false;
            if (type == UI.Pointer.UP && over(px, py)) run();
        }
        return true;
    }

    void run() {
        Runnable chosen = action;
        if (anim != null) anim.cancel();
        message = null;
        ui.requestFrame();
        if (chosen != null) chosen.run();
    }

    void paint(Canvas c) {
        if (message == null) return;
        List<String> lines = lines();
        float[] b = box();
        float x = b[0], y = b[1], w = b[2], h = b[3];
        boolean dark = ui.theme.dark();
        c.save();
        c.alpha(alpha);
        c.translate(0, (1 - alpha) * 12);
        c.beginLayer(this);
        c.shadow(x, y + 3, w, h, 14, 14, 0x40000000);
        c.fillRoundRect(x, y, w, h, 14, dark ? 0xFFE5E7EB : 0xFF1F2937);
        float base = y + (h - lines.size() * line()) / 2 + line() * 0.76f;
        for (int i = 0; i < lines.size(); i++) c.text(lines.get(i), x + 16, base + i * line(), letter(), dark ? 0xFF111827 : 0xFFFFFFFF);
        if (button != null) c.text(button, x + w - 16 - ui.textWidth(button, bold()), y + h / 2 + bold().size() * 0.36f, bold(), dark ? 0xFF0059D1 : 0xFF82B4FF);
        c.endLayer();
        c.restore();
    }
}
