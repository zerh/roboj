package roboj.ios;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.robovm.apple.coregraphics.CGBlendMode;
import org.robovm.apple.coregraphics.CGColor;
import org.robovm.apple.coregraphics.CGColorSpace;
import org.robovm.apple.coregraphics.CGContext;
import org.robovm.apple.coregraphics.CGLineCap;
import org.robovm.apple.coregraphics.CGLineJoin;
import org.robovm.apple.coregraphics.CGPath;
import org.robovm.apple.coregraphics.CGPoint;
import org.robovm.apple.coregraphics.CGRect;
import org.robovm.apple.coregraphics.CGSize;
import org.robovm.apple.foundation.NSString;
import org.robovm.apple.uikit.UIEdgeInsets;
import org.robovm.apple.uikit.UIGraphics;
import org.robovm.apple.uikit.UIImage;
import org.robovm.apple.uikit.UIImageResizingMode;
import roboj.platform.Bitmap;
import roboj.ui.Canvas;
import roboj.ui.Font;
import roboj.ui.Path;

/** Drawing on Core Graphics. */
final class IosCanvas implements Canvas {
    private final CGColorSpace rgb = CGColorSpace.createDeviceRGB();
    private final List<Float> alphas = new ArrayList<>();
    /** Shadows already blurred, by corner, blur and color. */
    private final Map<String, UIImage> shadows = new LinkedHashMap<String, UIImage>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, UIImage> e) {
            return size() > 40;
        }
    };
    private final Fonts fonts;
    private CGContext c;
    private float alpha = 1;

    IosCanvas(Fonts fonts) {
        this.fonts = fonts;
    }

    void begin(CGContext context) {
        c = context;
        alpha = 1;
        alphas.clear();
    }

    /** Straight to the context: a CGColor for each thing drawn is work for the garbage collector. */
    private void fill(int argb) {
        c.setRGBFillColor((argb >> 16 & 255) / 255.0, (argb >> 8 & 255) / 255.0, (argb & 255) / 255.0, (argb >>> 24) / 255.0);
    }

    @Override public void save() { c.saveGState(); alphas.add(alpha); }
    @Override public void restore() { c.restoreGState(); alpha = alphas.remove(alphas.size() - 1); }
    @Override public void translate(float x, float y) { c.translateCTM(x, y); }
    @Override public void scale(float s) { c.scaleCTM(s, s); }
    @Override public void rotate(float degrees) { c.rotateCTM(Math.toRadians(degrees)); }

    @Override
    public void alpha(float a) {
        alpha *= a;
        c.setAlpha(alpha);
    }

    private void box(float x, float y, float w, float h, float r) {
        double corner = Math.max(0, Math.min(r, Math.min(w, h) / 2 - 0.001));
        CGPath path = CGPath.createWithRoundedRect(new CGRect(x, y, Math.max(0, w), Math.max(0, h)), corner, corner, null);
        c.addPath(path);
        path.dispose();
    }

    @Override
    public void clipRoundRect(float x, float y, float w, float h, float r) {
        if (r <= 0) {
            c.clipToRect(new CGRect(x, y, w, h));
            return;
        }
        box(x, y, w, h, r);
        c.clip();
    }

    @Override
    public void fillRoundRect(float x, float y, float w, float h, float r, int argb) {
        fill(argb);
        if (r <= 0) {
            c.fillRect(new CGRect(x, y, Math.max(0, w), Math.max(0, h)));
            return;
        }
        box(x, y, w, h, r);
        c.fillPath();
    }

    private void line(float width, int argb, boolean round) {
        c.setRGBStrokeColor((argb >> 16 & 255) / 255.0, (argb >> 8 & 255) / 255.0, (argb & 255) / 255.0, (argb >>> 24) / 255.0);
        c.setLineWidth(width);
        c.setLineCap(round ? CGLineCap.Round : CGLineCap.Butt);
        c.setLineJoin(round ? CGLineJoin.Round : CGLineJoin.Miter);
    }

    @Override
    public void strokeRoundRect(float x, float y, float w, float h, float r, float width, int argb) {
        line(width, argb, false);
        box(x, y, w, h, r);
        c.strokePath();
    }

    @Override
    public void line(float x1, float y1, float x2, float y2, float width, int argb) {
        line(width, argb, false);
        c.moveToPoint(x1, y1);
        c.addLineToPoint(x2, y2);
        c.strokePath();
    }

    @Override
    public void polyline(float[] p, float width, int argb) {
        line(width, argb, true);
        c.moveToPoint(p[0], p[1]);
        for (int i = 2; i + 1 < p.length; i += 2) c.addLineToPoint(p[i], p[i + 1]);
        c.strokePath();
    }

    @Override
    public void arc(float cx, float cy, float r, float start, float sweep, float width, int argb) {
        line(width, argb, true);
        // In UIKit the Y axis goes down: 0 is clockwise on screen.
        c.addArc(cx, cy, r, Math.toRadians(start), Math.toRadians(start + sweep), sweep >= 0 ? 0 : 1);
        c.strokePath();
    }

    @Override
    public void shadow(float x, float y, float w, float h, float r, float blur, int argb) {
        double reach = Math.ceil(blur), corner = Math.ceil(Math.max(0, r)) + reach;
        // Blurring is the slowest thing there is to draw, and it takes longer the bigger the box.
        if (blur <= 0 || w < corner * 2 + 1 || h < corner * 2 + 1) {
            blurred(x, y, w, h, r, blur, argb);
            return;
        }
        String key = r + " " + blur + " " + argb;
        UIImage image = shadows.get(key);
        if (image == null) shadows.put(key, image = stretchable(r, blur, argb, reach, corner));
        // Without saying it, a UIImage is drawn opaque whatever the opacity of the context.
        image.draw(new CGRect(x - reach, y - reach, w + reach * 2, h + reach * 2), CGBlendMode.Normal, alpha);
    }

    /** The shadow of the smallest box with those corners. What is between them stretches. */
    private UIImage stretchable(float r, float blur, int argb, double reach, double corner) {
        double box = corner * 2 + 1, side = box + reach * 2, cap = reach + corner;
        CGContext before = c;
        UIGraphics.beginImageContext(new CGSize(side, side), false, 0);
        try {
            c = UIGraphics.getCurrentContext();
            blurred((float) reach, (float) reach, (float) box, (float) box, r, blur, argb);
            UIImage whole = UIGraphics.getImageFromCurrentImageContext();
            UIImage image = whole.newResizableImage(new UIEdgeInsets(cap, cap, cap, cap), UIImageResizingMode.Stretch);
            whole.dispose();
            return image;
        } finally {
            UIGraphics.endImageContext();
            c = before;
        }
    }

    private void blurred(float x, float y, float w, float h, float r, float blur, int argb) {
        c.saveGState();
        CGColor color = CGColor.create(rgb, new double[] {(argb >> 16 & 255) / 255.0, (argb >> 8 & 255) / 255.0, (argb & 255) / 255.0, (argb >>> 24) / 255.0});
        c.setShadow(new CGSize(0, 0), blur, color);
        color.dispose();
        fill(argb);
        box(x, y, w, h, r);
        c.fillPath();
        c.restoreGState();
    }

    @Override
    public void text(String text, float x, float y, Font font, int argb) {
        if (text.isEmpty()) return;
        NSString.draw(text, new CGPoint(x, y - fonts.ascender(font)), fonts.attributes(font, argb));
    }

    @Override
    public void image(Bitmap bitmap, float x, float y, float w, float h) {
        ((IosBitmap) bitmap).image.draw(new CGRect(x, y, w, h), CGBlendMode.Normal, alpha);
    }

    private void outline(Path path) {
        path.replay(new Path.Sink() {
            @Override public void move(float x, float y) { c.moveToPoint(x, y); }
            @Override public void line(float x, float y) { c.addLineToPoint(x, y); }
            @Override public void cubic(float a, float b, float d, float e, float x, float y) { c.addCurveToPoint(a, b, d, e, x, y); }
            @Override public void close() { c.closePath(); }
        });
    }

    @Override
    public void path(Path path, float width, int argb) {
        line(width, argb, true);
        outline(path);
        c.strokePath();
    }

    @Override
    public void fillPath(Path path, int argb) {
        fill(argb);
        outline(path);
        c.evenOddFillPath();
    }
}
