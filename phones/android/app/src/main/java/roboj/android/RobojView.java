package roboj.android;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;
import android.widget.FrameLayout;
import java.nio.charset.StandardCharsets;
import java.util.List;
import roboj.plugin.NativeBox;
import roboj.ui.App;
import roboj.ui.AppState;
import roboj.ui.UI;

/** The app's surface on Android: drawing, touch and TalkBack. The services are in {@link AndroidPlatform}. */
@SuppressLint("ViewConstructor")
public final class RobojView extends FrameLayout {
    final Requests requests;
    private final AndroidCanvas canvas;
    private final UI ui;
    private final float density;
    private int insetTop, insetBottom, insetLeft, insetRight;
    private boolean phoneDark;
    private Boolean forcedDark;

    @SuppressWarnings("deprecation")
    public RobojView(Activity activity, App app, boolean dark) {
        super(activity);
        density = getResources().getDisplayMetrics().density;
        Fonts fonts = new Fonts(activity);
        canvas = new AndroidCanvas(fonts);
        requests = new Requests(activity);
        setWillNotDraw(false);
        setFocusableInTouchMode(true);
        setSystemUiVisibility(SYSTEM_UI_FLAG_LAYOUT_STABLE | SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        activity.getWindow().setStatusBarColor(Color.TRANSPARENT);
        activity.getWindow().setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= 29) activity.getWindow().setNavigationBarContrastEnforced(false);

        AndroidPlatform platform = new AndroidPlatform(activity, this, fonts, requests, new NativeEditor(this, fonts, density));
        byte[] css = platform.resources().read("styles.css");
        ui = new UI(platform, css == null ? "" : new String(css, StandardCharsets.UTF_8), dark);
        dark(dark);
        AppPlugins.install(new AndroidHost() {
            @Override public Activity activity() { return activity; }
            @Override public NativeBox embed(View view) { return new AndroidBox(RobojView.this, view); }
            @Override public void permission(String permission, OnPermission done) { requests.permission(done::granted, permission); }
            @Override public boolean start(Intent intent, OnResult done) { return requests.start(intent, done::result); }
        });
        ui.start(app);
    }

    void dark(boolean on) {
        phoneDark = on;
        ui.dark(on);
        bars();
    }

    void link(String text) {
        ui.link(text);
    }

    void appState(AppState state) {
        ui.appState(state);
    }

    void textScale(float scale) {
        ui.textScale(scale);
    }

    void appearance(Boolean dark) {
        forcedDark = dark;
        bars();
    }

    /** The clock and the battery, white or black depending on what is behind. */
    @SuppressWarnings("deprecation")
    private void bars() {
        boolean on = forcedDark != null ? forcedDark : phoneDark;
        int light = SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        int flags = getSystemUiVisibility() & ~light;
        setSystemUiVisibility(on ? flags : flags | light);
    }

    boolean back() {
        if (ui.editing()) {
            ui.blur();
            return true;
        }
        return ui.back();
    }

    // ---- size ----

