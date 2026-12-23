package roboj.ios;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.robovm.apple.coreanimation.CADisplayLink;
import org.robovm.apple.coregraphics.CGPoint;
import org.robovm.apple.coregraphics.CGRect;
import org.robovm.apple.dispatch.DispatchQueue;
import org.robovm.apple.foundation.NSBundle;
import org.robovm.apple.foundation.NSRunLoop;
import org.robovm.apple.foundation.NSRunLoopMode;
import org.robovm.apple.foundation.NSSet;
import org.robovm.apple.uikit.UIEdgeInsets;
import org.robovm.apple.uikit.UIEvent;
import org.robovm.apple.uikit.UIGraphics;
import org.robovm.apple.uikit.UIKeyboardAnimation;
import org.robovm.apple.uikit.UIKeyboardType;
import org.robovm.apple.uikit.UIPasteboard;
import org.robovm.apple.uikit.UITextField;
import org.robovm.apple.uikit.UITextFieldDelegateAdapter;
import org.robovm.apple.uikit.UITouch;
import org.robovm.apple.uikit.UITraitCollection;
import org.robovm.apple.uikit.UIUserInterfaceStyle;
import org.robovm.apple.uikit.UIView;
import org.robovm.apple.uikit.UIWindow;
import org.robovm.objc.annotation.CustomClass;
import org.robovm.objc.block.VoidBlock1;
import roboj.ui.App;
import roboj.ui.Font;
import roboj.ui.Host;
import roboj.ui.TextField;
import roboj.ui.UI;

/** Une RoboJ con iOS: dibujo, toques, teclado nativo y portapapeles. */
@CustomClass("RobojView")
public class RobojView extends UIView implements Host {
    private final Fonts fonts = new Fonts();
    private final IosCanvas canvas = new IosCanvas(fonts);
    private final UITextField editor = new UITextField();
    private final UITextFieldDelegateAdapter editorDelegate;
    private final CADisplayLink link;
    private final App app;
    private UI ui;
    private UITouch finger;
    private TextField field;
    private double keyboard;

    public RobojView(App app) {
        this.app = app;
        editorDelegate = new UITextFieldDelegateAdapter() {
            @Override
            public boolean shouldReturn(UITextField f) {
                if (field != null) field.submit();
                return false;
            }
        };
        editor.setHidden(true);
        editor.setDelegate(editorDelegate);
        editor.addOnEditingChangedListener(control -> {
            if (field != null) field.nativeChange(editor.getText());
        });
        addSubview(editor);

        link = new CADisplayLink((CADisplayLink l) -> {
            l.setPaused(true);
            setNeedsDisplay();
        });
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

        ui = new UI(this, resource("styles.css"), isDark());
        ui.start(app);
    }

    private static String resource(String name) {
        try {
            return new String(Files.readAllBytes(Paths.get(NSBundle.getMainBundle().getResourcePath(), name)), StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("RoboJ: no encontré " + name);
            return "";
        }
    }

    private boolean isDark() {
        return getTraitCollection().getUserInterfaceStyle() == UIUserInterfaceStyle.Dark;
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

    // ---- dibujo ----

    private static double clock() {
        return System.nanoTime() / 1e6;
    }

    @Override
    public void draw(CGRect rect) {
        if (ui == null) return;
        canvas.begin(UIGraphics.getCurrentContext());
        ui.frame(canvas, clock());
    }

    // ---- toques ----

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

    // ---- Host ----

    @Override public Platform platform() { return Platform.IOS; }
    @Override public boolean cupertino() { return true; }
    @Override public float textWidth(String text, Font font) { return fonts.width(text, font); }
    @Override public void requestFrame() { if (link != null) link.setPaused(false); }
    @Override public void runOnUi(Runnable task) { DispatchQueue.getMainQueue().async(task); }
    @Override public String clipboard() { return UIPasteboard.getGeneralPasteboard().getString(); }
    @Override public void clipboard(String text) { UIPasteboard.getGeneralPasteboard().setString(text); }

    private static UIKeyboardType keyboardType(TextField f) {
        switch (f.keyboardType()) {
            case NUMBER: return UIKeyboardType.DecimalPad;
            case EMAIL: return UIKeyboardType.EmailAddress;
            case PHONE: return UIKeyboardType.PhonePad;
            case URL: return UIKeyboardType.URL;
            default: return UIKeyboardType.Default;
        }
    }

    @Override
    public boolean beginTextInput(TextField f) {
        field = f;
        editor.setSecureTextEntry(f.isPassword());
        editor.setKeyboardType(keyboardType(f));
        editor.setFont(fonts.font(new Font(f.fontSize(), 400)));
        editor.setTextColor(Fonts.color(f.textColor()));
        editor.setPlaceholder(f.placeholder());
        moveTextInput(f);
        editor.setHidden(false);
        editor.becomeFirstResponder();
        return true;
    }

    @Override
    public void moveTextInput(TextField f) {
        if (!f.value().equals(editor.getText())) editor.setText(f.value());
        float[] b = f.textBounds();
        editor.setFrame(new CGRect(b[0], b[1], b[2], b[3]));
    }

    @Override
    public void endTextInput() {
        field = null;
        editor.resignFirstResponder();
        editor.setHidden(true);
    }
}
