package roboj.ios;

import java.nio.charset.StandardCharsets;
import java.util.List;
import org.robovm.apple.coreanimation.CADisplayLink;
import org.robovm.apple.coregraphics.CGPoint;
import org.robovm.apple.coregraphics.CGRect;
import org.robovm.apple.foundation.NSArray;
import org.robovm.apple.foundation.NSMutableArray;
import org.robovm.apple.foundation.NSObject;
import org.robovm.apple.foundation.NSRunLoop;
import org.robovm.apple.foundation.NSRunLoopMode;
import org.robovm.apple.foundation.NSSet;
import org.robovm.apple.uikit.UIAccessibilityElement;
import org.robovm.apple.uikit.UIAccessibilityTraits;
import org.robovm.apple.uikit.UIEdgeInsets;
import org.robovm.apple.uikit.UIEvent;
import org.robovm.apple.uikit.UIGraphics;
import org.robovm.apple.uikit.UIKeyboardAnimation;
import org.robovm.apple.uikit.UITouch;
import org.robovm.apple.uikit.UITraitCollection;
import org.robovm.apple.uikit.UIUserInterfaceStyle;
import org.robovm.apple.uikit.UIView;
import org.robovm.apple.uikit.UIViewController;
import org.robovm.apple.uikit.UIWindow;
import org.robovm.objc.Selector;
import org.robovm.objc.annotation.Method;
import org.robovm.objc.block.VoidBlock1;
import roboj.ui.App;
import roboj.ui.UI;

/** The app's surface on iOS: drawing, touch and VoiceOver. The services are in {@link IosPlatform}. */
// Without @CustomClass on purpose: with it, MobiVM 3.0.2 intercepts initWithFrame: and UIKit never
// finishes creating a view that was made from Java.
public class RobojView extends UIView {
    final UIViewController controller;
    private final IosCanvas canvas;
    private final CADisplayLink link;
    private UI ui;
    private UITouch finger;
    private double keyboard;

    public RobojView(App app, UIViewController controller) {
        this.controller = controller;
        Fonts fonts = new Fonts();
        canvas = new IosCanvas(fonts);
        link = new CADisplayLink(this, Selector.register("nextFrame:"));
        link.addToRunLoop(NSRunLoop.getMain(), NSRunLoopMode.Common);
        UIWindow.Notifications.observeKeyboardWillShow(new VoidBlock1<UIKeyboardAnimation>() {
            @Override
            public void invoke(UIKeyboardAnimation a) {
                keyboard = a.getEndFrame().getHeight();
                resize();
            }
        });
        UIWindow.Notifications.observeKeyboardWillHide(new VoidBlock1<UIKeyboardAnimation>() {
            @Override
            public void invoke(UIKeyboardAnimation a) {
                keyboard = 0;
                resize();
            }
        });

        IosPlatform platform = new IosPlatform(this, fonts, new NativeEditor(this, fonts));
        byte[] css = platform.resources().read("styles.css");
        ui = new UI(platform, css == null ? "" : new String(css, StandardCharsets.UTF_8), isDark());
        ui.start(app);
    }

    void requestFrame() {
        link.setPaused(false);
    }

    /** The screen is about to refresh and someone asked for a frame. */
    @Method(selector = "nextFrame:")
    private void nextFrame(CADisplayLink l) {
        link.setPaused(true);
        setNeedsDisplay();
    }

    private boolean isDark() {
        // Until the view is in a window it has no traits of its own.
        UITraitCollection traits = getTraitCollection();
        if (traits == null) traits = UITraitCollection.getCurrentTraitCollection();
        return traits != null && traits.getUserInterfaceStyle() == UIUserInterfaceStyle.Dark;
    }

    @Override
    public void didMoveToWindow() {
        super.didMoveToWindow();
        if (ui != null) ui.dark(isDark());
    }

    @Override
    public void traitCollectionDidChange(UITraitCollection previous) {
        super.traitCollectionDidChange(previous);
        if (ui != null) ui.dark(isDark());
    }

    @Override
    public void layoutSubviews() {
        super.layoutSubviews();
        resize();
    }

    @Override
    public void safeAreaInsetsDidChange() {
        super.safeAreaInsetsDidChange();
        resize();
    }

    private void resize() {
        if (ui == null) return;
        CGRect b = getBounds();
        UIEdgeInsets safe = getSafeAreaInsets();
        if (b.getWidth() > 0) ui.resize((float) b.getWidth(), (float) b.getHeight(), (float) safe.getTop(), (float) Math.max(safe.getBottom(), keyboard));
    }

    // ---- drawing ----

    private static double clock() {
        return System.nanoTime() / 1e6;
    }

    @Override
    public void draw(CGRect rect) {
        if (ui == null) return;
        canvas.begin(UIGraphics.getCurrentContext());
        ui.frame(canvas, clock());
    }

    // ---- touch ----

    private void pointer(UI.Pointer type) {
        CGPoint p = finger.getLocationInView(this);
        ui.pointer(type, (float) p.getX(), (float) p.getY(), clock(), false);
    }

    @Override
    public void touchesBegan(NSSet<UITouch> touches, UIEvent event) {
        if (finger != null) return;
        finger = touches.any();
        pointer(UI.Pointer.DOWN);
    }

    @Override
    public void touchesMoved(NSSet<UITouch> touches, UIEvent event) {
        if (finger != null && touches.contains(finger)) pointer(UI.Pointer.MOVE);
    }

    @Override
    public void touchesEnded(NSSet<UITouch> touches, UIEvent event) {
        end(touches, UI.Pointer.UP);
    }

    @Override
    public void touchesCancelled(NSSet<UITouch> touches, UIEvent event) {
        end(touches, UI.Pointer.CANCEL);
    }

    private void end(NSSet<UITouch> touches, UI.Pointer type) {
        if (finger == null || !touches.contains(finger)) return;
        pointer(type);
        finger = null;
    }

    // ---- VoiceOver ----

    /** VoiceOver asks what is on screen. When an element is activated, iOS simulates a tap on its center. */
    @Method(selector = "accessibilityElements")
    public NSArray<NSObject> accessibilityElements() {
        List<UI.Accessible> items = ui.accessibleElements();
        NSMutableArray<NSObject> out = new NSMutableArray<>();
        for (UI.Accessible item : items) {
            UIAccessibilityElement e = new UIAccessibilityElement();
            e.setValueForKey(this, "accessibilityContainer");
            e.setAccessibilityElement(true);
            e.setAccessibilityLabel(item.text);
            e.setAccessibilityFrameInContainerSpace(new CGRect(item.x, item.y, item.w, item.h));
            boolean text = item.role.equals("text"), image = item.role.equals("image");
            e.setAccessibilityTraits(text ? UIAccessibilityTraits.StaticText : image ? UIAccessibilityTraits.Image : UIAccessibilityTraits.Button);
            out.add(e);
        }
        return out;
    }
}
