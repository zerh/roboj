package roboj.ui;

/** Look of the fields that are tapped instead of typed into. */
final class FieldLook {
    private FieldLook() {}

    static void paint(Component f, Canvas c, String text, boolean hint, Icon icon) {
        Font font = f.style.font();
        int muted = f.ui.theme.color("--muted");
        String shown = Text.breakLines(f.ui.platform.texts(), text, font, Math.max(20, f.innerW() - 28), 1).get(0);
        c.text(shown, f.insetX(), f.h / 2 + font.size() * 0.355f, font, hint ? muted : f.visual(Prop.COLOR, 0xFF000000));
        IconView.draw(c, icon, f.w - f.insetX() - 18, (f.h - 18) / 2, 18, muted);
    }
}
