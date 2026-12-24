package roboj.android;

import android.graphics.BlurMaskFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import java.util.ArrayList;
import java.util.List;
import roboj.platform.Bitmap;
import roboj.ui.Canvas;
import roboj.ui.Font;

/** Drawing on Android's Canvas, which is Skia inside. */
final class AndroidCanvas implements Canvas {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint picture = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path path = new Path();
    private final List<Float> alphas = new ArrayList<>();
    private final Fonts fonts;
    private android.graphics.Canvas c;
    private float alpha = 1;

    AndroidCanvas(Fonts fonts) {
        this.fonts = fonts;
        stroke.setStyle(Paint.Style.STROKE);
    }

    void begin(android.graphics.Canvas canvas) {
        c = canvas;
        alpha = 1;
        alphas.clear();
    }

    private int color(int argb) {
        return Math.round((argb >>> 24) * alpha) << 24 | argb & 0xFFFFFF;
    }

    @Override public void save() { c.save(); alphas.add(alpha); }
    @Override public void restore() { c.restore(); alpha = alphas.remove(alphas.size() - 1); }
    @Override public void translate(float x, float y) { c.translate(x, y); }
    @Override public void scale(float s) { c.scale(s, s); }
    @Override public void rotate(float degrees) { c.rotate(degrees); }
    @Override public void alpha(float a) { alpha *= a; }

    @Override
    public void clipRoundRect(float x, float y, float w, float h, float r) {
        if (r <= 0) {
            c.clipRect(x, y, x + w, y + h);
            return;
        }
        rect.set(x, y, x + w, y + h);
        path.rewind();
        path.addRoundRect(rect, r, r, Path.Direction.CW);
        c.clipPath(path);
    }

    @Override
    public void fillRoundRect(float x, float y, float w, float h, float r, int argb) {
        fill.setColor(color(argb));
        rect.set(x, y, x + w, y + h);
        c.drawRoundRect(rect, r, r, fill);
    }

    private Paint line(float width, int argb, boolean round) {
        stroke.setColor(color(argb));
        stroke.setStrokeWidth(width);
        stroke.setStrokeCap(round ? Paint.Cap.ROUND : Paint.Cap.BUTT);
        stroke.setStrokeJoin(round ? Paint.Join.ROUND : Paint.Join.MITER);
        return stroke;
    }

    @Override
    public void strokeRoundRect(float x, float y, float w, float h, float r, float width, int argb) {
        rect.set(x, y, x + w, y + h);
        c.drawRoundRect(rect, r, r, line(width, argb, false));
    }

    @Override
    public void line(float x1, float y1, float x2, float y2, float width, int argb) {
        c.drawLine(x1, y1, x2, y2, line(width, argb, false));
    }

    @Override
    public void polyline(float[] p, float width, int argb) {
        path.rewind();
        path.moveTo(p[0], p[1]);
        for (int i = 2; i + 1 < p.length; i += 2) path.lineTo(p[i], p[i + 1]);
        c.drawPath(path, line(width, argb, true));
    }

    @Override
    public void arc(float cx, float cy, float r, float start, float sweep, float width, int argb) {
        rect.set(cx - r, cy - r, cx + r, cy + r);
        c.drawArc(rect, start, sweep, false, line(width, argb, true));
    }

    @Override
    public void shadow(float x, float y, float w, float h, float r, float blur, int argb) {
        fill.setColor(color(argb));
        if (blur > 0) fill.setMaskFilter(new BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL));
        rect.set(x, y, x + w, y + h);
        c.drawRoundRect(rect, r, r, fill);
        fill.setMaskFilter(null);
    }

    @Override
    public void text(String text, float x, float y, Font font, int argb) {
        Paint p = fonts.paint(font);
        p.setColor(color(argb));
        c.drawText(text, x, y, p);
    }

    @Override
    public void image(Bitmap bitmap, float x, float y, float w, float h) {
        picture.setAlpha(Math.round(255 * alpha));
        rect.set(x, y, x + w, y + h);
        c.drawBitmap(((AndroidBitmap) bitmap).image, null, rect, picture);
    }

    private Path outline(roboj.ui.Path shape) {
        path.rewind();
        shape.replay(new roboj.ui.Path.Sink() {
            @Override public void move(float x, float y) { path.moveTo(x, y); }
            @Override public void line(float x, float y) { path.lineTo(x, y); }
            @Override public void cubic(float a, float b, float d, float e, float x, float y) { path.cubicTo(a, b, d, e, x, y); }
            @Override public void close() { path.close(); }
        });
        return path;
    }

    @Override
    public void path(roboj.ui.Path shape, float width, int argb) {
        c.drawPath(outline(shape), line(width, argb, true));
    }

    @Override
    public void fillPath(roboj.ui.Path shape, int argb) {
        outline(shape).setFillType(Path.FillType.EVEN_ODD);
        fill.setColor(color(argb));
        c.drawPath(path, fill);
        path.setFillType(Path.FillType.WINDING);
    }
}
