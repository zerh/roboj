package roboj.ui;

import java.util.function.Supplier;

/** Button with text, an icon or both. */
public class Button extends Fluent<Button> {
    private String text = "";
    private Icon icon;

    public Button(String text, Runnable onTap) {
        this.text = text;
        this.tap = onTap;
    }

    public Button(Supplier<String> text, Runnable onTap) {
        this.tap = onTap;
        bind(() -> {
            this.text = text.get();
            invalidate();
        });
    }

    public Button(Icon icon, String text, Runnable onTap) {
        this(text, onTap);
        this.icon = icon;
    }

    /** With a text that changes with the signals it reads, such as the language. */
    public Button(Icon icon, Supplier<String> text, Runnable onTap) {
        this(text, onTap);
        this.icon = icon;
    }

    /** Only the icon. Describe it with {@code label("...")} for screen readers. */
    public Button(Icon icon, Runnable onTap) {
        this(icon, "", onTap);
    }

    @Override
    String typeName() {
        return "Button";
    }

    Button icon(Icon next) {
        icon = next;
        repaint();
        return this;
    }

    private float iconSize() {
        return icon == null ? 0 : style.num(Prop.FONT_SIZE, 16) * 1.3f;
    }

    private float iconSpace() {
        return icon == null ? 0 : iconSize() + (text.isEmpty() ? 0 : 8);
    }

    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        contentW = (float) Math.ceil(ui.textWidth(text, style.font()) + iconSpace());
        contentH = style.num(Prop.FONT_SIZE, 16) * 1.4f;
    }

    @Override
    void paintContent(Canvas c) {
        Font f = style.font();
        int color = visual(Prop.COLOR, 0xFF000000);
        float free = innerW() - ui.textWidth(text, f) - iconSpace();
        float tx = insetX() + switch (style.word(Prop.TEXT_ALIGN, "center")) {
            case "left" -> 0;
            case "right" -> free;
            default -> free / 2;
        };
        if (icon != null) IconView.draw(c, icon, tx, (h - iconSize()) / 2, iconSize(), color);
        c.text(text, tx + iconSpace(), h / 2 + f.size() * 0.355f, f, color);
    }

    @Override
    String role() {
        return "button";
    }

    @Override
    String accessibleText() {
        String own = super.accessibleText();
        return !own.isEmpty() ? own : !text.isEmpty() ? text : icon == null ? "" : icon.name().toLowerCase(java.util.Locale.ROOT);
    }
}
