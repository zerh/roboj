package roboj.ui;

import java.util.function.Supplier;

/** Botón con texto. */
public class Button extends Component {
    private String text = "";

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

    @Override
    String typeName() {
        return "Button";
    }

    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        contentW = (float) Math.ceil(ui.host.textWidth(text, style.font()));
        contentH = style.num(Prop.FONT_SIZE, 16) * 1.4f;
    }

    @Override
    void paintContent(Canvas c) {
        Font f = style.font();
        float tw = ui.host.textWidth(text, f), free = innerW() - tw;
        float tx = switch (style.word(Prop.TEXT_ALIGN, "center")) {
            case "left" -> 0;
            case "right" -> free;
            default -> free / 2;
        };
        c.text(text, insetX() + tx, h / 2 + f.size() * 0.355f, f, visual(Prop.COLOR, 0xFF000000));
    }

    @Override
    String role() {
        return "button";
    }

    @Override
    String accessibleText() {
        String own = super.accessibleText();
        return own.isEmpty() ? text : own;
    }
}
