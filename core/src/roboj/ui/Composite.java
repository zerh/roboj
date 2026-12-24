package roboj.ui;

/**
 * Base for your own components. It shows one component, usually a {@link Row} or a {@link Column},
 * that nobody else can reach; from outside only the methods you write are seen.
 *
 * <pre>
 * class Counter extends Composite {
 *     Counter(Signal&lt;Integer&gt; count) {
 *         content(new Row(
 *             new Text(() -> "" + count.get()),
 *             new Button(Icon.PLUS, () -> count.update(n -> n + 1))
 *         ));
 *     }
 * }
 * </pre>
 *
 * In styles.css it is selected by its own name: {@code Counter { padding: 16 }}.
 */
public abstract class Composite extends Fluent<Composite> {
    private Component content;

    /** What this component shows. Call it once, in the constructor. */
    protected final void content(Component c) {
        if (content != null) throw new IllegalStateException(typeName() + " already has content");
        content = c;
        addChild(0, c);
    }

    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        if (content == null || !content.present()) {
            super.measure(availW, fillW, availH, fillH);
            return;
        }
        Style s = content.style;
        float left = s.num(Prop.MARGIN_LEFT, 0), top = s.num(Prop.MARGIN_TOP, 0);
        float marginW = left + s.num(Prop.MARGIN_RIGHT, 0), marginH = top + s.num(Prop.MARGIN_BOTTOM, 0);
        content.layout(Math.max(0, availW - marginW), fillW, availH >= INF ? INF : Math.max(0, availH - marginH), fillH);
        content.x = insetX() + left;
        content.y = insetY() + top;
        contentW = content.w + marginW;
        contentH = content.h + marginH;
    }
}
