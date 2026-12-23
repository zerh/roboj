package roboj.ui;

import java.util.function.Consumer;
import roboj.signal.Signal;

/** Campo de texto de una línea. En el teléfono se edita con el control nativo. */
public class TextField extends Component {
    public enum Keyboard { TEXT, NUMBER, EMAIL, PHONE, URL }

    /** Teclas de edición que manda la plataforma cuando no hay campo nativo. */
    public enum Key { LEFT, RIGHT, HOME, END, BACKSPACE, DELETE, WORD_LEFT, WORD_RIGHT, WORD_BACKSPACE, ENTER, SELECT_ALL, COPY, CUT, PASTE }

    private final String placeholder;
    private String value = "";
    private int caret, anchor;
    private float scroll;
    private double blinkFrom;
    private boolean password;
    private Keyboard keyboard = Keyboard.TEXT;
    private Consumer<String> change;
    private Runnable submit;

    public TextField(String placeholder) {
        this.placeholder = placeholder;
    }

    /** Une el campo con un signal, en las dos direcciones. */
    public TextField bind(Signal<String> signal) {
        change = signal::set;
        bind(() -> {
            String v = signal.get();
            if (v.equals(value)) return;
            value = v;
            caret = anchor = v.length();
            if (ui != null && ui.focused == this) ui.host.moveTextInput(this);
            repaint();
        });
        return this;
    }

    public TextField password() {
        password = true;
        return this;
    }

    public TextField keyboard(Keyboard type) {
        keyboard = type;
        return this;
    }

    /** Al pulsar Enter o el botón del teclado. */
    public TextField onSubmit(Runnable action) {
        submit = action;
        return this;
    }

    // ---- para las plataformas ----

    public String value() {
        return value;
    }

    public String placeholder() {
        return placeholder;
    }

    public boolean isPassword() {
        return password;
    }

    public Keyboard keyboardType() {
        return keyboard;
    }

    public float fontSize() {
        return style.num(Prop.FONT_SIZE, 16);
    }

    public int textColor() {
        return visual(Prop.COLOR, 0xFF000000);
    }

    /** x, y, ancho y alto del área de texto, en puntos de la ventana. */
    public float[] textBounds() {
        float[] p = windowPosition();
        return new float[] {p[0] + insetX(), p[1] + insetY(), innerW(), innerH()};
    }

    /** El campo nativo cambió. */
    public void nativeChange(String text) {
        if (text.equals(value)) return;
        value = text;
        caret = anchor = text.length();
        if (change != null) change.accept(text);
    }

    public void submit() {
        if (submit != null) submit.run();
        else if (ui != null) ui.focus(null);
    }

    // ---- edición propia ----

    private void replace(int from, int to, String with) {
        value = value.substring(0, from) + with + value.substring(to);
        caret = anchor = from + with.length();
        if (change != null) change.accept(value);
        touched();
    }

    private void touched() {
        blinkFrom = ui.now();
        repaint();
    }

    void type(String text) {
        StringBuilder clean = new StringBuilder();
        text.codePoints().filter(c -> c >= 32 && c != 127).forEach(clean::appendCodePoint);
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
        while (true) {
            int look = direction < 0 ? i - 1 : i;
            if (look < 0 || look >= value.length() || !Character.isWhitespace(value.charAt(look))) break;
            i += direction;
        }
        while (true) {
            int look = direction < 0 ? i - 1 : i;
            if (look < 0 || look >= value.length() || Character.isWhitespace(value.charAt(look))) break;
            i += direction;
        }
        return i;
    }

    private void move(int to, boolean select) {
        caret = to;
        if (!select) anchor = to;
        touched();
    }

    void key(Key key, boolean select) {
        int from = Math.min(caret, anchor), to = Math.max(caret, anchor);
        boolean selection = from != to;
        switch (key) {
            case LEFT -> move(selection && !select ? from : step(caret, -1), select);
            case RIGHT -> move(selection && !select ? to : step(caret, 1), select);
            case WORD_LEFT -> move(word(caret, -1), select);
            case WORD_RIGHT -> move(word(caret, 1), select);
            case HOME -> move(0, select);
            case END -> move(value.length(), select);
            case BACKSPACE -> {
                if (selection) replace(from, to, "");
                else if (caret > 0) replace(step(caret, -1), caret, "");
            }
            case WORD_BACKSPACE -> replace(selection ? from : word(caret, -1), to, "");
            case DELETE -> {
                if (selection) replace(from, to, "");
                else if (caret < value.length()) replace(caret, step(caret, 1), "");
            }
            case ENTER -> submit();
            case SELECT_ALL -> {
                anchor = 0;
                caret = value.length();
                touched();
            }
            case COPY, CUT -> {
                if (!selection || password) return;
                ui.host.clipboard(value.substring(from, to));
                if (key == Key.CUT) replace(from, to, "");
            }
            case PASTE -> {
                String text = ui.host.clipboard();
                if (text != null) type(text.replaceAll("\\s*\\R\\s*", " "));
            }
        }
    }

    private String shownText() {
        return password ? "•".repeat(value.length()) : value;
    }

    private int indexAt(float px) {
        String s = shownText();
        Font f = style.font();
        float target = px - insetX() + scroll, best = Float.MAX_VALUE;
        int index = 0;
        for (int i = 0; i <= s.length(); i++) {
            float d = Math.abs(ui.host.textWidth(s.substring(0, i), f) - target);
            if (d < best) {
                best = d;
                index = i;
            }
        }
        return index;
    }

    @Override
    boolean tappable() {
        return true;
    }

    @Override
    void tapped(float px, float py) {
        ui.focus(this);
        move(indexAt(px), false);
    }

    /** Selección arrastrando con el ratón. */
    void selectTo(float px) {
        if (ui.focused == this) move(indexAt(px), true);
    }

    void placeCaret(float px) {
        if (ui.focused == this) move(indexAt(px), false);
    }

    @Override
    String typeName() {
        return "TextField";
    }

    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        contentW = availW >= INF ? 160 : availW;
        contentH = style.num(Prop.FONT_SIZE, 16) * 1.4f;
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
        if (s.isEmpty()) c.text(placeholder, insetX(), base, f, ui.theme.color("--muted"));
        float caretX = ui.host.textWidth(s.substring(0, Math.min(caret, s.length())), f);
        if (!focused) scroll = 0;
        else if (caretX - scroll > width) scroll = caretX - width;
        else if (caretX - scroll < 0) scroll = caretX;
        float tx = insetX() - scroll;
        if (focused && caret != anchor) {
            float a = ui.host.textWidth(s.substring(0, anchor), f), left = Math.min(a, caretX);
            c.fillRect(tx + left, h / 2 - f.size() * 0.75f, Math.abs(a - caretX), f.size() * 1.5f, ui.theme.color("--primary") & 0xFFFFFF | 0x50000000);
        }
        c.text(s, tx, base, f, textColor());
        if (focused) {
            if ((ui.now() - blinkFrom) % 1000 < 500) c.fillRect(tx + caretX - 0.5f, h / 2 - f.size() * 0.65f, 1.6f, f.size() * 1.3f, ui.theme.color("--primary"));
            repaint();
        }
        c.restore();
    }

    @Override
    String role() {
        return "textfield";
    }

    @Override
    String accessibleText() {
        String own = super.accessibleText(), name = own.isEmpty() ? placeholder : own;
        return password || value.isEmpty() ? name : name + ", " + value;
    }
}