    @Override
    @SuppressWarnings("deprecation")
    public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        insetTop = insets.getSystemWindowInsetTop();
        insetBottom = insets.getSystemWindowInsetBottom(); // Includes the keyboard when it is open.
        // With the phone turned, the camera and the buttons of some phones are at the sides.
        insetLeft = insets.getSystemWindowInsetLeft();
        insetRight = insets.getSystemWindowInsetRight();
        resize();
        return insets;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        resize();
    }

    private void resize() {
        if (getWidth() > 0) ui.resize(getWidth() / density, getHeight() / density, insetTop / density, insetBottom / density, insetLeft / density, insetRight / density);
    }

    // ---- drawing ----

    private static double clock() {
        return SystemClock.uptimeMillis();
    }

    @Override
    protected void onDraw(android.graphics.Canvas c) {
        c.save();
        c.scale(density, density);
        canvas.begin(c);
        ui.frame(canvas, clock());
        c.restore();
    }

    @Override
    @SuppressLint("ClickableViewAccessibility")
    public boolean onTouchEvent(MotionEvent e) {
        UI.Pointer type;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: type = UI.Pointer.DOWN; break;
            case MotionEvent.ACTION_MOVE: type = UI.Pointer.MOVE; break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP: type = UI.Pointer.UP; break;
            case MotionEvent.ACTION_CANCEL: type = UI.Pointer.CANCEL; break;
            default: return true;
        }
        // A movement brings all the fingers; the rest, only the one that changed.
        if (type == UI.Pointer.MOVE) for (int i = 0; i < e.getPointerCount(); i++) pointer(type, e, i);
        else pointer(type, e, e.getActionIndex());
        return true;
    }

    private void pointer(UI.Pointer type, MotionEvent e, int index) {
        ui.pointer(type, e.getPointerId(index), e.getX(index) / density, e.getY(index) / density, e.getEventTime(), false);
    }

    // ---- TalkBack ----

    private final AccessibilityNodeProvider provider = new AccessibilityNodeProvider() {
        @Override
        public AccessibilityNodeInfo createAccessibilityNodeInfo(int id) {
            List<UI.Accessible> items = ui.accessibleElements();
            if (id == View.NO_ID) {
                AccessibilityNodeInfo root = AccessibilityNodeInfo.obtain(RobojView.this);
                onInitializeAccessibilityNodeInfo(root);
                for (int i = 0; i < items.size(); i++) root.addChild(RobojView.this, i);
                return root;
            }
            if (id < 0 || id >= items.size()) return null;
            UI.Accessible item = items.get(id);
            AccessibilityNodeInfo node = AccessibilityNodeInfo.obtain(RobojView.this, id);
            node.setPackageName(getContext().getPackageName());
            node.setParent(RobojView.this);
            node.setClassName(className(item.role));
            node.setText(item.text);
            node.setEnabled(item.enabled());
            node.setVisibleToUser(true);
            int[] at = new int[2];
            getLocationOnScreen(at);
            Rect r = new Rect(Math.round(item.x * density), Math.round(item.y * density), Math.round((item.x + item.w) * density), Math.round((item.y + item.h) * density));
            node.setBoundsInParent(r);
            r.offset(at[0], at[1]);
            node.setBoundsInScreen(r);
            if (!item.role.equals("text") && !item.role.equals("image")) {
                node.setClickable(true);
                node.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK);
            }
            // The gestures of a row, in TalkBack's menu.
            for (int i = 0; i < item.actions.size(); i++) node.addAction(new AccessibilityNodeInfo.AccessibilityAction(GESTURE + i, item.actions.get(i).name()));
            node.addAction(focusedNode == id
                    ? AccessibilityNodeInfo.AccessibilityAction.ACTION_CLEAR_ACCESSIBILITY_FOCUS
                    : AccessibilityNodeInfo.AccessibilityAction.ACTION_ACCESSIBILITY_FOCUS);
            node.setAccessibilityFocused(focusedNode == id);
            return node;
        }

        @Override
        public boolean performAction(int id, int action, Bundle args) {
            if (action == AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS) {
                focusedNode = id;
                announce(id, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED);
                return true;
            }
            if (action == AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS) {
                focusedNode = View.NO_ID;
                return true;
            }
            List<UI.Accessible> items = ui.accessibleElements();
            if (action >= GESTURE && action < GESTURE + 2 && id >= 0 && id < items.size() && action - GESTURE < items.get(id).actions.size()) {
                items.get(id).actions.get(action - GESTURE).run().run();
                return true;
            }
            if (action == AccessibilityNodeInfo.ACTION_CLICK && id >= 0 && id < items.size()) {
                items.get(id).activate();
                announce(id, AccessibilityEvent.TYPE_VIEW_CLICKED);
                return true;
            }
            return false;
        }
    };

    /** Numbers of our own actions: Android keeps the ones below. */
    private static final int GESTURE = 0x01000001;
    private int focusedNode = View.NO_ID;

    private void announce(int id, int type) {
        AccessibilityEvent e = AccessibilityEvent.obtain(type);
        e.setPackageName(getContext().getPackageName());
        e.setSource(this, id);
        getParent().requestSendAccessibilityEvent(this, e);
    }

    private static String className(String role) {
        switch (role) {
            case "button": return "android.widget.Button";
            case "checkbox": return "android.widget.CheckBox";
            case "switch": return "android.widget.Switch";
            case "tab": return "android.widget.Button";
            case "textfield": return "android.widget.EditText";
            case "image": return "android.widget.ImageView";
            default: return "android.widget.TextView";
        }
    }

    @Override
    public AccessibilityNodeProvider getAccessibilityNodeProvider() {
        return provider;
    }
}
