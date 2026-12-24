package roboj.ui;

/** Something that appears over the current screen: dialog, bottom sheet or side menu. */
final class Overlay {
    enum Kind { DIALOG, SHEET, DRAWER }

    final Kind kind;
    final Component panel;
    final Runnable onClose;
    float progress;
    boolean closing;
    UI.Animation anim;

    Overlay(Kind kind, Component panel, Runnable onClose) {
        this.kind = kind;
        this.panel = panel;
        this.onClose = onClose;
    }
}
