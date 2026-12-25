package roboj.desktop;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.geom.Area;
import java.awt.geom.RoundRectangle2D;

/** The body of the simulated phone: a metal edge with its buttons around a black glass. It is of no real model. */
enum Skin {
    BLACK("Black", 0x5B616B, 0x1E2126, 0x3A3F47),
    SILVER("Silver", 0xF4F5F7, 0xA9AFB8, 0xD5D9DE),
    BLUE("Blue", 0x9DB8DA, 0x47658F, 0x6F8EB8);

    /** What there is around the screen, metal included. */
    static final int EDGE = 12;
    private static final float METAL = 3.5f, BUTTON = 3;

    private final String label;
    private final Color light, shade, button;

    Skin(String label, int light, int shade, int button) {
        this.label = label;
        this.light = new Color(light);
        this.shade = new Color(shade);
        this.button = new Color(button);
    }

    /** Around a screen of that size, whose corner is at the origin. */
    void paint(Graphics2D g, AwtCanvas c, float w, float h, float corner, boolean landscape) {
        float x = -EDGE, y = -EDGE, bw = w + EDGE * 2, bh = h + EDGE * 2, round = corner + EDGE;
        c.shadow(x, y + 8, bw, bh, round, 18, 0x55000000);
        // Volume on one side and power on the other. Turned to the left, they end up below and above.
        float long1 = (landscape ? bw : bh), a = long1 * 0.2f, size = Math.min(58, long1 * 0.075f);
        if (landscape) {
            button(g, x + a, y + bh, size, BUTTON);
            button(g, x + a + size + 12, y + bh, size, BUTTON);
            button(g, x + a + 10, y - BUTTON, size * 1.4f, BUTTON);
        } else {
            button(g, x - BUTTON, y + a, BUTTON, size);
            button(g, x - BUTTON, y + a + size + 12, BUTTON, size);
            button(g, x + bw, y + a + 10, BUTTON, size * 1.4f);
        }
        g.setPaint(new GradientPaint(x, y, light, x + bw, y + bh, shade));
        g.fill(new RoundRectangle2D.Float(x, y, bw, bh, round * 2, round * 2));
        // The line of light where the metal meets the glass.
        c.strokeRoundRect(x + 0.5f, y + 0.5f, bw - 1, bh - 1, round, 1, 0x50FFFFFF);
    }

    /** The black border of the glass. It goes after the app, to round its corners. */
    static void glass(Graphics2D g, float w, float h, float corner) {
        float out = EDGE - METAL, round = (corner + out) * 2;
        Area glass = new Area(new RoundRectangle2D.Float(-out, -out, w + out * 2, h + out * 2, round, round));
        glass.subtract(new Area(new RoundRectangle2D.Float(0, 0, w, h, corner * 2, corner * 2)));
        g.setPaint(new Color(0x07080A));
        g.fill(glass);
    }

    private void button(Graphics2D g, float x, float y, float w, float h) {
        g.setPaint(button);
        g.fill(new RoundRectangle2D.Float(x, y, w, h, 2, 2));
    }

    @Override
    public String toString() {
        return label;
    }
}
