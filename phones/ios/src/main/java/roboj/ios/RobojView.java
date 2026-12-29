package roboj.ios;

import java.nio.charset.StandardCharsets;
import java.util.List;
import org.robovm.apple.coreanimation.CADisplayLink;
import org.robovm.apple.coreanimation.CAFrameRateRange;
import org.robovm.apple.coreanimation.CATransaction;
import org.robovm.apple.coregraphics.CGPoint;
import org.robovm.apple.coregraphics.CGRect;
import org.robovm.apple.foundation.NSArray;
import org.robovm.apple.foundation.NSMutableArray;
import org.robovm.apple.foundation.NSObject;
import org.robovm.apple.foundation.NSRunLoop;
import org.robovm.apple.foundation.NSRunLoopMode;
import org.robovm.apple.foundation.NSSet;
import org.robovm.apple.uikit.UIApplication;
import org.robovm.apple.uikit.UIAccessibilityCustomAction;
import org.robovm.apple.uikit.UIAccessibilityElement;
import org.robovm.apple.uikit.UIAccessibilityTraits;
import org.robovm.apple.uikit.UIEdgeInsets;
import org.robovm.apple.uikit.UIEvent;
import org.robovm.apple.uikit.UIKeyboardAnimation;
import org.robovm.apple.uikit.UIScreen;
import org.robovm.apple.uikit.UITouch;
import org.robovm.apple.uikit.UITraitCollection;
import org.robovm.apple.uikit.UIUserInterfaceStyle;
import org.robovm.apple.uikit.UIView;
import org.robovm.apple.uikit.UIViewController;
import org.robovm.apple.uikit.UIWindow;
import org.robovm.objc.Selector;
import org.robovm.objc.annotation.Method;
import org.robovm.objc.block.VoidBlock1;
import roboj.scene.Compositor;
import roboj.plugin.NativeBox;
import roboj.ui.App;
import roboj.ui.AppState;
import roboj.ui.UI;

/** The app's surface on iOS: drawing, touch and VoiceOver. The services are in {@link IosPlatform}. */
// Without @CustomClass on purpose: with it, MobiVM 3.0.2 intercepts initWithFrame: and UIKit never
// finishes creating a view that was made from Java.
public class RobojView extends UIView {
    final UIViewController controller;
    private final Compositor compositor;
    private final CADisplayLink clock;
    private boolean frameRequested;
    private UIUserInterfaceStyle appearance = UIUserInterfaceStyle.Unspecified;
    private UI ui;
    private final UITouch[] fingers = new UITouch[2];
    private double keyboard;

    public RobojView(App app, UIViewController controller) {
        this.controller = controller;
        setMultipleTouchEnabled(true);
        Fonts fonts = new Fonts();
        double density = UIScreen.getMainScreen().getScale();
        IosLayer root = new IosLayer(new IosCanvas(fonts), density);
        // At the back, because the text field being edited is a view of the system on top.
        getLayer().insertSublayerAt(root.layer, 0);
        compositor = new Compositor(root, fonts::width, (float) density);
        clock = new CADisplayLink(link -> frame());
        fast(clock);
        // Separately: with MobiVM 3.0.2 it never fires in the common mode, which groups these two.
        clock.addToRunLoop(NSRunLoop.getMain(), NSRunLoopMode.Default);
        clock.addToRunLoop(NSRunLoop.getMain(), "UITrackingRunLoopMode");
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
        ui.textScale(textScale());
        AppPlugins.install(new IosHost() {
            @Override public UIViewController controller() { return controller; }
            @Override public NativeBox embed(UIView view) { return new IosBox(RobojView.this, view, null); }
            @Override public NativeBox embed(UIViewController inside) { return new IosBox(RobojView.this, inside.getView(), inside); }
        });
        ui.start(app);
    }

    /** An iPhone of 120 Hz gives 60 to who does not ask for more. The clock only runs while something moves. */
    private static void fast(CADisplayLink clock) {
        long most = UIScreen.getMainScreen().getMaximumFramesPerSecond();
        // From iOS 15.
        if (most <= 60 || !clock.respondsToSelector(Selector.register("setPreferredFrameRateRange:"))) return;
        clock.setPreferredFrameRateRange(new CAFrameRateRange(80, most, most));
    }

    void link(String text) {
        if (ui == null) return;
        ui.link(text);
        requestFrame();
    }

    /** What changed is drawn now, because behind another app the clock does not run, and iOS takes a picture of it. */
    void appState(AppState state) {
        if (ui == null) return;
        ui.appState(state);
        frame();
    }

