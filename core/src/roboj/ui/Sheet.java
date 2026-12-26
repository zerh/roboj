package roboj.ui;

/**
 * Panel that comes up from the bottom, near the thumb. It closes by dragging it down, by tapping outside or with the
 * back button, and what does not fit scrolls inside.
 *
 * <pre>new Sheet("Filters", new Switch("In stock").bind(inStock)).open();</pre>
 *
 * It is for choosing without leaving the screen. For what needs an answer, {@link Dialog}.
 */
public class Sheet extends Dialog {
    private static final float HANDLE = 36, THICK = 5;

    private final Column items = new Column();
    private final ScrollView body;

    public Sheet(String title, Component... items) {
        super(title);
        body = new ScrollView(this.items);
        body.style("flex-grow: 0");
        put(body);
        add(items);
    }

    /** Below what there is, inside of what scrolls. */
    @Override
    protected void add(Component... more) {
        items.add(more);
    }

    @Override
    String typeName() {
        return "Sheet";
    }

    @Override
    public void open() {
        UI.current().open(new Overlay(Overlay.Kind.SHEET, this, closing()));
    }

    /** As high as what it has inside. If that is too much, only the content gives way. */
    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        super.measure(availW, fillW, availH, fillH);
        float over = contentH - availH;
        if (over <= 0) return;
        body.layout(body.w, true, Math.max(0, body.h - over), true);
        contentH = availH;
    }

    @Override
    void paintContent(Canvas c) {
        super.paintContent(c);
        c.fillRoundRect((w - HANDLE) / 2, 8, HANDLE, THICK, THICK / 2, ui.theme.color("--muted") & 0xFFFFFF | 0x66000000);
    }
}
