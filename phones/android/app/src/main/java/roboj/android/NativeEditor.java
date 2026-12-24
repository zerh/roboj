package roboj.android;

import android.content.Context;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import roboj.platform.TextInput;

/** A transparent EditText over the drawn field: keyboard, autocorrect and selection are Android's. */
final class NativeEditor implements TextInput {
    private final RobojView root;
    private final Fonts fonts;
    private final float density;
    private final EditText edit;
    private roboj.platform.Editable field;
    private boolean updating, hidden;

    NativeEditor(RobojView root, Fonts fonts, float density) {
        this.root = root;
        this.fonts = fonts;
        this.density = density;
        edit = new EditText(root.getContext());
        edit.setBackground(null);
        edit.setPadding(0, 0, 0, 0);
        edit.setIncludeFontPadding(false);
        edit.setVisibility(View.GONE);
        edit.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}

            @Override
            public void afterTextChanged(Editable s) {
                if (field != null && !updating) field.nativeChange(s.toString());
            }
        });
        edit.setOnEditorActionListener((v, action, event) -> {
            if (field == null || field.isMultiline()) return false;
            if (event == null || event.getAction() == KeyEvent.ACTION_DOWN) field.submit();
            return true;
        });
        root.addView(edit, new FrameLayout.LayoutParams(1, 1));
    }

    private InputMethodManager keyboard() {
        return (InputMethodManager) root.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
    }

    private static int inputType(roboj.platform.Editable f) {
        if (f.isPassword()) return InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD;
        if (f.isMultiline()) return InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES;
        switch (f.keyboardType()) {
            case NUMBER: return InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED;
            case EMAIL: return InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS;
            case PHONE: return InputType.TYPE_CLASS_PHONE;
            case URL: return InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI;
            default: return InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES;
        }
    }

    @Override
    public boolean begin(roboj.platform.Editable f) {
        field = null;
        edit.setSingleLine(!f.isMultiline());
        edit.setInputType(inputType(f));
        hidden = f.isPassword();
        edit.setGravity(f.isMultiline() ? Gravity.TOP | Gravity.START : Gravity.CENTER_VERTICAL | Gravity.START);
        edit.setTypeface(fonts.typeface(400));
        edit.setTextSize(TypedValue.COMPLEX_UNIT_PX, f.fontSize() * density);
        android.graphics.Paint.FontMetrics m = edit.getPaint().getFontMetrics();
        edit.setLineSpacing(f.isMultiline() ? f.lineHeight() * density - (m.descent - m.ascent) : 0, 1);
        edit.setTextColor(f.textColor());
        edit.setHint(f.placeholder());
        edit.setHintTextColor(0xFF8A919E);
        edit.setImeOptions(f.isMultiline() ? EditorInfo.IME_ACTION_NONE : EditorInfo.IME_ACTION_DONE);
        edit.setText(f.value());
        edit.setSelection(edit.length());
        field = f;
        update(f);
        edit.setVisibility(View.VISIBLE);
        edit.requestFocus();
        edit.post(() -> keyboard().showSoftInput(edit, InputMethodManager.SHOW_IMPLICIT));
        return true;
    }

    @Override
    public void update(roboj.platform.Editable f) {
        if (f.isPassword() != hidden) {
            hidden = f.isPassword();
            int from = edit.getSelectionStart(), to = edit.getSelectionEnd();
            updating = true;
            edit.setInputType(hidden ? inputType(f) : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
            edit.setTypeface(fonts.typeface(400)); // Changing the type also changes the letter.
            edit.setSelection(from, to);
            updating = false;
        }
        if (!edit.getText().toString().equals(f.value())) {
            updating = true;
            edit.setText(f.value());
            edit.setSelection(edit.length());
            updating = false;
        }
        float[] b = f.textBounds();
        int w = Math.round(b[2] * density), h = Math.round(b[3] * density);
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) edit.getLayoutParams();
        if (p.width != w || p.height != h) {
            p.width = w;
            p.height = h;
            edit.post(() -> edit.setLayoutParams(p));
        }
        edit.setTranslationX(b[0] * density);
        edit.setTranslationY(b[1] * density);
    }

    @Override
    public void end() {
        field = null;
        keyboard().hideSoftInputFromWindow(root.getWindowToken(), 0);
        edit.setVisibility(View.GONE);
        root.requestFocus();
    }
}
