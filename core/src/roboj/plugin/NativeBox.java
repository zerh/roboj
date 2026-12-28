package roboj.plugin;

import roboj.ui.Canvas;

/**
 * A view of the phone, placed over what RoboJ draws. {@link roboj.ui.NativeView} moves it. On a
 * phone nobody writes one: {@code host.embed(view)} makes it.
 */
public interface NativeBox {
    /**
     * Where it goes, in points of the window, and which part of it can be seen: a list that scrolls
     * hides the rest.
     */
    void place(float x, float y, float w, float h, float left, float top, float right, float bottom);

    void hide();

    /** It is not used again. */
    void close();

    /** False where there is no view of the system, as in the simulator. RoboJ calls {@link #paint} then. */
    default boolean embedded() {
        return true;
    }

    /** Only if it is not {@link #embedded}. */
    default void paint(Canvas canvas, float w, float h) {}

    /** A tap, only if it is not {@link #embedded}. */
    default void tapped() {}
}
