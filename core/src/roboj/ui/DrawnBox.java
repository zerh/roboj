package roboj.ui;

import java.util.function.Supplier;
import roboj.platform.Services;
import roboj.plugin.NativeBox;

/** What the simulator shows where a phone has one of its views: an icon and a text, or whatever {@link #paint} draws. */
public class DrawnBox implements NativeBox {
    private static final int BACK = 0xFF1F2937, INK = 0xFFE5E7EB;
    private static final float ICON = 36;
    private static final Font LETTER = new Font(14, 400);

    private final Icon icon;
    private final Supplier<String> text;
    private final Runnable tap;

    /** {@code tap} can be null. */
    public DrawnBox(Icon icon, Supplier<String> text, Runnable tap) {
        this.icon = icon;
        this.text = text;
        this.tap = tap;
    }

    @Override
    public void paint(Canvas c, float w, float h) {
        c.fillRect(0, 0, w, h, BACK);
        IconView.draw(c, icon, (w - ICON) / 2, h / 2 - ICON, ICON, INK);
        String said = text.get();
        float room = w - 24;
        while (said.length() > 1 && width(said) > room) said = said.substring(0, said.length() - 2) + "…";
        c.text(said, (w - width(said)) / 2, h / 2 + 24, LETTER, INK);
    }

    private static float width(String text) {
        return Services.platform().texts().width(text, LETTER);
    }

    @Override
    public void tapped() {
        if (tap != null) tap.run();
    }

    @Override public boolean embedded() { return false; }
    @Override public void place(float x, float y, float w, float h, float left, float top, float right, float bottom) {}
    @Override public void hide() {}
    @Override public void close() {}
}
