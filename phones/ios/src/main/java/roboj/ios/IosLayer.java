package roboj.ios;

import java.util.function.Consumer;
import org.robovm.apple.coreanimation.CALayer;
import org.robovm.apple.coregraphics.CGAffineTransform;
import org.robovm.apple.coregraphics.CGColor;
import org.robovm.apple.coregraphics.CGColorSpace;
import org.robovm.apple.coregraphics.CGContext;
import org.robovm.apple.coregraphics.CGImage;
import org.robovm.apple.coregraphics.CGPoint;
import org.robovm.apple.coregraphics.CGRect;
import org.robovm.apple.coregraphics.CGSize;
import org.robovm.apple.uikit.UIGraphics;
import org.robovm.apple.uikit.UIImage;
import org.robovm.objc.ObjCRuntime;
import org.robovm.objc.Selector;
import roboj.scene.Box;
import roboj.scene.Layer;
import roboj.scene.Matrix;
import roboj.ui.Canvas;

/** A Core Animation layer. Core Graphics draws its picture once, and the GPU moves it. */
final class IosLayer implements Layer {
    private static final Selector SET_CONTENTS = Selector.register("setContents:");
    private static final CGColorSpace RGB = CGColorSpace.createDeviceRGB();

    final CALayer layer = new CALayer();
    private final IosCanvas canvas;
    private final double density;

    IosLayer(IosCanvas canvas, double density) {
        this.canvas = canvas;
        this.density = density;
        // Coordinates start at the corner, as in RoboJ, and not at the center.
        layer.setAnchorPoint(new CGPoint(0, 0));
        layer.setContentsScale(density);
        // As on Android and on the desktop, each thing inside is faded by itself. It also saves a pass on the GPU.
        layer.setAllowsGroupOpacity(false);
    }

    @Override
    public Layer create() {
        return new IosLayer(canvas, density);
    }

    @Override
    public void insert(Layer child, int index) {
        layer.insertSublayerAt(((IosLayer) child).layer, index);
    }

    /** Its memory is freed now, without waiting for Java's garbage collector. */
    @Override
    public void remove(Layer child) {
        IosLayer c = (IosLayer) child;
        c.layer.removeFromSuperlayer();
        c.clear();
    }

    @Override
    public void place(Matrix m, float alpha) {
        layer.setAffineTransform(new CGAffineTransform(m.a(), m.b(), m.c(), m.d(), m.tx(), m.ty()));
        layer.setOpacity(alpha);
    }

    /** With its bounds starting at the same point as its position, what is inside keeps its coordinates. */
    private void frame(Box b, double originX, double originY) {
        layer.setBounds(new CGRect(originX, originY, b.width(), b.height()));
        layer.setPosition(new CGPoint(b.left(), b.top()));
    }

    @Override
    public void clip(Box b, float radius) {
        frame(b, b.left(), b.top());
        layer.setMasksToBounds(true);
        layer.setCornerRadius(radius);
    }

    @Override
    public void picture(Box b, Consumer<Canvas> content) {
        UIGraphics.beginImageContext(new CGSize(b.width(), b.height()), false, density);
        UIImage image;
        try {
            CGContext c = UIGraphics.getCurrentContext();
            c.translateCTM(-b.left(), -b.top());
            canvas.begin(c);
            content.accept(canvas);
            image = UIGraphics.getImageFromCurrentImageContext();
        } finally {
            UIGraphics.endImageContext();
        }
        frame(b, 0, 0);
        layer.setBackgroundColor(null);
        CGImage pixels = image.getCGImage();
        // It is not an NSObject for MobiVM, although it is for iOS.
        contents(pixels.getHandle());
        pixels.dispose();
        image.dispose();
    }

    @Override
    public void solid(Box b, int argb) {
        contents(0);
        frame(b, 0, 0);
        CGColor color = CGColor.create(RGB, new double[] {(argb >> 16 & 255) / 255.0, (argb >> 8 & 255) / 255.0, (argb & 255) / 255.0, (argb >>> 24) / 255.0});
        layer.setBackgroundColor(color);
        // The layer has its own reference.
        color.dispose();
    }

    @Override
    public void clear() {
        contents(0);
        layer.setBackgroundColor(null);
    }

    private void contents(long image) {
        ObjCRuntime.void_objc_msgSend_ptr(layer.getHandle(), SET_CONTENTS.getHandle(), image);
    }
}
