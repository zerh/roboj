package roboj.ios;

import org.robovm.apple.coregraphics.CGRect;
import org.robovm.apple.uikit.UIColor;
import org.robovm.apple.uikit.UIEdgeInsets;
import org.robovm.apple.uikit.UIKeyboardType;
import org.robovm.apple.uikit.UITextField;
import org.robovm.apple.uikit.UITextFieldDelegateAdapter;
import org.robovm.apple.uikit.UITextView;
import org.robovm.apple.uikit.UITextViewDelegateAdapter;
import org.robovm.apple.uikit.UIView;
import roboj.platform.Editable;
import roboj.platform.TextInput;
import roboj.ui.Font;

/** iOS text fields, placed over the drawn field. */
final class NativeEditor implements TextInput {
    private final Fonts fonts;
    private final UITextField line = new UITextField();
    private final UITextView area = new UITextView(new CGRect(0, 0, 10, 10));
    private final UITextFieldDelegateAdapter lineDelegate;
    private final UITextViewDelegateAdapter areaDelegate;
    private Editable field;

    NativeEditor(UIView root, Fonts fonts) {
        this.fonts = fonts;
        lineDelegate = new UITextFieldDelegateAdapter() {
            @Override
            public boolean shouldReturn(UITextField f) {
                if (field != null) field.submit();
                return false;
            }
        };
        line.setDelegate(lineDelegate);
        line.addOnEditingChangedListener(control -> {
            if (field != null) field.nativeChange(line.getText());
        });
        areaDelegate = new UITextViewDelegateAdapter() {
            @Override
            public void didChange(UITextView v) {
                if (field != null) field.nativeChange(area.getText());
            }
        };
        area.setDelegate(areaDelegate);
        area.setBackgroundColor(UIColor.clear());
        area.setTextContainerInset(new UIEdgeInsets(0, 0, 0, 0));
        area.getTextContainer().setLineFragmentPadding(0);
        line.setHidden(true);
        area.setHidden(true);
        root.addSubview(line);
        root.addSubview(area);
    }

    private static UIKeyboardType keyboardType(Editable f) {
        switch (f.keyboardType()) {
            case NUMBER: return UIKeyboardType.DecimalPad;
            case EMAIL: return UIKeyboardType.EmailAddress;
            case PHONE: return UIKeyboardType.PhonePad;
            case URL: return UIKeyboardType.URL;
            default: return UIKeyboardType.Default;
        }
    }

    @Override
    public boolean begin(Editable f) {
        field = f;
        Font font = new Font(f.fontSize(), 400);
        if (f.isMultiline()) {
            area.setFont(fonts.font(font));
            area.setTextColor(Fonts.color(f.textColor()));
        } else {
            line.setSecureTextEntry(f.isPassword());
            line.setKeyboardType(keyboardType(f));
            line.setFont(fonts.font(font));
            line.setTextColor(Fonts.color(f.textColor()));
            line.setPlaceholder(f.placeholder());
        }
        update(f);
        UIView view = f.isMultiline() ? area : line;
        view.setHidden(false);
        view.becomeFirstResponder();
        return true;
    }

    @Override
    public void update(Editable f) {
        float[] b = f.textBounds();
        CGRect frame = new CGRect(b[0], b[1], b[2], b[3]);
        if (f.isMultiline()) {
            if (!f.value().equals(area.getText())) area.setText(f.value());
            area.setFrame(frame);
        } else {
            if (line.isSecureTextEntry() != f.isPassword()) line.setSecureTextEntry(f.isPassword());
            if (!f.value().equals(line.getText())) line.setText(f.value());
            line.setFrame(frame);
        }
    }

    @Override
    public void end() {
        field = null;
        line.resignFirstResponder();
        area.resignFirstResponder();
        line.setHidden(true);
        area.setHidden(true);
    }
}