    /** Another frame the next time the screen refreshes. */
    void requestFrame() {
        frameRequested = true;
        clock.setPaused(false);
    }

    /** The screen is about to refresh. If nobody asked for anything, it does not call again. */
    private void frame() {
        if (!frameRequested || ui == null) {
            clock.setPaused(true);
            return;
        }
        frameRequested = false;
        CGRect b = getBounds();
        if (b.getWidth() <= 0) return;
        // Without this, iOS would animate each change by itself.
        CATransaction.begin();
        CATransaction.setDisablesActions(true);
        compositor.show((float) b.getWidth(), (float) b.getHeight(), c -> ui.frame(c, now()));
        CATransaction.commit();
    }

    private boolean isDark() {
        // Until the view is in a window it has no traits of its own.
        UITraitCollection traits = getTraitCollection();
        if (traits == null) traits = UITraitCollection.getCurrentTraitCollection();
        return traits != null && traits.getUserInterfaceStyle() == UIUserInterfaceStyle.Dark;
    }

    /** What Apple's own apps multiply their letters by, for each step of the setting. */
    private float textScale() {
        String size = UIApplication.getSharedApplication().getPreferredContentSizeCategory();
        if (size == null) return 1;
        // They look like UICTContentSizeCategoryXL and UICTContentSizeCategoryAccessibilityM. The normal one is L.
        String step = size.substring(size.indexOf("Category") + "Category".length());
        if (step.startsWith("AccessibilityX")) return 2;
        switch (step) {
            case "XS": return 14 / 17f;
            case "S": return 15 / 17f;
            case "M": return 16 / 17f;
            case "XL": return 19 / 17f;
            case "XXL": return 21 / 17f;
            case "XXXL": return 23 / 17f;
            case "AccessibilityM": return 28 / 17f;
            case "AccessibilityL": return 33 / 17f;
            default: return 1;
        }
    }

    /** On the window, because the status bar, the keyboard and the system's dialogs take it from there. */
    void appearance(Boolean dark) {
        appearance = dark == null ? UIUserInterfaceStyle.Unspecified : dark ? UIUserInterfaceStyle.Dark : UIUserInterfaceStyle.Light;
        if (getWindow() != null) getWindow().setOverrideUserInterfaceStyle(appearance);
    }

    @Override
    public void didMoveToWindow() {
        super.didMoveToWindow();
        appearance(appearance == UIUserInterfaceStyle.Unspecified ? null : (Boolean) (appearance == UIUserInterfaceStyle.Dark));
        if (ui != null) ui.dark(isDark());
    }

    @Override
    public void traitCollectionDidChange(UITraitCollection previous) {
        super.traitCollectionDidChange(previous);
        if (ui == null) return;
        ui.dark(isDark());
        ui.textScale(textScale());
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
        if (b.getWidth() > 0) ui.resize((float) b.getWidth(), (float) b.getHeight(), (float) safe.getTop(), (float) Math.max(safe.getBottom(), keyboard), (float) safe.getLeft(), (float) safe.getRight());
    }

    // ---- drawing ----

    private static double now() {
        return System.nanoTime() / 1e6;
    }

    // ---- touch ----

    private void pointer(UI.Pointer type, int finger) {
        CGPoint p = fingers[finger].getLocationInView(this);
        ui.pointer(type, finger, (float) p.getX(), (float) p.getY(), now(), false);
    }

    @Override
    public void touchesBegan(NSSet<UITouch> touches, UIEvent event) {
        for (UITouch t : touches) {
            for (int i = 0; i < fingers.length; i++) {
                if (fingers[i] != null) continue;
                fingers[i] = t;
                pointer(UI.Pointer.DOWN, i);
                break;
            }
        }
    }

    @Override
    public void touchesMoved(NSSet<UITouch> touches, UIEvent event) {
        for (int i = 0; i < fingers.length; i++) if (fingers[i] != null && touches.contains(fingers[i])) pointer(UI.Pointer.MOVE, i);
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
        for (int i = 0; i < fingers.length; i++) {
            if (fingers[i] == null || !touches.contains(fingers[i])) continue;
            pointer(type, i);
            fingers[i] = null;
        }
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
            if (!item.actions.isEmpty()) {
                // The gestures of a row, in VoiceOver's rotor.
                NSMutableArray<NSObject> actions = new NSMutableArray<>();
                for (UI.Action a : item.actions) actions.add(new UIAccessibilityCustomAction(a.name(), x -> {
                    a.run().run();
                    return true;
                }));
                e.setValueForKey(actions, "accessibilityCustomActions");
            }
            out.add(e);
        }
        return out;
    }
}
