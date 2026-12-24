package roboj.ui;

/** Single-line text field. On the phone it is edited with the native control. */
public class TextField extends Field<TextField> {
    private boolean password;
    private float scroll;

    public TextField(String placeholder) {
        super(placeholder);
    }

    public TextField password() {
        password = true;
        return this;
    }

    /** On Enter or the keyboard's submit button. */
    public TextField onSubmit(Runnable action) {
        submit = action;
        return this;
    }

    @Override public boolean isPassword() { return password; }
    @Override public boolean isMultiline() { return false; }

    @Override
    String typeName() {
        return "TextField";
    }

    private String shownText() {
        return password ? "•".repeat(value.length()) : value;
    }

    @Override
    int vertical(int direction) {
        return lineEdge(direction);
    }

    @Override
    int indexAt(float px, float py) {
        String s = shownText();
        Font f = style.font();
        float target = px - insetX() + scroll, best = Float.MAX_VALUE;
        int index = 0;
        for (int i = 0; i <= s.length(); i++) {
            float d = Math.abs(ui.textWidth(s.substring(0, i), f) - target);
            if (d < best) {
                best = d;
                index = i;
            }
        }
        return index;
    }

    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        contentW = availW >= INF ? 160 : availW;
        contentH = lineHeight();
    }

    @Override
    void paintContent(Canvas c) {
        boolean focused = ui.focused == this;
        if (focused && ui.nativeInput) return;
        Font f = style.font();
        float base = h / 2 + f.size() * 0.355f, width = innerW();
        String s = shownText();
        c.save();
        c.clipRoundRect(insetX() - 1, 0, width + 2, h, 0);
        if (s.isEmpty()) c.text(placeholder(), insetX(), base, f, ui.theme.color("--muted"));
        float caretX = ui.textWidth(s.substring(0, Math.min(caret, s.length())), f);
        if (!focused) scroll = 0;
        else if (caretX - scroll > width) scroll = caretX - width;
        else if (caretX - scroll < 0) scroll = caretX;
        float tx = insetX() - scroll;
        if (focused && caret != anchor) {
            float a = ui.textWidth(s.substring(0, anchor), f);
            c.fillRect(tx + Math.min(a, caretX), h / 2 - f.size() * 0.75f, Math.abs(a - caretX), f.size() * 1.5f, selectionColor());
        }
        c.text(s, tx, base, f, textColor());
        if (focused && caretVisible()) c.fillRect(tx + caretX - 0.5f, h / 2 - f.size() * 0.65f, 1.6f, f.size() * 1.3f, ui.theme.color("--primary"));
        c.restore();
    }
}
