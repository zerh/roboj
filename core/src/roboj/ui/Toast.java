package roboj.ui;

import java.util.List;
import roboj.anim.Curve;

/** The short message at the bottom. A new one replaces the previous. */
final class Toast {
    private final UI ui;
    private String message;
    private float alpha;
    private Animation anim;

    Toast(UI ui) {
        this.ui = ui;
    }

    void show(String text) {
        message = text;
        if (anim != null) anim.cancel();
        anim = ui.animate(2600, 0, Curve.LINEAR, v -> alpha = (float) Math.min(1, Math.min(v * 14, (1 - v) * 10)), () -> message = null);
    }

    void paint(Canvas c) {
        if (message == null) return;
        Font f = new Font(15, 400);
        List<String> lines = Text.breakLines(ui.platform.texts(), message, f, ui.width - 80, 3);
        float tw = 0;
        for (String l : lines) tw = Math.max(tw, ui.textWidth(l, f));
        float w = tw + 32, h = lines.size() * 21 + 20, x = (ui.width - w) / 2, y = ui.height - ui.insetBottom - h - 20;
        boolean dark = ui.theme.dark();
        c.save();
        c.alpha(alpha);
        c.translate(0, (1 - alpha) * 12);
        c.beginLayer(this);
        c.shadow(x, y + 3, w, h, 14, 14, 0x40000000);
        c.fillRoundRect(x, y, w, h, 14, dark ? 0xFFE5E7EB : 0xFF1F2937);
        for (int i = 0; i < lines.size(); i++) c.text(lines.get(i), x + 16, y + 26 + i * 21, f, dark ? 0xFF111827 : 0xFFFFFFFF);
        c.endLayer();
        c.restore();
    }
}
