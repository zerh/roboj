package roboj.desktop;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import roboj.platform.Bitmap;
import roboj.ui.Canvas;
import roboj.ui.Font;
import roboj.ui.Path;

/** Desktop drawing on Java2D. */
final class AwtCanvas implements Canvas {
    private record State(AffineTransform transform, Shape clip, float alpha) {}

    private record ShadowKey(int w, int h, int radius, int blur, int color) {}

    private static final Map<ShadowKey, BufferedImage> SHADOWS = new LinkedHashMap<>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<ShadowKey, BufferedImage> e) {
            return size() > 40;
        }
    };

    private final Graphics2D g;
    private final Deque<State> stack = new ArrayDeque<>();
    private float alpha = 1;

    AwtCanvas(Graphics2D g) {
        this.g = g;
        hints(g);
    }

    static void hints(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    }

    @Override
    public void save() {
        stack.push(new State(g.getTransform(), g.getClip(), alpha));
    }

    @Override
    public void restore() {
        State s = stack.pop();
        g.setTransform(s.transform);
        g.setClip(s.clip);
        setAlpha(s.alpha);
    }

    private void setAlpha(float a) {
        if (a == alpha) return;
        alpha = a;
        g.setComposite(a >= 1 ? AlphaComposite.SrcOver : AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0, a)));
    }

    @Override
    public void translate(float x, float y) {
        g.translate(x, y);
    }

    @Override
    public void scale(float s) {
        g.scale(s, s);
    }

    @Override
    public void rotate(float degrees) {
        g.rotate(Math.toRadians(degrees));
    }

    @Override
    public void alpha(float a) {
        setAlpha(alpha * a);
    }

    private static Shape box(float x, float y, float w, float h, float r) {
        return r <= 0 ? new Rectangle2D.Float(x, y, w, h) : new RoundRectangle2D.Float(x, y, w, h, r * 2, r * 2);
    }

    @Override
    public void clipRoundRect(float x, float y, float w, float h, float r) {
        g.clip(box(x, y, w, h, r));
    }

    @Override
    public void fillRoundRect(float x, float y, float w, float h, float r, int color) {
        g.setColor(new Color(color, true));
        g.fill(r > 0 && w == h && r * 2 >= w ? new Ellipse2D.Float(x, y, w, h) : box(x, y, w, h, r));
    }

    @Override
    public void strokeRoundRect(float x, float y, float w, float h, float r, float width, int color) {
        g.setColor(new Color(color, true));
        g.setStroke(new BasicStroke(width));
        g.draw(box(x, y, w, h, r));
    }

    @Override
    public void line(float x1, float y1, float x2, float y2, float width, int color) {
        g.setColor(new Color(color, true));
        g.setStroke(new BasicStroke(width));
        g.draw(new Line2D.Float(x1, y1, x2, y2));
    }

    private static BasicStroke round(float width) {
        return new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    }

    @Override
    public void polyline(float[] p, float width, int color) {
        Path2D.Float path = new Path2D.Float();
        path.moveTo(p[0], p[1]);
        for (int i = 2; i + 1 < p.length; i += 2) path.lineTo(p[i], p[i + 1]);
        g.setColor(new Color(color, true));
        g.setStroke(round(width));
        g.draw(path);
    }

    @Override
    public void arc(float cx, float cy, float r, float start, float sweep, float width, int color) {
        g.setColor(new Color(color, true));
        g.setStroke(round(width));
        g.draw(new Arc2D.Float(cx - r, cy - r, r * 2, r * 2, -start, -sweep, Arc2D.OPEN));
    }

    @Override
    public void shadow(float x, float y, float w, float h, float r, float blur, int color) {
        int margin = (int) Math.ceil(blur) + 1;
        ShadowKey key = new ShadowKey(Math.round(w), Math.round(h), Math.round(r), Math.round(blur), color);
        BufferedImage img = SHADOWS.computeIfAbsent(key, k -> renderShadow(k, margin));
        g.drawImage(img, AffineTransform.getTranslateInstance(x - margin, y - margin), null);
    }

    private static BufferedImage renderShadow(ShadowKey k, int margin) {
        int w = Math.max(1, k.w + margin * 2), h = Math.max(1, k.h + margin * 2);
        BufferedImage mask = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D m = mask.createGraphics();
        hints(m);
        m.setColor(Color.BLACK);
        m.fill(box(margin, margin, k.w, k.h, k.radius));
        m.dispose();
        int[] px = mask.getRGB(0, 0, w, h, null, 0, w);
        float[] a = new float[w * h], tmp = new float[w * h];
        for (int i = 0; i < a.length; i++) a[i] = px[i] >>> 24;
        int radius = Math.max(1, Math.round(k.blur / 3f));
        for (int pass = 0; pass < 3 && k.blur > 0; pass++) {
            blur(a, tmp, w, h, radius, true);
            blur(tmp, a, w, h, radius, false);
        }
        float strength = (k.color >>> 24) / 255f;
        for (int i = 0; i < px.length; i++) px[i] = Math.round(a[i] * strength) << 24 | k.color & 0xFFFFFF;
        mask.setRGB(0, 0, w, h, px, 0, w);
        return mask;
    }

    private static void blur(float[] in, float[] out, int w, int h, int r, boolean horizontal) {
        int lines = horizontal ? h : w, length = horizontal ? w : h, step = horizontal ? 1 : w;
        for (int l = 0; l < lines; l++) {
            int base = horizontal ? l * w : l;
            float sum = 0;
            for (int i = 0; i < Math.min(r, length); i++) sum += in[base + i * step];
            for (int i = 0; i < length; i++) {
                if (i + r < length) sum += in[base + (i + r) * step];
                if (i - r - 1 >= 0) sum -= in[base + (i - r - 1) * step];
                out[base + i * step] = sum / (2 * r + 1);
            }
        }
    }

    @Override
    public void text(String text, float x, float y, Font font, int color) {
        if (text.isEmpty()) return;
        g.setColor(new Color(color, true));
        g.setFont(Fonts.awt(font));
        g.drawString(text, x, y);
    }

    @Override
    public void image(Bitmap bitmap, float x, float y, float w, float h) {
        BufferedImage img = ((AwtBitmap) bitmap).image();
        AffineTransform t = AffineTransform.getTranslateInstance(x, y);
        t.scale(w / img.getWidth(), h / img.getHeight());
        g.drawImage(img, t, null);
    }

    @Override
    public void path(Path path, float width, int color) {
        g.setColor(new Color(color, true));
        g.setStroke(round(width));
        g.draw(outline(path));
    }

    @Override
    public void fillPath(Path path, int color) {
        g.setColor(new Color(color, true));
        g.fill(outline(path));
    }

    private static Path2D outline(Path path) {
        Path2D.Float p = new Path2D.Float(Path2D.WIND_EVEN_ODD);
        path.replay(new Path.Sink() {
            @Override public void move(float x, float y) { p.moveTo(x, y); }
            @Override public void line(float x, float y) { p.lineTo(x, y); }
            @Override public void cubic(float a, float b, float c, float d, float x, float y) { p.curveTo(a, b, c, d, x, y); }
            @Override public void close() { p.closePath(); }
        });
        return p;
    }
}
