package roboj.android;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.Log;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import roboj.ui.App;
import roboj.ui.Font;
import roboj.ui.Host;
import roboj.ui.TextField;
import roboj.ui.UI;

/** Une RoboJ con Android: dibujo, toques, teclado nativo, portapapeles y TalkBack. */
@SuppressLint("ViewConstructor")
public final class RobojView extends FrameLayout implements Host {
    private final Fonts fonts;
    private final AndroidCanvas canvas;
    private final UI ui;
    private final EditText editor;
    private final float density;
    private TextField field;
    private boolean updating;
    private int insetTop, insetBottom;

    @SuppressWarnings("deprecation")
    public RobojView(Activity activity, App app, boolean dark) {
        super(activity);
        density = getResources().getDisplayMetrics().density;
        fonts = new Fonts(activity);
        canvas = new AndroidCanvas(fonts);
        setWillNotDraw(false);
        setFocusableInTouchMode(true);
        setSystemUiVisibility(SYSTEM_UI_FLAG_LAYOUT_STABLE | SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        activity.getWindow().setStatusBarColor(Color.TRANSPARENT);
        activity.getWindow().setNavigationBarColor(Color.TRANSPARENT);

        editor = new EditText(activity);
        editor.setBackground(null);
        editor.setPadding(0, 0, 0, 0);
        editor.setVisibility(GONE);
        editor.setSingleLine(true);
        editor.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}

            @Override
            public void afterTextChanged(Editable s) {
                if (field != null && !updating) field.nativeChange(s.toString());
            }
        });
        editor.setOnEditorActionListener((v, action, event) -> {
            if (field != null && (event == null || event.getAction() == android.view.KeyEvent.ACTION_DOWN)) field.submit();
            return true;
        });
        addView(editor, new LayoutParams(1, 1));

        ui = new UI(this, asset("styles.css"), dark);
        dark(dark);
        ui.start(app);
    }

    private String asset(String name) {
        try (InputStream in = getContext().getAssets().open(name)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
            return out.toString("UTF-8");
        } catch (IOException e) {
            Log.w("RoboJ", "No encontré " + name);
            return "";
        }
    }

    @SuppressWarnings("deprecation")
    void dark(boolean on) {
        ui.dark(on);
        int flags = getSystemUiVisibility() & ~SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        setSystemUiVisibility(on ? flags : flags | SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
    }

    boolean back() {
        if (ui.editing()) {
            ui.blur();
            return true;
        }
        return ui.back();
    }

    // ---- tamaño ----

    @Override
    @SuppressWarnings("deprecation")
    public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        insetTop = insets.getSystemWindowInsetTop();
        insetBottom = insets.getSystemWindowInsetBottom(); // Incluye el teclado cuando está abierto.
        resize();
        return insets;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        resize();
    }

    private void resize() {
        if (getWidth() > 0) ui.resize(getWidth() / density, getHeight() / density, insetTop / density, insetBottom / density);
    }

    // ---- dibujo ----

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
            case MotionEvent.ACTION_DOWN: type = UI.Pointer.DOWN; break;
            case MotionEvent.ACTION_MOVE: type = UI.Pointer.MOVE; break;
            case MotionEvent.ACTION_UP: type = UI.Pointer.UP; break;
            case MotionEvent.ACTION_CANCEL: type = UI.Pointer.CANCEL; break;
            default: return true;
        }
        ui.pointer(type, e.getX() / density, e.getY() / density, e.getEventTime(), false);
        return true;
    }

    // ---- Host ----

    @Override public Platform platform() { return Platform.ANDROID; }
    @Override public boolean cupertino() { return false; }
    @Override public float textWidth(String text, Font font) { return fonts.paint(font).measureText(text); }
    @Override public void requestFrame() { postInvalidateOnAnimation(); }
    @Override public void runOnUi(Runnable task) { new android.os.Handler(android.os.Looper.getMainLooper()).post(task); }

    private ClipboardManager clipboardManager() {
        return (ClipboardManager) getContext().getSystemService(Context.CLIPBOARD_SERVICE);
    }

    @Override
    public String clipboard() {
        ClipData clip = clipboardManager().getPrimaryClip();
        return clip == null || clip.getItemCount() == 0 ? null : String.valueOf(clip.getItemAt(0).coerceToText(getContext()));
    }

    @Override
    public void clipboard(String text) {
        clipboardManager().setPrimaryClip(ClipData.newPlainText("texto", text));
    }

    // ---- teclado ----

    private InputMethodManager keyboard() {
        return (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
    }

    private static int inputType(TextField f) {
        if (f.isPassword()) return InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD;
        switch (f.keyboardType()) {
            case NUMBER: return InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED;
            case EMAIL: return InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS;
            case PHONE: return InputType.TYPE_CLASS_PHONE;
            case URL: return InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI;
            default: return InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES;
        }
    }

    @Override
    public boolean beginTextInput(TextField f) {
        field = null;
        editor.setInputType(inputType(f));
        editor.setTypeface(fonts.typeface(400));
        editor.setTextSize(TypedValue.COMPLEX_UNIT_PX, f.fontSize() * density);
        editor.setTextColor(f.textColor());
        editor.setHint(f.placeholder());
        editor.setHintTextColor(0xFF8A919E);
        editor.setImeOptions(EditorInfo.IME_ACTION_DONE);
        editor.setText(f.value());
        editor.setSelection(editor.length());
        field = f;
        moveTextInput(f);
        editor.setVisibility(VISIBLE);
        editor.requestFocus();
        editor.post(() -> keyboard().showSoftInput(editor, InputMethodManager.SHOW_IMPLICIT));
        return true;
    }

    @Override
    public void moveTextInput(TextField f) {
        if (!editor.getText().toString().equals(f.value())) {
            updating = true;
            editor.setText(f.value());
            editor.setSelection(editor.length());
            updating = false;
        }
        float[] b = f.textBounds();
        int w = Math.round(b[2] * density), h = Math.round(b[3] * density);
        LayoutParams p = (LayoutParams) editor.getLayoutParams();
        if (p.width != w || p.height != h) {
            p.width = w;
            p.height = h;
            editor.post(() -> editor.setLayoutParams(p));
        }
        editor.setTranslationX(b[0] * density);
        editor.setTranslationY(b[1] * density);
    }

    @Override
    public void endTextInput() {
        field = null;
        keyboard().hideSoftInputFromWindow(getWindowToken(), 0);
        editor.setVisibility(GONE);
        requestFocus();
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
            if (action == AccessibilityNodeInfo.ACTION_CLICK && id >= 0 && id < items.size()) {
                items.get(id).activate();
                announce(id, AccessibilityEvent.TYPE_VIEW_CLICKED);
                return true;
            }
            return false;
        }
    };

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
