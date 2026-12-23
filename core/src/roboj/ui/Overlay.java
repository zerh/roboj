package roboj.ui;

/** Algo que aparece encima de la pantalla actual: diálogo, hoja inferior o menú lateral. */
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
