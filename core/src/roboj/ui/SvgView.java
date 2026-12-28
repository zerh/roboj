package roboj.ui;

import java.util.function.Supplier;

/**
 * An SVG on screen. With only {@code width} or {@code height} it keeps its proportions, and with none it has the size of
 * the file. {@code color} is the one of what the file draws with {@code currentColor}.
 */
public class SvgView extends Fluent<SvgView> {
    private Svg svg;

    /** {@code name} is a file of {@code res/}. */
    public SvgView(String name) {
        this(Svg.of(name));
    }

    public SvgView(Svg svg) {
        this.svg = svg;
    }

    /** It changes with the signals that it reads. */
    public SvgView(Supplier<Svg> svg) {
        bind(() -> {
            this.svg = svg.get();
            invalidate();
        });
    }

    @Override
    String typeName() {
        return "SvgView";
    }

    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        if (svg == null) {
            contentW = contentH = 0;
            return;
        }
        float ratio = svg.height() / svg.width();
        contentW = fillW ? availW : fillH && availH < INF ? Math.min(availW, availH / ratio) : Math.min(availW, svg.width());
        contentH = contentW * ratio;
    }

    @Override
    void paintContent(Canvas c) {
        if (svg == null) return;
        c.save();
        c.translate(insetX(), insetY());
        svg.draw(c, innerW(), innerH(), visual(Prop.COLOR, 0xFF000000));
        c.restore();
    }

    @Override
    String role() {
        return tappable() ? "button" : accessibleText().isEmpty() ? null : "image";
    }
}
