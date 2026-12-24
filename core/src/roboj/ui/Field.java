package roboj.ui;

import java.util.function.Consumer;
import java.util.function.Supplier;
import roboj.platform.Editable;
import roboj.platform.Key;
import roboj.signal.Signal;

/** What {@link TextField} and {@link TextArea} have in common. */
abstract class Field<S extends Field<S>> extends Fluent<S> {
    private String placeholder;
    String value = "";
    int caret, anchor;
    private double blinkFrom;
    private Keyboard keyboard = Keyboard.TEXT;
    private Consumer<String> change;
    Runnable submit;

    Field(String placeholder) {
        this.placeholder = placeholder;
    }

    Field(Supplier<String> placeholder) {
        this("");
        bind(() -> {
            this.placeholder = placeholder.get();
            repaint();
        });
    }

    /** Binds the field to a signal, in both directions. */
    public S bind(Signal<String> signal) {
        change = signal::set;
        bind(() -> {
            String v = signal.get();
            if (v.equals(value)) return;
            value = v;
            caret = anchor = v.length();
            edited();
        });
        return self();
    }

    public S keyboard(Keyboard type) {
        keyboard = type;
        return self();
    }

    void edited() {
        repaint();
    }

    final String placeholder() {
        return placeholder;
    }

    boolean isPassword() {
        return false;
    }

    abstract boolean isMultiline();

    /** The width for the text, without the buttons that the field has inside. */
    float textW() {
        return innerW();
    }

    final float lineHeight() {
        return style.num(Prop.FONT_SIZE, 16) * style.num(Prop.LINE_HEIGHT, 1.4f);
    }

    final int textColor() {
        return visual(Prop.COLOR, 0xFF000000);
    }

    private void submitted() {
        if (submit != null) submit.run();
        else if (ui != null) ui.focus(null);
    }

    /** What the platform sees of this field while it edits it. */
    final Editable editable = new Editable() {
        @Override public String value() { return value; }
        @Override public String placeholder() { return placeholder; }
        @Override public boolean isPassword() { return Field.this.isPassword(); }
        @Override public boolean isMultiline() { return Field.this.isMultiline(); }
        @Override public Keyboard keyboardType() { return keyboard; }
        @Override public float fontSize() { return style.num(Prop.FONT_SIZE, 16); }
        @Override public float lineHeight() { return Field.this.lineHeight(); }
        @Override public int textColor() { return Field.this.textColor(); }
        @Override public void submit() { submitted(); }

        @Override
        public float[] textBounds() {
            float[] p = windowPosition();
            return new float[] {p[0] + insetX(), p[1] + insetY(), textW(), innerH()};
        }

        @Override
        public void nativeChange(String text) {
            if (text.equals(value)) return;
            value = text;
            caret = anchor = text.length();
            edited();
            if (change != null) change.accept(text);
        }
    };

    // ---- built-in editing ----

    private void replace(int from, int to, String with) {
        value = value.substring(0, from) + with + value.substring(to);
        caret = anchor = from + with.length();
        edited();
        if (change != null) change.accept(value);
        touched();
    }

    private void touched() {
        blinkFrom = ui.now();
        repaint();
    }

    void type(String text) {
        StringBuilder clean = new StringBuilder();
        text.codePoints().filter(c -> c >= 32 && c != 127 || c == '\n' && isMultiline()).forEach(clean::appendCodePoint);
        if (!clean.isEmpty()) replace(Math.min(caret, anchor), Math.max(caret, anchor), clean.toString());
    }

    private int step(int from, int direction) {
        int next = Math.max(0, Math.min(value.length(), from + direction));
        boolean insidePair = next > 0 && next < value.length()
                && Character.isLowSurrogate(value.charAt(next)) && Character.isHighSurrogate(value.charAt(next - 1));
        return insidePair ? next + direction : next;
    }

    private int word(int from, int direction) {
        int i = from;
        for (int pass = 0; pass < 2; pass++) {
            while (true) {
                int look = direction < 0 ? i - 1 : i;
                if (look < 0 || look >= value.length() || Character.isWhitespace(value.charAt(look)) != (pass == 0)) break;
                i += direction;
            }
        }
        return i;
    }

    final void move(int to, boolean select) {
        caret = to;
        if (!select) anchor = to;
        touched();
    }

    /** Caret position one line up or down. */
    abstract int vertical(int direction);

    abstract int indexAt(float px, float py);

    int lineEdge(int direction) {
        return direction < 0 ? 0 : value.length();
    }

    void key(Key key, boolean select) {
        int from = Math.min(caret, anchor), to = Math.max(caret, anchor);
        boolean selection = from != to;
        switch (key) {
            case LEFT -> move(selection && !select ? from : step(caret, -1), select);
            case RIGHT -> move(selection && !select ? to : step(caret, 1), select);
            case UP -> move(vertical(-1), select);
            case DOWN -> move(vertical(1), select);
            case WORD_LEFT -> move(word(caret, -1), select);
            case WORD_RIGHT -> move(word(caret, 1), select);
            case HOME -> move(lineEdge(-1), select);
            case END -> move(lineEdge(1), select);
            case BACKSPACE -> {
                if (selection) replace(from, to, "");
                else if (caret > 0) replace(step(caret, -1), caret, "");
            }
            case WORD_BACKSPACE -> replace(selection ? from : word(caret, -1), to, "");
            case DELETE -> {
                if (selection) replace(from, to, "");
                else if (caret < value.length()) replace(caret, step(caret, 1), "");
            }
            case ENTER -> {
                if (isMultiline()) type("\n");
                else submitted();
            }
            case SELECT_ALL -> {
                anchor = 0;
                caret = value.length();
                touched();
            }
            case COPY, CUT -> {
                if (!selection || isPassword()) return;
                ui.platform.clipboard().write(value.substring(from, to));
                if (key == Key.CUT) replace(from, to, "");
            }
            case PASTE -> {
                String text = ui.platform.clipboard().read();
                if (text != null) type(isMultiline() ? text.replace("\r\n", "\n") : text.replaceAll("\\s*\\R\\s*", " "));
            }
        }
    }

    final boolean caretVisible() {
        repaint();
        return (ui.now() - blinkFrom) % 1000 < 500;
    }

    final int selectionColor() {
        return ui.theme.color("--primary") & 0xFFFFFF | 0x50000000;
    }

    // ---- touch ----

    @Override
    boolean tappable() {
        return true;
    }

    @Override
    void tapped(float px, float py) {
        ui.focus(this);
        move(indexAt(px, py), false);
    }

    void selectTo(float px, float py) {
        if (ui.focused == this) move(indexAt(px, py), true);
    }

    void placeCaret(float px, float py) {
        if (ui.focused == this) move(indexAt(px, py), false);
    }

    @Override
    String role() {
        return "textfield";
    }

    @Override
    String accessibleText() {
        String own = super.accessibleText(), name = own.isEmpty() ? placeholder : own;
        return isPassword() || value.isEmpty() ? name : name + ", " + value;
    }
}
