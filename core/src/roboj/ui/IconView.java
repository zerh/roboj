package roboj.ui;

/** An icon. Its color and size come from {@code color}, {@code width} and {@code height}. */
public class IconView extends Fluent<IconView> {
    private final Icon icon;

    public IconView(Icon icon) {
        this.icon = icon;
    }

    @Override
    String typeName() {
        return "IconView";
    }

    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        contentW = contentH = 24;
    }

    @Override
    void paintContent(Canvas c) {
        draw(c, icon, insetX(), insetY(), Math.min(innerW(), innerH()), visual(Prop.COLOR, 0xFF000000));
    }

    static void draw(Canvas c, Icon icon, float x, float y, float size, int color) {
        c.save();
        c.translate(x, y);
        c.scale(size / 24);
        c.path(icon.path(), 2, color);
        c.restore();
    }

    @Override
    String role() {
        return tappable() ? "button" : accessibleText().isEmpty() ? null : "image";
    }
}
